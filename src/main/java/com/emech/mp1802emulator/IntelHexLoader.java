/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.emech.mp1802emulator;

/**
 *
 * @author CMcMichael
 */

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;

public class IntelHexLoader {

    /**
     * Parses an 8-bit Intel HEX file (e.g., COSMAC 1802) into the provided byte-per-slot memory array.
     */
    public static void load(String filename, int[] memory) throws Exception {
        java.io.InputStream is = openFirmwareStream(filename);
        if (is == null) {
            throw new java.io.FileNotFoundException("Could not find HEX file in classpath: " + filename);
        }

        try (java.io.BufferedReader br = new java.io.BufferedReader(new java.io.InputStreamReader(is))) {
            String line;
            int extendedAddr = 0;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || !line.startsWith(":")) {
                    continue;
                }
                int byteCount = Integer.parseInt(line.substring(1, 3), 16);
                int address = Integer.parseInt(line.substring(3, 7), 16);
                int recordType = Integer.parseInt(line.substring(7, 9), 16);

                if (recordType == 0x00) {
                    int baseAddr = extendedAddr + address;
                    for (int i = 0; i < byteCount; i++) {
                        int startIndex = 9 + (i * 2);
                        int dataByte = Integer.parseInt(line.substring(startIndex, startIndex + 2), 16);
                        int target = baseAddr + i;
                        if (target >= 0 && target < memory.length) {
                            memory[target] = dataByte;
                        }
                    }
                } else if (recordType == 0x04 && byteCount >= 2) {
                    extendedAddr = Integer.parseInt(line.substring(9, 13), 16) << 16;
                } else if (recordType == 0x01) {
                    break;
                }
            }
        }
    }

    /**
     * Parses a Microchip 14-bit INHX8M/INHX32 Intel HEX file (little-endian word pairs at byteAddress / 2)
     * into the provided 14-bit programMemory array.
     *
     * @return the 14-bit configuration word found at word address 0x2007 (or 0x3FFF if not present).
     */
    public static int loadPic14Bit(String filename, int[] programMemory) throws Exception {
        java.io.InputStream is = openFirmwareStream(filename);
        if (is == null) {
            throw new java.io.FileNotFoundException("Could not find PIC HEX file in classpath: " + filename);
        }

        int configWord = 0x3FFF;
        try (java.io.BufferedReader br = new java.io.BufferedReader(new java.io.InputStreamReader(is))) {
            String line;
            int extendedAddr = 0;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || !line.startsWith(":")) {
                    continue;
                }
                int byteCount = Integer.parseInt(line.substring(1, 3), 16);
                int address = Integer.parseInt(line.substring(3, 7), 16);
                int recordType = Integer.parseInt(line.substring(7, 9), 16);

                if (recordType == 0x00) {
                    int fullByteAddr = extendedAddr + address;
                    for (int i = 0; i + 1 < byteCount; i += 2) {
                        int idx = 9 + (i * 2);
                        int lowByte = Integer.parseInt(line.substring(idx, idx + 2), 16);
                        int highByte = Integer.parseInt(line.substring(idx + 2, idx + 4), 16);
                        int word14 = ((highByte << 8) | lowByte) & 0x3FFF;
                        int wordAddr = (fullByteAddr + i) >>> 1;
                        if (wordAddr >= 0 && wordAddr < programMemory.length) {
                            programMemory[wordAddr] = word14;
                        } else if (wordAddr == 0x2007) {
                            configWord = word14;
                        }
                    }
                } else if (recordType == 0x04 && byteCount >= 2) {
                    extendedAddr = Integer.parseInt(line.substring(9, 13), 16) << 16;
                } else if (recordType == 0x01) {
                    break;
                }
            }
        }
        return configWord;
    }

    /**
     * Opens a firmware resource from the classpath (supporting optional subdirectories such as
     * "PIC16C622A/Mbbb.hex"), falling back across filename case variants on case-sensitive filesystems.
     */
    private static java.io.InputStream openFirmwareStream(String filename) {
        if (filename == null || filename.isBlank()) {
            return null;
        }

        String normalized = filename.trim().replace('\\', '/');
        while (normalized.startsWith("/")) {
            normalized = normalized.substring(1);
        }

        for (String candidate : buildCaseCandidates(normalized)) {
            java.io.InputStream is = IntelHexLoader.class.getResourceAsStream("firmware/" + candidate);
            if (is != null) {
                return is;
            }
        }
        return null;
    }

    private static String[] buildCaseCandidates(String normalizedPath) {
        int lastSlash = normalizedPath.lastIndexOf('/');
        String dirPrefix = (lastSlash >= 0) ? normalizedPath.substring(0, lastSlash + 1) : "";
        String baseName = (lastSlash >= 0) ? normalizedPath.substring(lastSlash + 1) : normalizedPath;

        java.util.LinkedHashSet<String> candidates = new java.util.LinkedHashSet<>();
        candidates.add(dirPrefix + baseName);
        candidates.add(dirPrefix + baseName.toUpperCase(java.util.Locale.ROOT));
        candidates.add(dirPrefix + baseName.toLowerCase(java.util.Locale.ROOT));

        int dotIndex = baseName.lastIndexOf('.');
        if (dotIndex > 0) {
            String stem = baseName.substring(0, dotIndex);
            String ext = baseName.substring(dotIndex);
            String titleStem = Character.toUpperCase(stem.charAt(0))
                    + stem.substring(1).toLowerCase(java.util.Locale.ROOT);
            candidates.add(dirPrefix + stem.toUpperCase(java.util.Locale.ROOT) + ext.toLowerCase(java.util.Locale.ROOT));
            candidates.add(dirPrefix + stem.toLowerCase(java.util.Locale.ROOT) + ext.toUpperCase(java.util.Locale.ROOT));
            candidates.add(dirPrefix + titleStem + ext.toLowerCase(java.util.Locale.ROOT));
            candidates.add(dirPrefix + titleStem + ext.toUpperCase(java.util.Locale.ROOT));
        }
        return candidates.toArray(new String[0]);
    }
}
