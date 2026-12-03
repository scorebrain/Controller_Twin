/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.emech.mp1802emulator;

import java.util.ArrayList;
import java.util.List;

public class EmulatorProfile {
    public String sectionId;
    public String name;
    public String hardwarePlatform;
    public String hexFile;
    public String releaseDate;
    public String retireDate;
    public String sportType;
    public int optionJumpers;
    public String keypadLayout;
    public String handheldMainTimer;
    public String handheldAux;
    public String protocolProfile;
    public List<String> scoreboardModels = new ArrayList<>();
    public int selectSwitchJ6Pins = 0;
    public boolean selectSwitchClosed = false; // true = UP/ON, false = DOWN/OFF
    public String[] jumperText = new String[8];
    public String customDisplayName = null;

    @Override
    public String toString() {
        if (customDisplayName != null) {
            return customDisplayName;
        }
        return name + " [" + hexFile + "]";
    }
}
