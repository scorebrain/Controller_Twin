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
     * Parses an Intel HEX file and loads the data into the provided memory array.
     * @param filePath
     * @param memory
     * @throws java.io.IOException
     */
    public static void load(String filename, int[] memory) throws Exception {
        
        // 1. Request the file from the Java Classpath, relative to this class's package
        java.io.InputStream is = openFirmwareStream(filename);
        if (is == null) {
            throw new java.io.FileNotFoundException("Could not find HEX file in classpath: " + filename);
        }
        
        // 2. Wrap it in a BufferedReader
        try (java.io.BufferedReader br = new java.io.BufferedReader(new java.io.InputStreamReader(is))) {
            String line;
            while ((line = br.readLine()) != null) {
                // ... (Keep all your existing HEX parsing logic here exactly as it is) ...
                if (line.isEmpty() || !line.startsWith(":")) {
                    continue;
                }
                // Extract the byte count, address, and record type
                int byteCount = Integer.parseInt(line.substring(1, 3), 16);
                int address = Integer.parseInt(line.substring(3, 7), 16);
                int recordType = Integer.parseInt(line.substring(7, 9), 16);

                if (recordType == 0x00) {
                    // Data Record: slice out the data bytes and write to memory
                    for (int i = 0; i < byteCount; i++) {
                        int startIndex = 9 + (i * 2);
                        int dataByte = Integer.parseInt(line.substring(startIndex, startIndex + 2), 16);
                        memory[address + i] = dataByte;
                    }
                } else if (recordType == 0x01) {
                    // End of File Record
                    break;
                }
            }
        }
    }

    /**
     * Opens a firmware resource from the classpath, falling back across common
     * filename case variants so case-sensitive filesystems handle mixed casing.
     */
    private static java.io.InputStream openFirmwareStream(String filename) {
        if (filename == null || filename.isBlank()) {
            return null;
        }

        for (String candidate : buildCaseCandidates(filename.trim())) {
            java.io.InputStream is = IntelHexLoader.class.getResourceAsStream("firmware/" + candidate);
            if (is != null) {
                return is;
            }
        }
        return null;
    }

    private static String[] buildCaseCandidates(String filename) {
        java.util.LinkedHashSet<String> candidates = new java.util.LinkedHashSet<>();
        candidates.add(filename);
        candidates.add(filename.toUpperCase(java.util.Locale.ROOT));
        candidates.add(filename.toLowerCase(java.util.Locale.ROOT));

        int dotIndex = filename.lastIndexOf('.');
        if (dotIndex > 0) {
            String stem = filename.substring(0, dotIndex);
            String ext = filename.substring(dotIndex);
            candidates.add(stem.toUpperCase(java.util.Locale.ROOT) + ext.toLowerCase(java.util.Locale.ROOT));
            candidates.add(stem.toLowerCase(java.util.Locale.ROOT) + ext.toUpperCase(java.util.Locale.ROOT));
        }
        return candidates.toArray(new String[0]);
    }
}
