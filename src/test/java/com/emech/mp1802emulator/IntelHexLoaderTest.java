/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/UnitTests/JUnit5TestClass.java to edit this template
 */
package com.emech.mp1802emulator;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class IntelHexLoaderTest {

    @Test
    public void testLoadB23Hex() {
        Cosmac1802 cpu = new Cosmac1802();
        
        try {
            IntelHexLoader.load("Cosmac1802/B23.HEX", cpu.memory);
        } catch (Exception e) {
            fail("Failed to load HEX file: " + e.getMessage());
        }
        
        // Assert the bootstrap sequence is correctly loaded at 0x0000
        assertEquals(0x71, cpu.memory[0x0000], "Address 0x0000 should be 0x71 (DIS)");
        assertEquals(0x00, cpu.memory[0x0001], "Address 0x0001 should be 0x00");
        assertEquals(0x7B, cpu.memory[0x0002], "Address 0x0002 should be 0x7B (SEQ)");
        
        // Check a byte further down based on the second line of the hex file:
        // :10 0010 00 F8...
        assertEquals(0xF8, cpu.memory[0x0010], "Address 0x0010 should be 0xF8");
    }

    @Test
    public void testLoadB23HexCaseInsensitive() throws Exception {
        Cosmac1802 cpu = new Cosmac1802();
        IntelHexLoader.load("Cosmac1802/b23.hex", cpu.memory);
        assertEquals(0x71, cpu.memory[0x0000], "Address 0x0000 should be 0x71 (DIS)");
        assertEquals(0xF8, cpu.memory[0x0010], "Address 0x0010 should be 0xF8");
    }

    @Test
    public void testCosmac1802BareFilenameRouting() throws Exception {
        Cosmac1802 cpu = new Cosmac1802();
        cpu.loadFirmware("B23.HEX");
        assertEquals(0x71, cpu.memory[0x0000], "Cosmac1802.loadFirmware should resolve bare filenames in Cosmac1802/");
        assertEquals(0xF8, cpu.memory[0x0010], "Address 0x0010 should be 0xF8");
    }

    @Test
    public void testLoadPic14BitHexSubfolderAndConfigWord() throws Exception {
        int[] rom = new int[2048];
        java.util.Arrays.fill(rom, 0x3FFF);

        // MC5.HEX starts with :10000000 0000 0000 0000 0029 542A C500 F63E 0318 ...
        // Word 0x0003 = 0x2900 (GOTO 0x100), Word 0x0004 = 0x2A54 (GOTO 0x254, ISR vector)
        int configWord = IntelHexLoader.loadPic14Bit("PIC16C622A/MC5.HEX", rom);
        assertEquals(0x0000, rom[0x0000], "Word 0x0000 should be NOP (0x0000)");
        assertEquals(0x2900, rom[0x0003], "Word 0x0003 should be GOTO 0x100 (0x2900)");
        assertEquals(0x2A54, rom[0x0004], "Word 0x0004 (ISR) should be GOTO 0x254 (0x2A54)");
        assertEquals(0x3FF1, configWord, "Config word at 0x2007 should be 0x3FF1");
    }

    @Test
    public void testLoadPic14BitCaseFallbackInSubfolder() throws Exception {
        int[] romB = new int[2048];
        int[] romC = new int[2048];
        // Actual files on disk are Mbbb.hex and Mbbc.hex (Title-Case stem, lowercase .hex)
        int cfgB = IntelHexLoader.loadPic14Bit("PIC16C622A/MBBB.HEX", romB);
        int cfgC = IntelHexLoader.loadPic14Bit("PIC16C622A/mbbc.hex", romC);
        assertEquals(0x3FF1, cfgB, "Mbbb.hex should resolve via case fallback");
        assertEquals(0x3FF1, cfgC, "Mbbc.hex should resolve via case fallback");
        assertEquals(0x2900, romB[0x0003], "Mbbb.hex word 0x0003 should be GOTO 0x100");
        assertEquals(0x2900, romC[0x0003], "Mbbc.hex word 0x0003 should be GOTO 0x100");
    }
}