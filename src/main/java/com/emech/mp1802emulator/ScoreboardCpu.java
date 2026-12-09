package com.emech.mp1802emulator;

/**
 * Common hardware/CPU abstraction for Electro-Mech scoreboard control console
 * microprocessors (e.g., Harris CDP1802ACE COSMAC, Microchip PIC16C622A, and
 * future PIC microcontrollers).
 */
public interface ScoreboardCpu {

    /** Connects this CPU to the UI controller for LCD, LED, and serial callbacks. */
    void setController(ConsoleController controller);

    /** Performs a hardware reset (registers, timers, latches, cycle counter). */
    void reset();

    /** Clears memory prior to a cold boot or firmware reload. */
    void clearMemory();

    /** Loads a firmware image from the classpath firmware/ directory. */
    void loadFirmware(String hexFile) throws Exception;

    /** Executes one instruction/machine step and advances internal timers and UART. */
    void step();

    /** Total elapsed CPU cycles since the last reset (used for real-time pacing). */
    long getTotalCycles();

    /** Target real-time duration per cycle in nanoseconds. */
    double getNanosPerCycle();

    /** Number of cycles between real-time throttle checks (~20-45 ms wall time). */
    default long getThrottleIntervalCycles() {
        return 10000L;
    }

    /**
     * Sets the active-high option jumper bitmask (bit 7 = pin 1 ... bit 0 = pin 8).
     * Each CPU maps this to its native hardware polarity and port wiring internally.
     */
    void setOptionJumpers(int activeHighMask);

    /** Reports a pressed button at matrix coordinates (col, row). */
    void pressKey(int col, int row);

    /** Releases any currently held matrix button. */
    void releaseKey();

    /** Persists volatile RAM to an NVRAM snapshot file on disk. */
    void saveNVRAM(String filename);

    /** Restores volatile RAM from an NVRAM snapshot file on disk (if present). */
    void loadNVRAM(String filename);
}
