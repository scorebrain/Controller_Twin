package com.emech.mp1802emulator;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit and real-firmware integration tests for {@link Pic16C622A}.
 */
public class Pic16C622ATest {

    private static void runCycles(Pic16C622A cpu, long targetCycles) {
        long end = cpu.getTotalCycles() + targetCycles;
        while (cpu.getTotalCycles() < end) {
            cpu.step();
        }
    }

    @Test
    void testAluAndStatusFlagSemantics() {
        Pic16C622A cpu = new Pic16C622A();
        // Program at 0x000:
        // 0: MOVLW 0x05          (3005)
        // 1: MOVWF 0x20          (00A0)
        // 2: MOVLW 0x03          (3003)
        // 3: SUBWF 0x20, W       (0220) -> 5 - 3 = 2, C=1 (no borrow), DC=1, Z=0
        // 4: SUBLW 0x01          (3C01) -> 1 - 2 = 0xFF, C=0 (borrow), DC=0, Z=0
        // 5: ADDLW 0x01          (3E01) -> 0xFF + 1 = 0x00, C=1, DC=1, Z=1
        // 6: MOVLW 0x2A          (302A)
        // 7: MOVWF 0x21          (00A1)
        // 8: SWAPF 0x21, W       (0E21) -> 0xA2 (must not alter Z=1)
        // 9: RRF   0x21, F       (0CA1) -> C=1 rotated into bit 7: (1<<7)|(0x2A>>1) = 0x95, new C=0
        // 10: RLF  0x21, F       (0DA1) -> (0x95<<1)|0 = 0x2A, new C=1
        int[] prog = {
                0x3005, 0x00A0, 0x3003, 0x0220, 0x3C01, 0x3E01,
                0x302A, 0x00A1, 0x0E21, 0x0CA1, 0x0DA1
        };
        System.arraycopy(prog, 0, cpu.programMemory, 0, prog.length);

        cpu.step(); // MOVLW 5
        cpu.step(); // MOVWF 0x20
        cpu.step(); // MOVLW 3
        cpu.step(); // SUBWF 0x20, W
        assertEquals(0x02, cpu.w);
        assertEquals(Pic16C622A.STATUS_C | Pic16C622A.STATUS_DC,
                cpu.status & (Pic16C622A.STATUS_C | Pic16C622A.STATUS_DC | Pic16C622A.STATUS_Z));

        cpu.step(); // SUBLW 1 -> 1 - 2 = 0xFF, C=0, DC=0, Z=0
        assertEquals(0xFF, cpu.w);
        assertEquals(0, cpu.status & (Pic16C622A.STATUS_C | Pic16C622A.STATUS_DC | Pic16C622A.STATUS_Z));

        cpu.step(); // ADDLW 1 -> 0x00, C=1, DC=1, Z=1
        assertEquals(0x00, cpu.w);
        assertEquals(Pic16C622A.STATUS_C | Pic16C622A.STATUS_DC | Pic16C622A.STATUS_Z,
                cpu.status & (Pic16C622A.STATUS_C | Pic16C622A.STATUS_DC | Pic16C622A.STATUS_Z));

        cpu.step(); // MOVLW 0x2A
        cpu.step(); // MOVWF 0x21
        cpu.step(); // SWAPF 0x21, W
        assertEquals(0xA2, cpu.w);
        assertNotEquals(0, cpu.status & Pic16C622A.STATUS_Z, "SWAPF must not affect STATUS.Z");

        cpu.step(); // RRF 0x21, F (old C=1, bit0=0)
        assertEquals(0x95, cpu.ram[0x21]);
        assertEquals(0, cpu.status & Pic16C622A.STATUS_C);

        cpu.step(); // RLF 0x21, F (old C=0, bit7=1)
        assertEquals(0x2A, cpu.ram[0x21]);
        assertNotEquals(0, cpu.status & Pic16C622A.STATUS_C);
    }

    @Test
    void testCallComputedLookupTableAndIndirectBanking() {
        Pic16C622A cpu = new Pic16C622A();
        // 0: MOVLW 0x02          (3002)
        // 1: CALL  0x005         (2005)
        // 2: MOVWF 0x25          (00A5)
        // 3: MOVLW 0xA0          (30A0) -> Bank 1 GPR via FSR bit 7
        // 4: MOVWF FSR           (0084)
        // 5: ADDWF PCL, F        (0782) -> lookup table at 0x005
        // 6: RETLW 0x11          (3411)
        // 7: RETLW 0x22          (3422)
        // 8: RETLW 0x33          (3433)
        cpu.programMemory[0] = 0x3002;
        cpu.programMemory[1] = 0x2005;
        cpu.programMemory[2] = 0x00A5;
        cpu.programMemory[3] = 0x30A0;
        cpu.programMemory[4] = 0x0084;
        cpu.programMemory[5] = 0x0782; // ADDWF PCL, F
        cpu.programMemory[6] = 0x3411;
        cpu.programMemory[7] = 0x3422;
        cpu.programMemory[8] = 0x3433;
        cpu.programMemory[9] = 0x3077; // MOVLW 0x77 (at 0x009 if jumped)

        // Continue after 4 at 0x005? Put indirect store at 0x010 and jump there from 0x005?
        // Easier: put lookup table at 0x010 so 0..5 run straight through!
        cpu.programMemory[1] = 0x2010; // CALL 0x010
        cpu.programMemory[5] = 0x305A; // MOVLW 0x5A
        cpu.programMemory[6] = 0x0080; // MOVWF INDF -> writes ram[0xA0]
        cpu.programMemory[7] = 0x1683; // BSF STATUS, RP0 (Bank 1)
        cpu.programMemory[8] = 0x0820; // MOVF 0x20, W (Bank 1 -> 0xA0)
        cpu.programMemory[0x10] = 0x0782; // ADDWF PCL, F
        cpu.programMemory[0x11] = 0x3411;
        cpu.programMemory[0x12] = 0x3422;
        cpu.programMemory[0x13] = 0x3433;

        cpu.step(); // MOVLW 2 (1)
        cpu.step(); // CALL 0x10 (2)
        assertEquals(0x010, cpu.pc);
        cpu.step(); // ADDWF PCL, F (2): PCL is 0x11, +2 = 0x13
        assertEquals(0x013, cpu.pc);
        cpu.step(); // RETLW 0x33 (2)
        assertEquals(0x33, cpu.w);
        assertEquals(0x002, cpu.pc);
        assertEquals(7, cpu.getTotalCycles(), "1 + 2 + 2 + 2 = 7 cycles");

        cpu.step(); // MOVWF 0x25
        assertEquals(0x33, cpu.ram[0x25]);

        cpu.step(); // MOVLW 0xA0
        cpu.step(); // MOVWF FSR
        cpu.step(); // MOVLW 0x5A
        cpu.step(); // MOVWF INDF -> ram[0xA0]
        assertEquals(0x5A, cpu.ram[0xA0]);

        cpu.step(); // BSF STATUS, RP0
        cpu.w = 0;
        cpu.step(); // MOVF 0x20, W (Bank 1 -> 0xA0)
        assertEquals(0x5A, cpu.w);
    }

    @Test
    void testTimer0Prescaler50HzInterrupt() {
        Pic16C622A cpu = new Pic16C622A();
        // Reset vector -> 0x010
        cpu.programMemory[0] = 0x2810; // GOTO 0x010
        // Interrupt vector at 0x004: increment ram[0x20], clear T0IF, RETFIE
        cpu.programMemory[4] = 0x0AA0; // INCF 0x20, F
        cpu.programMemory[5] = 0x110B; // BCF INTCON, 2 (T0IF)
        cpu.programMemory[6] = 0x0009; // RETFIE

        // Setup at 0x010: OPTION_REG = 0x87 (1:256), TMR0 = 208 (48 ticks -> 12,288 cycles), GIE+T0IE
        cpu.programMemory[0x10] = 0x1683; // BSF STATUS, RP0
        cpu.programMemory[0x11] = 0x3087; // MOVLW 0x87
        cpu.programMemory[0x12] = 0x0081; // MOVWF OPTION_REG
        cpu.programMemory[0x13] = 0x1283; // BCF STATUS, RP0
        cpu.programMemory[0x14] = 0x30D0; // MOVLW 208 (0xD0)
        cpu.programMemory[0x15] = 0x0081; // MOVWF TMR0
        cpu.programMemory[0x16] = 0x30A0; // MOVLW 0xA0 (GIE | T0IE)
        cpu.programMemory[0x17] = 0x008B; // MOVWF INTCON
        cpu.programMemory[0x18] = 0x2818; // GOTO 0x018 (idle spin)

        runCycles(cpu, 12_250);
        assertEquals(0, cpu.ram[0x20], "TMR0 must not overflow before 12,288 cycles");

        runCycles(cpu, 100);
        assertEquals(1, cpu.ram[0x20], "TMR0 must trigger interrupt right after 12,288 cycles (50 Hz)");
        assertNotEquals(0, cpu.intcon & Pic16C622A.INTCON_GIE, "RETFIE must re-enable GIE");
    }

    @Test
    void testBootMbbbEmitsSerialFramesAndRespondsToKeypadAndRemoteSwitch() throws Exception {
        Pic16C622A cpu = new Pic16C622A();
        List<int[]> frames = new ArrayList<>();
        cpu.setSerialFrameListener((low, high) -> frames.add(new int[]{low, high}));

        cpu.loadFirmware("PIC16C622A/Mbbb.hex");
        cpu.setOptionJumpers(0x80); // J1-A installed -> SwitchAF = 1 (0-99 score mode)

        // Boot past the 1-second startup delay (~1.1M cycles including 50Hz ISR overhead)
        runCycles(cpu, 1_200_000);

        assertFalse(frames.isEmpty(), "MBBB must emit 2400-baud GBW serial frames on boot");
        for (int[] frame : frames) {
            assertEquals(0, frame[0] & 0x80, "Low byte MSB must be 0");
            assertEquals(0x80, frame[1] & 0x80, "High byte MSB must be 1");
        }
        // Verify SwitchAF (bit 0 of KeyRow3 at RAM 85) latched J1-A jumper
        assertEquals(1, cpu.ram[85] & 0x01, "J1-A jumper must set SwitchAF in MBBB");
        assertEquals(0, cpu.ram[34], "Guest01 score should start at 0");
        assertFalse(cpu.isClockLedOn(), "Clock Running LED should start OFF");

        // Press Guest Score +1 (col=1, row=0) for ~80ms (4x 50Hz scans), then release
        int beforeKeyFrames = frames.size();
        cpu.pressKey(1, 0);
        runCycles(cpu, 50_000);
        cpu.releaseKey();
        runCycles(cpu, 60_000);

        assertEquals(1, cpu.ram[34], "Pressing Guest +1 (1,0) must increment Guest01 to 1");
        assertTrue(frames.size() > beforeKeyFrames, "Score change must transmit updated serial frames");

        // Toggle Clock ON via Remote Wired Clock Switch (col=7, row=4 -> PORTB,6 when JenableF=0)
        cpu.pressKey(7, 4);
        runCycles(cpu, 50_000);
        cpu.releaseKey();
        runCycles(cpu, 50_000);

        assertTrue(cpu.isClockLedOn(), "Remote Clock On/Off switch (7,4) must turn Clock LED ON");
    }

    @Test
    void testBootMbbcEmitsValidSerialFramesAndTogglesClockKey() throws Exception {
        Pic16C622A cpu = new Pic16C622A();
        List<int[]> frames = new ArrayList<>();
        cpu.setSerialFrameListener((low, high) -> frames.add(new int[]{low, high}));

        cpu.loadFirmware("PIC16C622A/Mbbc.hex");
        runCycles(cpu, 1_200_000);

        assertTrue(frames.size() >= 8, "MBBC must emit initial module frames on boot, got " + frames.size());
        assertFalse(cpu.isClockLedOn(), "Clock Running LED should start OFF");

        // Press on-console Clock On/Off key (col=3, row=1 -> Key13F)
        cpu.pressKey(3, 1);
        runCycles(cpu, 50_000);
        cpu.releaseKey();
        runCycles(cpu, 50_000);

        assertTrue(cpu.isClockLedOn(), "Console Clock On/Off key (3,1) must turn Clock LED ON in MBBC");
    }

    @Test
    void testBootMc5EmitsValidSerialFramesAndReadsJumpers() throws Exception {
        Pic16C622A cpu = new Pic16C622A();
        List<int[]> frames = new ArrayList<>();
        cpu.setSerialFrameListener((low, high) -> frames.add(new int[]{low, high}));

        cpu.loadFirmware("PIC16C622A/MC5.HEX");
        cpu.setOptionJumpers(0x00); // J1-A open
        runCycles(cpu, 1_200_000);

        assertTrue(frames.size() >= 6, "MC5 must emit initial GBW frames on boot, got " + frames.size());
        assertEquals(0, cpu.ram[85] & 0x01, "SwitchAF must be 0 when J1-A is open");

        // Increment Home Score +1 (col=4, row=0 -> Key04F)
        assertEquals(0, cpu.ram[32], "Home01 should start at 0");
        cpu.pressKey(4, 0);
        runCycles(cpu, 50_000);
        cpu.releaseKey();
        runCycles(cpu, 60_000);

        assertEquals(1, cpu.ram[32], "Pressing Home +1 (4,0) must increment Home01 to 1 in MC5");
    }

    @Test
    void testPlatformFactoryAndBareFilenameLoadingAndMbbcBank2Duplication() throws Exception {
        assertInstanceOf(Pic16C622A.class,
                ConsoleController.createCpuForPlatform("Strategy PIC16C622A MM Driver"));
        assertInstanceOf(Cosmac1802.class,
                ConsoleController.createCpuForPlatform("Time Mark 1802 MM Driver"));

        // Verify bare Manifest.ini filenames resolve through Pic16C622A.loadFirmware()
        Pic16C622A cpu = new Pic16C622A();
        java.util.Set<String> seenGbw = new java.util.HashSet<>();
        cpu.setSerialFrameListener((low, high) -> {
            int address = (high >> 2) & 0x1F;
            int group = (address / 16) + 1;
            int bank = ((address / 4) % 4) + 1;
            int word = (address % 4) + 1;
            seenGbw.add("" + group + bank + word);
        });

        cpu.loadFirmware("MBBC.HEX");
        cpu.setOptionJumpers(0b10000000); // MBBC.A: Runs to 99, 4D Timer
        runCycles(cpu, 1_200_000);

        // MBBC must emit both Group 1 Bank 3 (131..134) AND duplicated Bank 2 (121..124)
        for (String addr : new String[]{"111", "112", "113", "114", "121", "122", "123", "124", "131", "132", "133", "134"}) {
            assertTrue(seenGbw.contains(addr), "MBBC should emit GBW address " + addr + ", saw " + seenGbw);
        }

        // Verify bare MBBB.HEX and MC5.HEX also load cleanly
        Pic16C622A mbbb = new Pic16C622A();
        mbbb.loadFirmware("MBBB.HEX");
        assertNotEquals(0x3FFF, mbbb.programMemory[0x100]);

        Pic16C622A mc5 = new Pic16C622A();
        mc5.loadFirmware("MC5.HEX");
        assertNotEquals(0x3FFF, mc5.programMemory[0x100]);
    }
}
