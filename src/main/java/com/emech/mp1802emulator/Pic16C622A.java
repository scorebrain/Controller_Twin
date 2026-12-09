package com.emech.mp1802emulator;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.Arrays;
import java.util.function.BiConsumer;

/**
 * Cycle-accurate emulator for the Microchip PIC16C622A 14-bit Mid-Range
 * microcontroller wired to the Electro-Mech "Strategy MM" control console
 * hardware (used by MBBB, MBBC, MC5, and compatible firmware).
 *
 * <p>Hardware specification verified against historical MBBB/MBBC/MC5 assembly:
 * <ul>
 *   <li>Crystal: 2.4576 MHz &rarr; Fosc/4 = 614,400 instruction cycles/sec</li>
 *   <li>Program Memory: 2048 &times; 14-bit words (0x000&ndash;0x7FF), 8-level stack</li>
 *   <li>Data Memory: 128 bytes GPR (Bank 0: 0x20&ndash;0x7F, Bank 1: 0xA0&ndash;0xBF)</li>
 *   <li>PORTA,0 (QoutF): Inverted 2400-baud serial TX (256 cycles/bit; 0=HIGH, 1=LOW)</li>
 *   <li>PORTA,1 (Led2F): Clock Running LED (active HIGH)</li>
 *   <li>PORTA,2..4 (Row0F..Row2F): Keypad matrix row drivers (active LOW)</li>
 *   <li>PORTB,0 (PwrOnF): AC power sense input (1 = AC power present)</li>
 *   <li>PORTB,1..6 (Column0F..Column5F): Keypad columns / jumper bank / remote clock switch (active LOW)</li>
 *   <li>PORTB,7 (JenableF): Option jumper &amp; remote clock switch strobe (active LOW)</li>
 * </ul>
 */
public class Pic16C622A implements ScoreboardCpu {

    public static final int PROGRAM_MEMORY_WORDS = 2048;
    public static final int PC_MASK = PROGRAM_MEMORY_WORDS - 1;
    public static final int STACK_DEPTH = 8;

    /** 2,457,600 Hz crystal / 4 = 614,400 instruction cycles per second. */
    public static final double INSTRUCTION_CLOCK_HZ = 614_400.0;
    public static final double NANOS_PER_CYCLE = 1_000_000_000.0 / INSTRUCTION_CLOCK_HZ;

    /** 614,400 Hz / 2400 baud = 256 instruction cycles per serial bit (exact). */
    private static final int CYCLES_PER_BIT = 256;
    private static final int HALF_BIT_CYCLES = CYCLES_PER_BIT / 2;

    // --- SFR Addresses (7-bit offset within bank) ---
    private static final int REG_INDF = 0x00;
    private static final int REG_TMR0 = 0x01;       // Bank 0: TMR0, Bank 1: OPTION_REG
    private static final int REG_PCL = 0x02;
    private static final int REG_STATUS = 0x03;
    private static final int REG_FSR = 0x04;
    private static final int REG_PORTA = 0x05;      // Bank 0: PORTA, Bank 1: TRISA
    private static final int REG_PORTB = 0x06;      // Bank 0: PORTB, Bank 1: TRISB
    private static final int REG_PCLATH = 0x0A;
    private static final int REG_INTCON = 0x0B;
    private static final int REG_PIR1 = 0x0C;       // Bank 0: PIR1, Bank 1: PIE1
    private static final int REG_PCON = 0x0E;       // Bank 1: PCON
    private static final int REG_CMCON = 0x1F;      // Bank 0: CMCON, Bank 1: VRCON

    // --- STATUS bit masks ---
    public static final int STATUS_C = 0x01;
    public static final int STATUS_DC = 0x02;
    public static final int STATUS_Z = 0x04;
    public static final int STATUS_NOT_PD = 0x08;
    public static final int STATUS_NOT_TO = 0x10;
    public static final int STATUS_RP0 = 0x20;
    public static final int STATUS_RP1 = 0x40;
    public static final int STATUS_IRP = 0x80;

    // --- INTCON bit masks ---
    public static final int INTCON_RBIF = 0x01;
    public static final int INTCON_INTF = 0x02;
    public static final int INTCON_T0IF = 0x04;
    public static final int INTCON_RBIE = 0x08;
    public static final int INTCON_INTE = 0x10;
    public static final int INTCON_T0IE = 0x20;
    public static final int INTCON_PEIE = 0x40;
    public static final int INTCON_GIE = 0x80;

    // --- Program Memory & Config ---
    public final int[] programMemory = new int[PROGRAM_MEMORY_WORDS];
    public int configWord = 0x3FFF;

    // --- CPU Registers & Banked File Registers ---
    public int pc = 0;
    public int w = 0;
    public int status = 0x18;       // /TO=1, /PD=1 on POR
    public int fsr = 0;
    public int pclath = 0;
    public int intcon = 0;
    public int pir1 = 0;
    public int pie1 = 0;
    public int cmcon = 0;
    public int vrcon = 0;
    public int pcon = 0;
    public int optionReg = 0xFF;
    public int trisA = 0x1F;        // RA0..RA4 default inputs
    public int trisB = 0xFF;        // RB0..RB7 default inputs
    public int portALatch = 0;
    public int portBLatch = 0;
    public int tmr0 = 0;

    /** Raw 256-byte file register array (GPRs live at 0x20..0x7F and 0xA0..0xBF). */
    public final int[] ram = new int[256];

    private final int[] stack = new int[STACK_DEPTH];
    private int stackPtr = 0;

    // --- Timer0 & Prescaler State ---
    private int prescalerCounter = 0;
    private int tmr0InhibitCycles = 0;
    private boolean tmr0WrittenThisStep = false;
    private boolean pcModifiedThisStep = false;
    private boolean sleeping = false;

    // --- Cycle Counter ---
    public long totalCycles = 0;

    // --- Board Peripherals (Strategy MM) ---
    private ConsoleController controller;
    private BiConsumer<Integer, Integer> serialFrameListener;

    /** Active-high option jumper mask (bit 7 = J1-A/J6-1 ... bit 3 = J1-E/J6-5). */
    private volatile int optionJumperMask = 0x00;

    /** Active keypad coordinates (-1 = no key pressed). */
    private volatile int targetCol = -1;
    private volatile int targetRow = -1;

    /** AC Power sense input on PORTB,0 (PwrOnF). */
    private volatile boolean powerOn = true;

    /** Current Clock Running LED output state (PORTA,1 / Led2F, active HIGH). */
    private boolean clockLedOn = false;

    // --- Virtual 2400-Baud Serial Receiver (PORTA,0 / QoutF, inverted) ---
    private int lastTxLine = 1;     // Idle HIGH (MARK)
    private int rxState = 0;        // 0=IDLE, 1=START, 2=DATA, 3=STOP
    private int rxCounter = 0;
    private int rxBitIndex = 0;
    private int rxByte = 0;
    private int rxLowByte = -1;

    public Pic16C622A() {
        clearMemory();
        reset();
    }

    @Override
    public void setController(ConsoleController controller) {
        this.controller = controller;
    }

    /**
     * Optional headless callback invoked whenever a complete 2-byte GBW serial
     * frame (lowByte, highByte) is decoded from PORTA,0 (QoutF). Useful for
     * unit tests and diagnostic tooling.
     */
    public void setSerialFrameListener(BiConsumer<Integer, Integer> listener) {
        this.serialFrameListener = listener;
    }

    /** Returns the live Clock Running LED state driven by PORTA,1 (Led2F). */
    public boolean isClockLedOn() {
        return clockLedOn;
    }

    /** Controls AC power sense on PORTB,0 (PwrOnF); defaults to true. */
    public void setPowerOn(boolean powerOn) {
        this.powerOn = powerOn;
    }

    @Override
    public void clearMemory() {
        Arrays.fill(programMemory, 0x3FFF);
        Arrays.fill(ram, 0);
        configWord = 0x3FFF;
    }

    @Override
    public void reset() {
        pc = 0;
        w = 0;
        status = STATUS_NOT_TO | STATUS_NOT_PD; // 0x18
        fsr = 0;
        pclath = 0;
        intcon = 0;
        pir1 = 0;
        pie1 = 0;
        cmcon = 0;
        vrcon = 0;
        pcon = 0;
        optionReg = 0xFF;
        trisA = 0x1F;
        trisB = 0xFF;
        portALatch = 0;
        portBLatch = 0;
        tmr0 = 0;

        Arrays.fill(stack, 0);
        stackPtr = 0;

        prescalerCounter = 0;
        tmr0InhibitCycles = 0;
        tmr0WrittenThisStep = false;
        pcModifiedThisStep = false;
        sleeping = false;
        totalCycles = 0;

        lastTxLine = 1;
        rxState = 0;
        rxCounter = 0;
        rxBitIndex = 0;
        rxByte = 0;
        rxLowByte = -1;

        if (clockLedOn) {
            clockLedOn = false;
            if (controller != null) {
                controller.updateHandheldLEDs(false, false);
            }
        }
    }

    private static final String FIRMWARE_SUBFOLDER = "PIC16C622A/";

    @Override
    public void loadFirmware(String hexFile) throws Exception {
        String resolvedPath = (hexFile != null && !hexFile.contains("/") && !hexFile.contains("\\"))
                ? FIRMWARE_SUBFOLDER + hexFile
                : hexFile;
        this.configWord = IntelHexLoader.loadPic14Bit(resolvedPath, programMemory);
    }

    @Override
    public long getTotalCycles() {
        return totalCycles;
    }

    @Override
    public double getNanosPerCycle() {
        return NANOS_PER_CYCLE;
    }

    @Override
    public long getThrottleIntervalCycles() {
        // ~25,000 cycles at 614.4 kHz ≈ 40.7 ms per pacing check (matches 1802 responsiveness)
        return 25000L;
    }

    @Override
    public void setOptionJumpers(int activeHighMask) {
        this.optionJumperMask = activeHighMask & 0xFF;
    }

    @Override
    public void pressKey(int col, int row) {
        this.targetCol = col;
        this.targetRow = row;
    }

    @Override
    public void releaseKey() {
        this.targetCol = -1;
        this.targetRow = -1;
    }

    @Override
    public void saveNVRAM(String filename) {
        try (FileOutputStream fos = new FileOutputStream(filename)) {
            // Save 96 Bank-0 GPRs (0x20..0x7F) + 32 Bank-1 GPRs (0xA0..0xBF) = 128 bytes
            for (int addr = 0x20; addr <= 0x7F; addr++) {
                fos.write(ram[addr] & 0xFF);
            }
            for (int addr = 0xA0; addr <= 0xBF; addr++) {
                fos.write(ram[addr] & 0xFF);
            }
        } catch (Exception e) {
            System.err.println("Failed to save PIC16 NVRAM: " + e.getMessage());
        }
    }

    @Override
    public void loadNVRAM(String filename) {
        File file = new File(filename);
        if (!file.exists()) {
            return;
        }
        try (FileInputStream fis = new FileInputStream(file)) {
            byte[] data = fis.readAllBytes();
            if (data.length != 128) {
                return;
            }
            int idx = 0;
            for (int addr = 0x20; addr <= 0x7F; addr++) {
                ram[addr] = data[idx++] & 0xFF;
            }
            for (int addr = 0xA0; addr <= 0xBF; addr++) {
                ram[addr] = data[idx++] & 0xFF;
            }
            System.out.println("Loaded PIC16 NVRAM snapshot from " + filename);
        } catch (Exception e) {
            System.err.println("Failed to load PIC16 NVRAM: " + e.getMessage());
        }
    }

    // =========================================================================
    // CPU EXECUTION CORE
    // =========================================================================

    @Override
    public void step() {
        // 1. Check for pending enabled interrupts before fetching next instruction
        if (hasPendingInterrupt()) {
            sleeping = false;
            if ((intcon & INTCON_GIE) != 0) {
                intcon &= ~INTCON_GIE;
                pushStack(pc);
                pc = 0x0004;
                advanceCycles(2, false);
                return;
            }
        }

        if (sleeping) {
            advanceCycles(1, false);
            return;
        }

        // 2. Fetch 14-bit instruction and advance PC
        int instr = programMemory[pc] & 0x3FFF;
        pc = (pc + 1) & PC_MASK;

        tmr0WrittenThisStep = false;
        pcModifiedThisStep = false;

        // 3. Decode and execute
        int cycles = executeInstruction(instr);
        if (pcModifiedThisStep && cycles < 2) {
            cycles = 2;
        }

        // 4. Advance TMR0, prescaler, and virtual 2400-baud UART
        advanceCycles(cycles, tmr0WrittenThisStep);
    }

    private boolean hasPendingInterrupt() {
        if ((intcon & INTCON_T0IE) != 0 && (intcon & INTCON_T0IF) != 0) {
            return true;
        }
        if ((intcon & INTCON_INTE) != 0 && (intcon & INTCON_INTF) != 0) {
            return true;
        }
        if ((intcon & INTCON_RBIE) != 0 && (intcon & INTCON_RBIF) != 0) {
            return true;
        }
        return (intcon & INTCON_PEIE) != 0 && ((pie1 & pir1 & 0x40) != 0);
    }

    private int executeInstruction(int instr) {
        int top2 = (instr >>> 12) & 0x03;

        switch (top2) {
            case 0x0:
                return executeByteOriented(instr);
            case 0x1:
                return executeBitOriented(instr);
            case 0x2: {
                // CALL (10 0 kkk...) or GOTO (10 1 kkk...)
                int target = (((pclath & 0x18) << 8) | (instr & 0x07FF)) & PC_MASK;
                if ((instr & 0x0800) == 0) {
                    pushStack(pc);
                }
                pc = target;
                return 2;
            }
            case 0x3:
                return executeLiteral(instr);
            default:
                return 1;
        }
    }

    private int executeByteOriented(int instr) {
        int op = (instr >>> 8) & 0x0F;
        int d = (instr >>> 7) & 0x01;
        int f = instr & 0x7F;

        switch (op) {
            case 0x0:
                if (d == 1) {
                    // MOVWF f
                    writeFile(f, w);
                    return 1;
                }
                // Miscellaneous control instructions (00 0000 0 fffffff)
                switch (instr) {
                    case 0x0008: // RETURN
                        pc = popStack();
                        return 2;
                    case 0x0009: // RETFIE
                        pc = popStack();
                        intcon |= INTCON_GIE;
                        return 2;
                    case 0x0063: // SLEEP
                        status = (status | STATUS_NOT_TO) & ~STATUS_NOT_PD;
                        if ((optionReg & 0x08) != 0) {
                            prescalerCounter = 0;
                        }
                        sleeping = true;
                        return 1;
                    case 0x0064: // CLRWDT
                        status |= (STATUS_NOT_TO | STATUS_NOT_PD);
                        if ((optionReg & 0x08) != 0) {
                            prescalerCounter = 0;
                        }
                        return 1;
                    default:
                        // NOP (0x0000, 0x0020, 0x0040, 0x0060)
                        return 1;
                }

            case 0x1:
                if (d == 0) {
                    // CLRW
                    w = 0;
                    setZ(true);
                } else {
                    // CLRF f
                    writeFile(f, 0);
                    setZ(true);
                }
                return 1;

            case 0x2: {
                // SUBWF f, d  -> (f) - (W); C=1 if no borrow (f >= W)
                int val = readFile(f);
                int result = (val - w) & 0xFF;
                setCarryFlags(val >= w, (val & 0x0F) >= (w & 0x0F), result == 0);
                storeResult(f, d, result);
                return 1;
            }

            case 0x3: {
                // DECF f, d
                int result = (readFile(f) - 1) & 0xFF;
                setZ(result == 0);
                storeResult(f, d, result);
                return 1;
            }

            case 0x4: {
                // IORWF f, d
                int result = (w | readFile(f)) & 0xFF;
                setZ(result == 0);
                storeResult(f, d, result);
                return 1;
            }

            case 0x5: {
                // ANDWF f, d
                int result = (w & readFile(f)) & 0xFF;
                setZ(result == 0);
                storeResult(f, d, result);
                return 1;
            }

            case 0x6: {
                // XORWF f, d
                int result = (w ^ readFile(f)) & 0xFF;
                setZ(result == 0);
                storeResult(f, d, result);
                return 1;
            }

            case 0x7: {
                // ADDWF f, d
                int val = readFile(f);
                int sum = val + w;
                int result = sum & 0xFF;
                setCarryFlags(sum > 0xFF, ((val & 0x0F) + (w & 0x0F)) > 0x0F, result == 0);
                storeResult(f, d, result);
                return 1;
            }

            case 0x8: {
                // MOVF f, d
                int val = readFile(f);
                setZ(val == 0);
                storeResult(f, d, val);
                return 1;
            }

            case 0x9: {
                // COMF f, d
                int result = (~readFile(f)) & 0xFF;
                setZ(result == 0);
                storeResult(f, d, result);
                return 1;
            }

            case 0xA: {
                // INCF f, d
                int result = (readFile(f) + 1) & 0xFF;
                setZ(result == 0);
                storeResult(f, d, result);
                return 1;
            }

            case 0xB: {
                // DECFSZ f, d (no flags affected)
                int result = (readFile(f) - 1) & 0xFF;
                storeResult(f, d, result);
                if (result == 0) {
                    pc = (pc + 1) & PC_MASK;
                    return 2;
                }
                return 1;
            }

            case 0xC: {
                // RRF f, d (through Carry; only C affected)
                int val = readFile(f);
                int oldC = status & STATUS_C;
                int newC = val & 0x01;
                int result = ((oldC << 7) | (val >>> 1)) & 0xFF;
                setC(newC != 0);
                storeResult(f, d, result);
                return 1;
            }

            case 0xD: {
                // RLF f, d (through Carry; only C affected)
                int val = readFile(f);
                int oldC = status & STATUS_C;
                int newC = (val >>> 7) & 0x01;
                int result = ((val << 1) | oldC) & 0xFF;
                setC(newC != 0);
                storeResult(f, d, result);
                return 1;
            }

            case 0xE: {
                // SWAPF f, d (no flags affected)
                int val = readFile(f);
                int result = ((val & 0x0F) << 4) | ((val >>> 4) & 0x0F);
                storeResult(f, d, result);
                return 1;
            }

            case 0xF: {
                // INCFSZ f, d (no flags affected)
                int result = (readFile(f) + 1) & 0xFF;
                storeResult(f, d, result);
                if (result == 0) {
                    pc = (pc + 1) & PC_MASK;
                    return 2;
                }
                return 1;
            }

            default:
                return 1;
        }
    }

    private int executeBitOriented(int instr) {
        int op = (instr >>> 10) & 0x03;
        int bit = (instr >>> 7) & 0x07;
        int f = instr & 0x7F;
        int mask = 1 << bit;

        switch (op) {
            case 0x0: // BCF f, b
                writeFile(f, readFile(f) & ~mask);
                return 1;
            case 0x1: // BSF f, b
                writeFile(f, readFile(f) | mask);
                return 1;
            case 0x2: // BTFSC f, b
                if ((readFile(f) & mask) == 0) {
                    pc = (pc + 1) & PC_MASK;
                    return 2;
                }
                return 1;
            case 0x3: // BTFSS f, b
                if ((readFile(f) & mask) != 0) {
                    pc = (pc + 1) & PC_MASK;
                    return 2;
                }
                return 1;
            default:
                return 1;
        }
    }

    private int executeLiteral(int instr) {
        int k = instr & 0xFF;
        int subOp = (instr >>> 8) & 0x0F;

        if ((subOp & 0x0C) == 0x00) {
            // MOVLW k (11 00xx kkkkkkkk)
            w = k;
            return 1;
        }
        if ((subOp & 0x0C) == 0x04) {
            // RETLW k (11 01xx kkkkkkkk)
            w = k;
            pc = popStack();
            return 2;
        }
        switch (subOp) {
            case 0x8: // IORLW k
                w = (w | k) & 0xFF;
                setZ(w == 0);
                return 1;
            case 0x9: // ANDLW k
                w = (w & k) & 0xFF;
                setZ(w == 0);
                return 1;
            case 0xA: // XORLW k
                w = (w ^ k) & 0xFF;
                setZ(w == 0);
                return 1;
            case 0xC:
            case 0xD: {
                // SUBLW k  -> k - W; C=1 if no borrow (k >= W)
                int result = (k - w) & 0xFF;
                setCarryFlags(k >= w, (k & 0x0F) >= (w & 0x0F), result == 0);
                w = result;
                return 1;
            }
            case 0xE:
            case 0xF: {
                // ADDLW k
                int sum = k + w;
                int result = sum & 0xFF;
                setCarryFlags(sum > 0xFF, ((k & 0x0F) + (w & 0x0F)) > 0x0F, result == 0);
                w = result;
                return 1;
            }
            default:
                return 1;
        }
    }

    // =========================================================================
    // REGISTER FILE & BANKING
    // =========================================================================

    private void storeResult(int f, int d, int value) {
        if (d == 0) {
            w = value & 0xFF;
        } else {
            writeFile(f, value);
        }
    }

    private int resolveAddress(int f) {
        int offset = f & 0x7F;
        if (offset == REG_INDF) {
            // Indirect addressing uses FSR directly (bit 7 selects bank on PIC16C622A)
            if ((fsr & 0x7F) == REG_INDF) {
                return -1; // Reading/writing INDF via FSR==0 returns 0 / no-op
            }
            return fsr & 0xFF;
        }
        int bank = ((status & STATUS_RP0) != 0) ? 0x80 : 0x00;
        return bank | offset;
    }

    public int readFile(int f) {
        int fullAddr = resolveAddress(f);
        if (fullAddr < 0) {
            return 0;
        }
        return readAbsoluteRegister(fullAddr);
    }

    public void writeFile(int f, int value) {
        int fullAddr = resolveAddress(f);
        if (fullAddr < 0) {
            return;
        }
        writeAbsoluteRegister(fullAddr, value & 0xFF);
    }

    private int readAbsoluteRegister(int addr) {
        int offset = addr & 0x7F;
        boolean bank1 = (addr & 0x80) != 0;

        // Mirrored SFRs across both banks
        switch (offset) {
            case REG_INDF:
                return 0;
            case REG_PCL:
                return pc & 0xFF;
            case REG_STATUS:
                return status & 0xFF;
            case REG_FSR:
                return fsr & 0xFF;
            case REG_PCLATH:
                return pclath & 0x1F;
            case REG_INTCON:
                return intcon & 0xFF;
            default:
                break;
        }

        if (!bank1) {
            // Bank 0
            switch (offset) {
                case REG_TMR0:
                    return tmr0 & 0xFF;
                case REG_PORTA:
                    return ((portALatch & ~trisA) | (readExternalPortA() & trisA)) & 0x1F;
                case REG_PORTB:
                    return ((portBLatch & ~trisB) | (readExternalPortB() & trisB)) & 0xFF;
                case REG_PIR1:
                    return pir1 & 0x40;
                case REG_CMCON:
                    return cmcon & 0xCF;
                default:
                    if (offset >= 0x20 && offset <= 0x7F) {
                        return ram[offset] & 0xFF;
                    }
                    return 0;
            }
        } else {
            // Bank 1
            switch (offset) {
                case REG_TMR0: // OPTION_REG
                    return optionReg & 0xFF;
                case REG_PORTA: // TRISA
                    return trisA & 0x1F;
                case REG_PORTB: // TRISB
                    return trisB & 0xFF;
                case REG_PIR1: // PIE1
                    return pie1 & 0x40;
                case REG_PCON:
                    return pcon & 0x03;
                case REG_CMCON: // VRCON
                    return vrcon & 0xEF;
                default:
                    if (addr >= 0xA0 && addr <= 0xBF) {
                        return ram[addr] & 0xFF;
                    }
                    return 0;
            }
        }
    }

    private void writeAbsoluteRegister(int addr, int value) {
        int offset = addr & 0x7F;
        boolean bank1 = (addr & 0x80) != 0;

        // Mirrored SFRs across both banks
        switch (offset) {
            case REG_INDF:
                return;
            case REG_PCL:
                pc = (((pclath & 0x1F) << 8) | (value & 0xFF)) & PC_MASK;
                pcModifiedThisStep = true;
                return;
            case REG_STATUS:
                // /TO (bit 4) and /PD (bit 3) are read-only via normal writes
                status = (status & (STATUS_NOT_TO | STATUS_NOT_PD))
                        | (value & ~(STATUS_NOT_TO | STATUS_NOT_PD));
                return;
            case REG_FSR:
                fsr = value & 0xFF;
                return;
            case REG_PCLATH:
                pclath = value & 0x1F;
                return;
            case REG_INTCON:
                intcon = value & 0xFF;
                return;
            default:
                break;
        }

        if (!bank1) {
            // Bank 0
            switch (offset) {
                case REG_TMR0:
                    tmr0 = value & 0xFF;
                    if ((optionReg & 0x08) == 0) {
                        prescalerCounter = 0;
                    }
                    tmr0InhibitCycles = 2;
                    tmr0WrittenThisStep = true;
                    return;
                case REG_PORTA:
                    portALatch = value & 0x1F;
                    updateClockLedOutput();
                    return;
                case REG_PORTB:
                    portBLatch = value & 0xFF;
                    return;
                case REG_PIR1:
                    pir1 = value & 0x40;
                    return;
                case REG_CMCON:
                    cmcon = value & 0x0F;
                    return;
                default:
                    if (offset >= 0x20 && offset <= 0x7F) {
                        ram[offset] = value & 0xFF;
                    }
                    return;
            }
        } else {
            // Bank 1
            switch (offset) {
                case REG_TMR0: { // OPTION_REG
                    boolean psaChanged = ((optionReg ^ value) & 0x08) != 0;
                    optionReg = value & 0xFF;
                    if (psaChanged) {
                        prescalerCounter = 0;
                    }
                    return;
                }
                case REG_PORTA: // TRISA
                    trisA = value & 0x1F;
                    updateClockLedOutput();
                    return;
                case REG_PORTB: // TRISB
                    trisB = value & 0xFF;
                    return;
                case REG_PIR1: // PIE1
                    pie1 = value & 0x40;
                    return;
                case REG_PCON:
                    pcon = value & 0x03;
                    return;
                case REG_CMCON: // VRCON
                    vrcon = value & 0xEF;
                    return;
                default:
                    if (addr >= 0xA0 && addr <= 0xBF) {
                        ram[addr] = value & 0xFF;
                    }
                    return;
            }
        }
    }

    // =========================================================================
    // STRATEGY MM BOARD PERIPHERAL WIRING
    // =========================================================================

    private int readExternalPortA() {
        // PORTA pins are all configured as outputs on Strategy MM
        return 0x1F;
    }

    private int readExternalPortB() {
        // Default: RB1..RB7 pulled HIGH (1); RB0 (PwrOnF) reflects AC power state
        int pins = 0xFE | (powerOn ? 0x01 : 0x00);

        // Keypad Matrix Rows (PORTA,2..4, active LOW outputs)
        boolean row0Active = ((trisA & 0x04) == 0) && ((portALatch & 0x04) == 0);
        boolean row1Active = ((trisA & 0x08) == 0) && ((portALatch & 0x08) == 0);
        boolean row2Active = ((trisA & 0x10) == 0) && ((portALatch & 0x10) == 0);

        int col = this.targetCol;
        int row = this.targetRow;
        if (col >= 0 && col <= 5) {
            if ((row == 0 && row0Active) || (row == 1 && row1Active) || (row == 2 && row2Active)) {
                pins &= ~(1 << (col + 1)); // Column0F..Column5F = PORTB,1..6 (active LOW)
            }
        }

        // Option Jumper Bank + Remote Handheld Clock Switch (PORTB,7 JenableF, active LOW)
        boolean jEnableActive = ((trisB & 0x80) == 0) && ((portBLatch & 0x80) == 0);
        if (jEnableActive) {
            int jumpers = this.optionJumperMask;
            if ((jumpers & 0x80) != 0) pins &= ~0x02; // J1-A (Pin 1) -> Column0F (RB1)
            if ((jumpers & 0x40) != 0) pins &= ~0x04; // J1-B (Pin 2) -> Column1F (RB2)
            if ((jumpers & 0x20) != 0) pins &= ~0x08; // J1-C (Pin 3) -> Column2F (RB3)
            if ((jumpers & 0x10) != 0) pins &= ~0x10; // J1-D (Pin 4) -> Column3F (RB4)
            if ((jumpers & 0x08) != 0) pins &= ~0x20; // J1-E (Pin 5) -> Column4F (RB5)

            // Remote Wired Clock On/Off Switch -> Column5F (RB6)
            // Supports both standard handheld FXML coordinate (7,4) and native matrix slot (5,3)
            if ((col == 7 && row == 4) || (col == 5 && row == 3)) {
                pins &= ~0x40;
            }
        }

        return pins & 0xFF;
    }

    private void updateClockLedOutput() {
        boolean ledNow = ((trisA & 0x02) == 0) && ((portALatch & 0x02) != 0);
        if (ledNow != clockLedOn) {
            clockLedOn = ledNow;
            if (controller != null) {
                controller.updateHandheldLEDs(clockLedOn, false);
            }
        }
    }

    // =========================================================================
    // TIMERS & VIRTUAL 2400-BAUD UART RECEIVER
    // =========================================================================

    private void advanceCycles(int cycles, boolean skipTmr0Tick) {
        totalCycles += cycles;

        if (!skipTmr0Tick) {
            tickTimer0(cycles);
        }

        tickSerialReceiver(cycles);
    }

    private void tickTimer0(int cycles) {
        // Only increment on internal instruction clock (T0CS == 0)
        if ((optionReg & 0x20) != 0) {
            return;
        }

        boolean prescalerToTmr0 = (optionReg & 0x08) == 0;
        int prescalerRatio = 2 << (optionReg & 0x07);

        for (int i = 0; i < cycles; i++) {
            if (tmr0InhibitCycles > 0) {
                tmr0InhibitCycles--;
                continue;
            }

            if (prescalerToTmr0) {
                prescalerCounter++;
                if (prescalerCounter >= prescalerRatio) {
                    prescalerCounter = 0;
                    incrementTmr0();
                }
            } else {
                incrementTmr0();
            }
        }
    }

    private void incrementTmr0() {
        tmr0 = (tmr0 + 1) & 0xFF;
        if (tmr0 == 0) {
            intcon |= INTCON_T0IF;
        }
    }

    private void tickSerialReceiver(int cycles) {
        // PCB line driver inverts PORTA,0 (QoutF): QoutF=0 -> TTL HIGH (1), QoutF=1 -> TTL LOW (0)
        int qOutPin = ((trisA & 0x01) == 0) ? (portALatch & 0x01) : 0;
        int txLine = (qOutPin == 0) ? 1 : 0;

        if (rxState == 0) {
            // Detect START bit falling edge (1 -> 0)
            if (lastTxLine == 1 && txLine == 0) {
                rxState = 1;
                rxCounter = HALF_BIT_CYCLES; // Wait half a bit (128 cycles) to sample center
            }
        } else {
            rxCounter -= cycles;
            if (rxCounter <= 0) {
                if (rxState == 1) {
                    // Confirm START bit is still LOW
                    if (txLine == 0) {
                        rxState = 2;
                        rxCounter += CYCLES_PER_BIT;
                        rxBitIndex = 0;
                        rxByte = 0;
                    } else {
                        rxState = 0; // Glitch
                    }
                } else if (rxState == 2) {
                    // Sample 8 DATA bits (LSB first)
                    rxByte |= (txLine << rxBitIndex);
                    rxBitIndex++;
                    rxCounter += CYCLES_PER_BIT;
                    if (rxBitIndex >= 8) {
                        rxState = 3;
                    }
                } else if (rxState == 3) {
                    // Sample STOP bit (expected HIGH)
                    if (txLine == 1) {
                        processSerialByte(rxByte);
                    }
                    rxState = 0;
                }
            }
        }

        lastTxLine = txLine;
    }

    private void processSerialByte(int b) {
        if ((b & 0x80) == 0) {
            rxLowByte = b;
        } else if (rxLowByte != -1) {
            int low = rxLowByte;
            rxLowByte = -1;
            if (controller != null) {
                controller.receiveSerialFrame(low, b);
            }
            if (serialFrameListener != null) {
                serialFrameListener.accept(low, b);
            }
        }
    }

    // =========================================================================
    // STACK & FLAG HELPERS
    // =========================================================================

    private void pushStack(int address) {
        stack[stackPtr] = address & PC_MASK;
        stackPtr = (stackPtr + 1) & (STACK_DEPTH - 1);
    }

    private int popStack() {
        stackPtr = (stackPtr - 1) & (STACK_DEPTH - 1);
        return stack[stackPtr] & PC_MASK;
    }

    private void setZ(boolean zero) {
        if (zero) {
            status |= STATUS_Z;
        } else {
            status &= ~STATUS_Z;
        }
    }

    private void setC(boolean carry) {
        if (carry) {
            status |= STATUS_C;
        } else {
            status &= ~STATUS_C;
        }
    }

    private void setCarryFlags(boolean carry, boolean digitCarry, boolean zero) {
        status &= ~(STATUS_C | STATUS_DC | STATUS_Z);
        if (carry) status |= STATUS_C;
        if (digitCarry) status |= STATUS_DC;
        if (zero) status |= STATUS_Z;
    }
}
