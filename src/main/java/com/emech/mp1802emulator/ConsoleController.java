/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.emech.mp1802emulator;

/**
 *
 * @author CMcMichael
 */

import java.util.HashMap;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;
import java.io.BufferedReader;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import com.fazecast.jSerialComm.SerialPort;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.input.MouseEvent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import javafx.scene.layout.VBox;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.geometry.Pos;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.shape.Circle;
import javafx.scene.paint.Color;
import javafx.scene.control.ListView;
import javafx.scene.control.ListCell;
import javafx.scene.control.CheckBox;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXMLLoader;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;

public class ConsoleController {
    
    // --- THREAD SYNCHRONIZATION ---
    private volatile boolean isCpuPaused = true;
    
    private volatile ScoreboardCpu cpu;
    private HashMap<String, String> gbwDictionary = new HashMap<>();
    private SerialPort comPort; // Add the hardware port variable
    private boolean enableHardwareCom = false; // Set to true when USB adapter is attached
    private DateTimeFormatter timeFmt = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");
    private StringBuilder logBuffer = new StringBuilder();
    
    // --- PROFILE & WINDOW MANAGEMENT ---
    private List<EmulatorProfile> availableProfiles = new ArrayList<>();
    private List<String> allKeypads = new ArrayList<>();
    private List<String> allMainTimers = new ArrayList<>();
    private List<String> allAuxTimers = new ArrayList<>();
    private EmulatorProfile activeProfile;
    
    private VBox masterLayout;
    private javafx.scene.layout.Pane keypadContainer;
    private javafx.scene.layout.Pane configDrawer; // Changed to Pane to hold your FXML
    private javafx.scene.control.CheckBox coldBootCheck;
    // private javafx.scene.control.CheckBox[] jumperChecks = new javafx.scene.control.CheckBox[8];
    
    private Stage gcStage;
    private Stage pcStage;
    private Stage logStage; // Promote to class variable so we can show/hide it
    
    // --- SERIAL LOGGER & FILTER TRACKING ---
    public boolean showChangesOnly = true; // Configurable default state
    
    // 32 addresses. Initialize to -1 so the first 0x00 payload always registers as a change.
    private int[] addressState = new int[32]; 
    private boolean[] bankActive = new boolean[8]; // Tracks the Word 4 'i' bit for each of the 8 possible banks
    
    // Custom object to hold the formatted string and its color state
    private class LogEntry {
        String text;
        boolean isBankActive;
        LogEntry(String text, boolean isBankActive) { this.text = text; this.isBankActive = isBankActive; }
    }
    
    private ListView<LogEntry> serialLog;
    private ObservableList<LogEntry> logLinesList = FXCollections.observableArrayList();
    
    private Button pauseBtn;
    private Button copyBtn;
    private CheckBox filterCheckBox;
    private boolean isLogPaused = false;
    // ---------------------------------------
    
    // Handheld LED References
    public Circle gameClockLed;
    public Circle shotClockLed;
    // --- HANDHELD & PANEL LED COLORS & STATE ---
    private String mainLedColor = "red";
    private String auxLedColor = "red";
    private String powerLedColor = "red";
    private String mainPanelLedColor = "red";
    private boolean isGameClockOn = false;
    private boolean isShotClockOn = false;

    // Handheld FXML Injections
    @FXML public Circle runningLight; // For both F16 and B23
    @FXML private Button btnRun;      // For 2000s Game Clock
    @FXML private Button btnStop;     // For 2000s Game Clock

    @FXML
    private Label line1LCD;

    @FXML
    private Label line2LCD;
    
    // --- KEYPAD FXML INJECTIONS ---
    @FXML private Label lblProfileName;
    @FXML private Button btnConfig;
    @FXML private Circle powerLight;
    @FXML private Circle mainTimerRunning;
    
    // --- CONFIG DRAWER FXML INJECTIONS ---
    @FXML private javafx.scene.control.CheckBox cbxColdReboot;
    @FXML private javafx.scene.control.ComboBox<EmulatorProfile> cboSoftwareProfile;
    @FXML private Button btnConfirmReboot;
    
    @FXML private javafx.scene.control.CheckBox cbxShowSerialData;
    @FXML private javafx.scene.control.ComboBox<String> cbxKeypad;
    @FXML private javafx.scene.control.ComboBox<String> cbxMainTimerHandheld;
    @FXML private javafx.scene.control.ComboBox<String> cbxAuxHandheld;
    @FXML private Button btnUpdateUI;
    
    @FXML private javafx.scene.control.ComboBox<String> cbxComSetting;
    @FXML private Button btnUpdatePorts;
    
    @FXML private javafx.scene.Group grpSwitchContainer; // Holds the entire switch assembly
    @FXML private javafx.scene.Group grpSwitchOn;
    @FXML private javafx.scene.Group grpSwitchOff;
    
    // The clickable areas (holds both the pins and the covers)
    @FXML private javafx.scene.Group jmpHitbox1, jmpHitbox2, jmpHitbox3, jmpHitbox4, jmpHitbox5, jmpHitbox6, jmpHitbox7, jmpHitbox8;
    // The togglable orange covers
    @FXML private javafx.scene.Group jmpCover1, jmpCover2, jmpCover3, jmpCover4, jmpCover5, jmpCover6, jmpCover7, jmpCover8;
    
    @FXML private Label lblDescriptionJ6_1, lblDescriptionJ6_2, lblDescriptionJ6_3, lblDescriptionJ6_4, lblDescriptionJ6_5, lblDescriptionJ6_6, lblDescriptionJ6_7, lblDescriptionJ6_8;
    
    // @FXML private javafx.scene.Group grpJumperJ6_1, grpJumperJ6_2, grpJumperJ6_3, grpJumperJ6_4, grpJumperJ6_5, grpJumperJ6_6, grpJumperJ6_7, grpJumperJ6_8;
    // @FXML private Label lblDescriptionJ6_1, lblDescriptionJ6_2, lblDescriptionJ6_3, lblDescriptionJ6_4, lblDescriptionJ6_5, lblDescriptionJ6_6, lblDescriptionJ6_7, lblDescriptionJ6_8;
    
    private boolean[] currentJumperStates = new boolean[8];
    private boolean currentSwitchState = false;
    private int stagedSwitchJ6Pin = 0;
    
    private javafx.scene.Group[] jumperHitboxes;
    private javafx.scene.Group[] jumperCovers;
    private Label[] jumperLabels;
    
    private void loadBundledFonts() {
        String[] fontFiles = {
            "Barlow-Regular.ttf",
            "Barlow-Bold.ttf",
            "BarlowCondensed-Bold.ttf",
            "LibreFranklin-Regular.ttf",
            "LibreFranklin-Bold.ttf",
            "LibreFranklin-Black.ttf",
            "LibreFranklin-BlackItalic.ttf",
            "BitcountSingle-Medium.ttf",
            "ShareTechMono-Regular.ttf"
        };

        for (String file : fontFiles) {
            try (java.io.InputStream is = getClass().getResourceAsStream("fonts/" + file)) {
                if (is == null) {
                    System.err.println("FONT WARNING: Missing bundled font resource: fonts/" + file);
                    continue;
                }
                javafx.scene.text.Font loaded = javafx.scene.text.Font.loadFont(is, 12);
                if (loaded != null) {
                    System.out.println("Loaded font: " + loaded.getName() + " (Family: '" + loaded.getFamily() + "')");
                }
            } catch (Exception e) {
                System.err.println("FONT ERROR: Failed to load fonts/" + file + " -> " + e.getMessage());
            }
        }
    }
    
    public javafx.scene.layout.Pane buildMasterShell() {
        loadBundledFonts(); // Register custom fonts before any FXML/CSS loads
        
        cpu = new Cosmac1802();
        cpu.setController(this);
        cpu.reset();
        
        // --- INITIALIZE PHYSICAL RS-232 HARDWARE ---
        if (enableHardwareCom) {
            comPort = SerialPort.getCommPort("COM3");
            // MP/Freymuth Spec: 2400 baud, 8 data bits, 1 stop bit, no parity
            comPort.setComPortParameters(2400, 8, SerialPort.ONE_STOP_BIT, SerialPort.NO_PARITY);
            
            if (comPort.openPort()) {
                System.out.println("PHYSICAL HARDWARE: Successfully locked onto COM3.");
            } else {
                System.err.println("PHYSICAL HARDWARE: Failed to open COM3. Ensure no other apps are using it.");
            }
        } else {
            System.out.println("PHYSICAL HARDWARE: RS-232 output is disabled.");
        }

        // Always preserve NVRAM (and release any open COM port) on JVM shutdown
        Runtime.getRuntime().addShutdownHook(new Thread(this::shutdown));
        // -------------------------------------------
        
        Arrays.fill(addressState, -1);
        
        // --- SPAWN INDEPENDENT SERIAL LOGGER WINDOW ---
        Label logHeader = new Label(" Time        | Raw   | Adr | Payload    | Context\n Stamp       | Bytes | GBW | i | h ... a  | Description");
        logHeader.getStyleClass().add("serial-log-header");
        logHeader.setMaxWidth(Double.MAX_VALUE);

        serialLog = new ListView<>(logLinesList);
        serialLog.getStyleClass().add("serial-log-view");
        serialLog.setCellFactory(lv -> new ListCell<LogEntry>() {
            @Override
            protected void updateItem(LogEntry item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    setText(item.text);
                    setTextFill(item.isBankActive ? Color.LIMEGREEN : Color.GRAY);
                }
            }
        });
        
        filterCheckBox = new CheckBox("Changes Only");
        filterCheckBox.setSelected(showChangesOnly);
        filterCheckBox.setOnAction(e -> showChangesOnly = filterCheckBox.isSelected());
        
        pauseBtn = new Button("Pause Log");
        copyBtn = new Button("Copy Log");
        
        pauseBtn.setOnAction(e -> {
            isLogPaused = !isLogPaused;
            pauseBtn.setText(isLogPaused ? "Resume Log" : "Pause Log");
        });
        
        copyBtn.setOnAction(e -> {
            javafx.scene.input.Clipboard clipboard = javafx.scene.input.Clipboard.getSystemClipboard();
            javafx.scene.input.ClipboardContent content = new javafx.scene.input.ClipboardContent();
            StringBuilder sb = new StringBuilder();
            sb.append(logHeader.getText()).append("\n");
            for (LogEntry entry : logLinesList) sb.append(entry.text).append("\n");
            content.putString(sb.toString());
            clipboard.setContent(content);
        });

        HBox buttonBar = new HBox(15, filterCheckBox, pauseBtn, copyBtn);
        buttonBar.setAlignment(Pos.CENTER_RIGHT);
        buttonBar.setPadding(new Insets(5));
        buttonBar.setStyle("-fx-background-color: #d9d9d9;");

        VBox logRoot = new VBox(logHeader, serialLog, buttonBar);
        VBox.setVgrow(serialLog, Priority.ALWAYS);

        Scene logScene = new Scene(logRoot, 650, 300);
        logScene.getStylesheets().add(getClass().getResource("styles/Base.css").toExternalForm());
        logStage = new Stage();
        logStage.setTitle("Controller Output Serial Data Trace");
        logStage.setScene(logScene);
        logStage.setX(100); 
        logStage.setY(100);
        // DO NOT call logStage.show() here anymore.
        // ----------------------------------------------
        // spawnHandheldWindows();
        
        loadManifest("config/Manifest.ini");
        buildConfigDrawer();

        keypadContainer = new javafx.scene.layout.Pane();
        javafx.scene.shape.Rectangle clip = new javafx.scene.shape.Rectangle();
        clip.widthProperty().bind(keypadContainer.widthProperty());
        clip.heightProperty().bind(keypadContainer.heightProperty());
        keypadContainer.setClip(clip);

        masterLayout = new VBox();
        masterLayout.setStyle("-fx-background-color: #2b2b2b;");
        masterLayout.getChildren().add(keypadContainer); // Index 0 is now our clipped container

        // Boot the first profile found in the manifest
        if (!availableProfiles.isEmpty()) {
            // Grab the pristine template, but DO NOT assign it to activeProfile directly!
            EmulatorProfile firstTemplate = availableProfiles.get(0);
            
            if (cboSoftwareProfile != null) {
                cboSoftwareProfile.getSelectionModel().select(firstTemplate);
            }
            
            // Stage the graphics to match the Manifest
            loadProfileVisualsToDrawer(firstTemplate);
            
            // Let applyProfile handle the cloning process so the template remains untouched
            applyProfile(firstTemplate);
        }

        // Start the CPU in a background daemon thread
        Thread cpuThread = new Thread(() -> {
            long startTime = System.nanoTime();
            ScoreboardCpu activeCpu = cpu;
            long startCycle = (activeCpu != null) ? activeCpu.getTotalCycles() : 0;
            long lastThrottleCheck = startCycle;
            
            try {
                while (true) {
                    ScoreboardCpu currentCpu = cpu;
                    if (isCpuPaused || currentCpu == null) {
                        Thread.sleep(10); // Hold CPU in RESET state
                        // Reset the throttle clock so we don't hyper-speed when unpaused
                        activeCpu = cpu;
                        startTime = System.nanoTime();
                        startCycle = (activeCpu != null) ? activeCpu.getTotalCycles() : 0;
                        lastThrottleCheck = startCycle;
                        continue;
                    }

                    if (currentCpu != activeCpu) {
                        activeCpu = currentCpu;
                        startTime = System.nanoTime();
                        startCycle = activeCpu.getTotalCycles();
                        lastThrottleCheck = startCycle;
                    }
                    
                    currentCpu.step();
                    
                    // Self-correcting real-time throttle using the active CPU's clock rate
                    long currentCycles = currentCpu.getTotalCycles();
                    if (currentCycles - lastThrottleCheck >= currentCpu.getThrottleIntervalCycles()) {
                        lastThrottleCheck = currentCycles;
                        long expectedElapsedNs = (long) ((currentCycles - startCycle) * currentCpu.getNanosPerCycle());
                        long actualElapsedNs = System.nanoTime() - startTime;
                        long differenceNs = expectedElapsedNs - actualElapsedNs;
                        
                        if (differenceNs > 2000000) {
                            Thread.sleep(differenceNs / 1000000);
                        }
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
        cpuThread.setDaemon(true); 
        cpuThread.start();
        
        return masterLayout;
    }
    
    // --- MANIFEST PARSER ---
    private void loadManifest(String resourcePath) {
        availableProfiles.clear();
        EmulatorProfile currentProfile = null;

        java.io.InputStream is = getClass().getResourceAsStream(resourcePath);
        if (is == null) {
            System.err.println("Failed to find Manifest resource on classpath: " + resourcePath);
            return;
        }

        try (BufferedReader br = new BufferedReader(new java.io.InputStreamReader(is, java.nio.charset.StandardCharsets.UTF_8))) {
            String line;
            boolean isUiAssets = false; // Tracks if we are in the [UI_ASSETS] block
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;

                // New Section Header
                if (line.startsWith("[") && line.endsWith("]")) {
                    String section = line.substring(1, line.length() - 1);
                    
                    // Save previous profile if we were building one
                    if (currentProfile != null) availableProfiles.add(currentProfile);
                    currentProfile = null;
                    
                    if (section.equals("UI_ASSETS")) {
                        isUiAssets = true;
                    } else {
                        isUiAssets = false;
                        currentProfile = new EmulatorProfile();
                        currentProfile.sectionId = section;
                    }
                    continue;
                }
                
                // Parse Global UI Assets
                if (isUiAssets && line.contains("=")) {
                    String[] parts = line.split("=", 2);
                    String key = parts[0].trim();
                    String val = parts[1].trim().replace("[", "").replace("]", "");
                    
                    String[] assets = val.split(",");
                    for (String a : assets) {
                        String cleanAsset = a.trim().replace("\"", "");
                        if (key.equals("Keypads")) allKeypads.add(cleanAsset);
                        else if (key.equals("MainTimers")) allMainTimers.add(cleanAsset);
                        else if (key.equals("AuxTimers")) allAuxTimers.add(cleanAsset);
                    }
                    continue;
                }

                // Key=Value parsing for standard profiles
                if (currentProfile != null && line.contains("=")) {
                    String[] parts = line.split("=", 2);
                    String key = parts[0].trim();
                    String val = parts[1].trim();

                    // Strip leading and trailing quotes if present
                    if (val.startsWith("\"") && val.endsWith("\"")) {
                        val = val.substring(1, val.length() - 1);
                    }

                    switch (key) {
                        case "Name": currentProfile.name = val; break;
                        case "HardwarePlatform": currentProfile.hardwarePlatform = val; break;
                        case "HexFile": currentProfile.hexFile = val; break;
                        case "ReleaseDate": currentProfile.releaseDate = val; break;
                        case "RetireDate":
                        case "RetireData": currentProfile.retireDate = val; break;
                        case "SportType": currentProfile.sportType = val; break;
                        case "KeypadLayout": currentProfile.keypadLayout = val; break;
                        case "HandheldMainTimer": currentProfile.handheldMainTimer = val; break;
                        case "HandheldAux": currentProfile.handheldAux = val; break;
                        case "ProtocolProfile": currentProfile.protocolProfile = val; break;
                        case "SelectSwitchJ6Pins": currentProfile.selectSwitchJ6Pins = Integer.parseInt(val); break;
                        case "SelectSwitchClosed": currentProfile.selectSwitchClosed = Boolean.parseBoolean(val); break;
                        case "OptionJumpers":
                            if (val.startsWith("0b")) {
                                currentProfile.optionJumpers = Integer.parseInt(val.substring(2), 2);
                            } else {
                                currentProfile.optionJumpers = Integer.decode(val);
                            }
                            break;
                        case "ScoreboardModels":
                            // Parse arrays like ["MP-259", "MP-269"]
                            val = val.replace("[", "").replace("]", "");
                            String[] models = val.split(",");
                            for (String m : models) {
                                currentProfile.scoreboardModels.add(m.trim().replace("\"", ""));
                            }
                            break;
                        default:
                            // Dynamically catch JumperJ6_1_Text through JumperJ6_8_Text
                            if (key.startsWith("JumperJ6_") && key.endsWith("_Text")) {
                                int pinIndex = Integer.parseInt(key.substring(9, 10)) - 1;
                                currentProfile.jumperText[pinIndex] = val;
                            }
                            break;
                    }
                }
            }
            // Add the final profile after the loop finishes
            if (currentProfile != null) availableProfiles.add(currentProfile);
            
            System.out.println("Manifest Loaded: Found " + availableProfiles.size() + " profiles.");
            for (EmulatorProfile p : availableProfiles) {
                System.out.println(" - " + p.sectionId + ": " + p.name + " (Jumpers: " + p.optionJumpers + ")");
            }

        } catch (Exception e) {
            System.err.println("Failed to load Manifest.ini: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    private EmulatorProfile cloneProfile(EmulatorProfile p) {
        if (p == null) return null;
        EmulatorProfile copy = new EmulatorProfile();
        copy.sectionId = p.sectionId;
        copy.name = p.name;
        copy.hardwarePlatform = p.hardwarePlatform;
        copy.hexFile = p.hexFile;
        copy.releaseDate = p.releaseDate;
        copy.retireDate = p.retireDate;
        copy.sportType = p.sportType;
        copy.keypadLayout = p.keypadLayout;
        copy.handheldMainTimer = p.handheldMainTimer;
        copy.handheldAux = p.handheldAux;
        copy.protocolProfile = p.protocolProfile;
        copy.selectSwitchJ6Pins = p.selectSwitchJ6Pins;
        copy.selectSwitchClosed = p.selectSwitchClosed;
        copy.optionJumpers = p.optionJumpers;
        copy.scoreboardModels = new ArrayList<>(p.scoreboardModels);
        System.arraycopy(p.jumperText, 0, copy.jumperText, 0, 8);
        return copy;
    }
    
    private void buildConfigDrawer() {
        try {
            javafx.fxml.FXMLLoader loader = new javafx.fxml.FXMLLoader(getClass().getResource("ui/components/MM_Emulator_Config.fxml"));
            loader.setController(this);
            configDrawer = loader.load();
            
            // Populate the Dropdowns
            if (cboSoftwareProfile != null) {
                cboSoftwareProfile.getItems().clear();
                cboSoftwareProfile.getItems().addAll(availableProfiles);
            }
            populateUIDropdowns();
            
            // Stage the Combobox selections to match the active profile when the drawer opens
            if (cboSoftwareProfile != null) {
                cboSoftwareProfile.setOnAction(e -> {
                    EmulatorProfile p = cboSoftwareProfile.getValue();
                    if (p != null) {
                        loadProfileVisualsToDrawer(p);
                        if (cbxKeypad != null) cbxKeypad.getSelectionModel().select(p.keypadLayout);
                        if (cbxMainTimerHandheld != null) cbxMainTimerHandheld.getSelectionModel().select(p.handheldMainTimer);
                        if (cbxAuxHandheld != null) cbxAuxHandheld.getSelectionModel().select(p.handheldAux);
                    }
                });
            }
            
            // Wire the Update UI Button
            if (btnUpdateUI != null) {
                btnUpdateUI.setOnAction(e -> {
                    if (masterLayout.getChildren().contains(configDrawer)) {
                        toggleDrawer(); // Close the drawer first
                    }
                    applyLiveUIDesign();
                });
            }
            
            // Map the injected FXML elements into arrays for easy looping
            jumperHitboxes = new javafx.scene.Group[]{jmpHitbox1, jmpHitbox2, jmpHitbox3, jmpHitbox4, jmpHitbox5, jmpHitbox6, jmpHitbox7, jmpHitbox8};
            jumperCovers = new javafx.scene.Group[]{jmpCover1, jmpCover2, jmpCover3, jmpCover4, jmpCover5, jmpCover6, jmpCover7, jmpCover8};
            jumperLabels = new Label[]{lblDescriptionJ6_1, lblDescriptionJ6_2, lblDescriptionJ6_3, lblDescriptionJ6_4, lblDescriptionJ6_5, lblDescriptionJ6_6, lblDescriptionJ6_7, lblDescriptionJ6_8};

            // --- FIX: LET CLICKS PASS THROUGH THE COVERS TO THE HITBOXES BELOW ---
            for (int i = 0; i < 8; i++) {
                if (jumperCovers[i] != null) jumperCovers[i].setMouseTransparent(true);
            }
            if (grpSwitchOn != null) grpSwitchOn.setMouseTransparent(true);
            if (grpSwitchOff != null) grpSwitchOff.setMouseTransparent(true);
            // ---------------------------------------------------------------------
            
            // Bind click events to the Hitboxes
            for (int i = 0; i < 8; i++) {
                final int pin = i;
                if (jumperHitboxes[pin] != null) {
                    jumperHitboxes[pin].setOnMouseClicked(e -> {
                        boolean newState = !currentJumperStates[pin];
                        setStagedJumperState(pin, newState);
                        if (stagedSwitchJ6Pin == pin + 1) {
                            setStagedSwitchState(newState);
                        }
                    });
                    jumperHitboxes[pin].setCursor(javafx.scene.Cursor.HAND);
                }
            }

            // Bind click events for the MM-136 toggle switch
            if (grpSwitchContainer != null) {
                grpSwitchContainer.setOnMouseClicked(e -> {
                    boolean newState = !currentSwitchState;
                    setStagedSwitchState(newState);
                    if (stagedSwitchJ6Pin >= 1 && stagedSwitchJ6Pin <= 8) {
                        setStagedJumperState(stagedSwitchJ6Pin - 1, newState);
                    }
                });
                grpSwitchContainer.setCursor(javafx.scene.Cursor.HAND);
            }

            // Staging: Update graphics when dropdown changes, but DO NOT reboot
            if (cboSoftwareProfile != null) {
                cboSoftwareProfile.setOnAction(e -> loadProfileVisualsToDrawer(cboSoftwareProfile.getValue()));
            }
            
            // Committing: The Button reads the staged graphics and Reboots
            if (btnConfirmReboot != null) {
                btnConfirmReboot.setOnAction(e -> {
                    if (masterLayout.getChildren().contains(configDrawer)) {
                        toggleDrawer(); // Close the drawer first
                    }
                    applyProfile(cboSoftwareProfile.getValue());
                });
            }
            
            // --- NEW CONTROLS HOOKUP ---
            if (btnUpdatePorts != null) {
                btnUpdatePorts.setOnAction(e -> scanComPorts());
            }
            scanComPorts(); // Run initial scan
            
            if (cbxComSetting != null) {
                cbxComSetting.setOnAction(e -> applyComPort());
            }
            
            if (cbxShowSerialData != null) {
                cbxShowSerialData.setSelected(false);
                cbxShowSerialData.setOnAction(e -> {
                    if (logStage != null) {
                        if (cbxShowSerialData.isSelected()) logStage.show();
                        else logStage.hide();
                    }
                });
            }
            // ---------------------------
            
        } catch (Exception e) {
            System.err.println("Failed to load MM_Emulator_Config.fxml: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    private void setStagedJumperState(int pin, boolean closed) {
        currentJumperStates[pin] = closed;
        if (jumperCovers[pin] != null) {
            jumperCovers[pin].setVisible(closed);
        }
    }

    private void setStagedSwitchState(boolean closed) {
        currentSwitchState = closed;
        if (grpSwitchOn != null) grpSwitchOn.setVisible(closed);
        if (grpSwitchOff != null) grpSwitchOff.setVisible(!closed);
    }

    private void toggleSwitchGraphic() {
        setStagedSwitchState(!currentSwitchState);
    }

    private void loadProfileVisualsToDrawer(EmulatorProfile p) {
        if (p == null) return;
        
        // 1. Stage the Jumpers
        for (int i = 0; i < 8; i++) {
            int bitPosition = 7 - i; // Inverts so J6-1 is Bit 7, J6-8 is Bit 0
            setStagedJumperState(i, (p.optionJumpers & (1 << bitPosition)) != 0);
            if (jumperLabels[i] != null) {
                jumperLabels[i].setText(p.jumperText[i] != null ? p.jumperText[i] : "J6-" + (i+1) + " Unused");
            }
        }
        
        // 2. Stage the Switch
        stagedSwitchJ6Pin = p.selectSwitchJ6Pins;
        boolean hasSwitch = (p.selectSwitchJ6Pins > 0);
        
        if (grpSwitchContainer != null) grpSwitchContainer.setVisible(hasSwitch);
        if (hasSwitch) {
            setStagedSwitchState(p.selectSwitchClosed);
        } else {
            currentSwitchState = p.selectSwitchClosed;
        }
    }
    
    private void applyProfile(EmulatorProfile p) {
        if (p == null) return;

        // 1. Halt the CPU thread immediately
        isCpuPaused = true; 

        // 2. Save NVRAM of the outgoing profile
        saveActiveNvram();
        //activeProfile = p;
        
        // 3. Template vs. Instance Routing
        if (activeProfile == null || !activeProfile.sectionId.equals(p.sectionId)) {
            // Switching to a NEW OS: Clone from template to get fresh Manifest defaults
            activeProfile = cloneProfile(p);
        }
        // Else: Rebooting the SAME OS. We skip the clone so activeProfile retains any hot-swapped Keypads/Handhelds.

        

        // 3. Parse manual jumper overrides
        // --- CHUNK 2: INJECT CUSTOM JUMPERS AND SWITCH TO CPU ---
        int customJumpers = 0;
        for (int i = 0; i < 8; i++) {
            int bitPosition = 7 - i; 
            if (currentJumperStates[i]) customJumpers |= (1 << bitPosition);
        }
        
        // If this profile has the MM-136 toggle switch, let it override the jumper bit
        if (activeProfile.selectSwitchJ6Pins > 0) {
            int switchBitIdx = 7 - (activeProfile.selectSwitchJ6Pins - 1); 
            activeProfile.selectSwitchClosed = currentSwitchState; // Save to clone
            if (currentSwitchState) customJumpers |= (1 << switchBitIdx);
            else customJumpers &= ~(1 << switchBitIdx);
        }
        
        activeProfile.optionJumpers = customJumpers; // Save to clone

        // Select the appropriate CPU emulator for this profile's HardwarePlatform
        ScoreboardCpu targetCpu = createCpuForPlatform(activeProfile.hardwarePlatform);
        targetCpu.setController(this);
        targetCpu.reset();
        targetCpu.clearMemory();
        targetCpu.setOptionJumpers(customJumpers);

        // Reset serial trace filter cache and panel/handheld LED state for the fresh boot
        Arrays.fill(addressState, -1);
        Arrays.fill(bankActive, false);
        isGameClockOn = false;
        isShotClockOn = false;

        loadKeypadFxml(activeProfile.keypadLayout);

        loadProtocolDictionary("config/Protocol.ini", activeProfile.protocolProfile);

        // Check if the user requested a destructive cold boot
        if (cbxColdReboot != null && cbxColdReboot.isSelected()) {
            System.out.println("Forcing Cold Boot (Bypassing NVRAM).");
            cbxColdReboot.setSelected(false);
        } else {
            targetCpu.loadNVRAM("nvram/" + activeProfile.protocolProfile + ".nvram");
        }

        try {
            targetCpu.loadFirmware(activeProfile.hexFile);
        } catch (Exception e) {
            e.printStackTrace();
        }

        this.cpu = targetCpu;

        spawnHandheldWindows();
        
        // --- FIX: Sync the Keypad / Handheld UI dropdowns to match the newly booted layout ---
        if (cbxKeypad != null) {
            cbxKeypad.getSelectionModel().select(activeProfile.keypadLayout);
        }
        if (cbxMainTimerHandheld != null) {
            cbxMainTimerHandheld.getSelectionModel().select(activeProfile.handheldMainTimer);
        }
        if (cbxAuxHandheld != null) {
            cbxAuxHandheld.getSelectionModel().select(activeProfile.handheldAux);
        }
        // -------------------------------------------------------------------------------------
        
        // 4. Release the RESET line and let the OS boot!
        isCpuPaused = false;
    }
    
    private void populateUIDropdowns() {
        if (cbxKeypad != null) {
            cbxKeypad.getItems().clear();
            cbxKeypad.getItems().addAll(allKeypads);
        }
        
        if (cbxMainTimerHandheld != null) {
            cbxMainTimerHandheld.getItems().clear();
            cbxMainTimerHandheld.getItems().addAll(allMainTimers);
            // Ensure "None" is an option
            if (!cbxMainTimerHandheld.getItems().contains("None")) {
                cbxMainTimerHandheld.getItems().add(0, "None");
            }
        }
        
        if (cbxAuxHandheld != null) {
            cbxAuxHandheld.getItems().clear();
            cbxAuxHandheld.getItems().addAll(allAuxTimers);
            if (!cbxAuxHandheld.getItems().contains("None")) {
                cbxAuxHandheld.getItems().add(0, "None");
            }
        }
    }
    
    private void applyLiveUIDesign() {
        if (activeProfile == null) return;
        
        // Safely extract dropdown values, falling back to safe defaults if null
        String selectedKeypad = cbxKeypad != null && cbxKeypad.getValue() != null ? cbxKeypad.getValue() : "";
        String selectedMain = cbxMainTimerHandheld != null && cbxMainTimerHandheld.getValue() != null ? cbxMainTimerHandheld.getValue() : "None";
        String selectedAux = cbxAuxHandheld != null && cbxAuxHandheld.getValue() != null ? cbxAuxHandheld.getValue() : "None";
        
        // 1. Hot-Swap the Main Keypad FXML
        if (selectedKeypad != null && !selectedKeypad.isEmpty()) {
            activeProfile.keypadLayout = selectedKeypad; // FIX: Save keypad choice back to profile!
            loadKeypadFxml(selectedKeypad);
        }
        
        // 2. Override the active profile's paths and respawn windows
        activeProfile.handheldMainTimer = selectedMain;
        activeProfile.handheldAux = selectedAux;
        spawnHandheldWindows();
        
        if (masterLayout.getScene() != null) {
            masterLayout.getScene().getWindow().sizeToScene();
        }
    }
    
    private void toggleDrawer() {
        if (configDrawer == null || keypadContainer.getChildren().isEmpty()) return;
        
        javafx.scene.layout.Pane keypad = (javafx.scene.layout.Pane) keypadContainer.getChildren().get(0);
        double kHeight = keypad.getPrefHeight();
        
        if (masterLayout.getChildren().contains(configDrawer)) {
            // Close Drawer: Remove drawer, restore keypad height, push keypad back down
            masterLayout.getChildren().remove(configDrawer);
            keypadContainer.setPrefHeight(kHeight);
            keypad.setTranslateY(0);
        } else {
            // Open Drawer: Force drawer visuals to match the COMMITTED OS state
            if (activeProfile != null) {
                if (cboSoftwareProfile != null) {
                    cboSoftwareProfile.getItems().setAll(availableProfiles);
                    if (isProfileModified(activeProfile)) {
                        EmulatorProfile customEntry = cloneProfile(activeProfile);
                        customEntry.customDisplayName = formatModifiedFirmwareLabel(activeProfile.hexFile);
                        cboSoftwareProfile.getItems().add(0, customEntry);
                        cboSoftwareProfile.getSelectionModel().select(customEntry);
                    } else {
                        EmulatorProfile template = findTemplateBySectionId(activeProfile.sectionId);
                        if (template != null) {
                            cboSoftwareProfile.getSelectionModel().select(template);
                        }
                    }
                }

                // Stage the graphics to match the ACTIVE (mutated) state, NOT the template!
                loadProfileVisualsToDrawer(activeProfile);
                
                // Reset Keypad / Handheld dropdowns to match what is actually running
                if (cbxKeypad != null) cbxKeypad.getSelectionModel().select(activeProfile.keypadLayout);
                if (cbxMainTimerHandheld != null) cbxMainTimerHandheld.getSelectionModel().select(activeProfile.handheldMainTimer);
                if (cbxAuxHandheld != null) cbxAuxHandheld.getSelectionModel().select(activeProfile.handheldAux);
            }
            
            // Add drawer, crush container to 25%, and push keypad up by 75%
            masterLayout.getChildren().add(configDrawer);
            keypadContainer.setPrefHeight(kHeight * 0.25);
            keypad.setTranslateY(-(kHeight * 0.75));
        }
        
        if (masterLayout.getScene() != null) {
            masterLayout.getScene().getWindow().sizeToScene();
        }
    }
 
    private EmulatorProfile findTemplateBySectionId(String sectionId) {
        if (sectionId == null) return null;
        for (EmulatorProfile prof : availableProfiles) {
            if (sectionId.equals(prof.sectionId)) {
                return prof;
            }
        }
        return null;
    }

    private boolean isProfileModified(EmulatorProfile profile) {
        if (profile == null) return false;
        EmulatorProfile template = findTemplateBySectionId(profile.sectionId);
        if (template == null) return false;
        if (profile.optionJumpers != template.optionJumpers) return true;
        return profile.selectSwitchJ6Pins > 0 && profile.selectSwitchClosed != template.selectSwitchClosed;
    }

    static ScoreboardCpu createCpuForPlatform(String hardwarePlatform) {
        if (hardwarePlatform != null
                && hardwarePlatform.toUpperCase().contains("PIC16C622A")) {
            return new Pic16C622A();
        }
        return new Cosmac1802();
    }

    private static String formatModifiedFirmwareLabel(String hexFile) {
        String fileName = (hexFile != null && !hexFile.isBlank()) ? hexFile : "Unknown";
        int lastSlash = Math.max(fileName.lastIndexOf('/'), fileName.lastIndexOf('\\'));
        if (lastSlash >= 0 && lastSlash < fileName.length() - 1) {
            fileName = fileName.substring(lastSlash + 1);
        }
        String baseName = fileName.replaceFirst("(?i)\\.hex$", "");
        return "** Firmware: [" + baseName + "] **";
    }

    private String getActiveProfileDisplayLabel() {
        if (activeProfile == null) return "";
        return isProfileModified(activeProfile)
                ? formatModifiedFirmwareLabel(activeProfile.hexFile)
                : activeProfile.name;
    }

    // --- PROTOCOL DICTIONARY LOADER ---
    private void loadProtocolDictionary(String resourcePath, String profile) {
        gbwDictionary.clear();
        boolean inProfile = false;

        java.io.InputStream is = getClass().getResourceAsStream(resourcePath);
        if (is == null) {
            System.err.println("Failed to find Protocol dictionary on classpath: " + resourcePath);
            return;
        }

        try (BufferedReader br = new BufferedReader(new java.io.InputStreamReader(is, java.nio.charset.StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith(";")) continue; // Skip blanks and comments
                
                if (line.startsWith("[")) {
                    inProfile = line.equalsIgnoreCase("[" + profile + "]");
                    continue;
                }
                
                if (inProfile && line.contains("=")) {
                    String[] parts = line.split("=", 2);
                    gbwDictionary.put(parts[0].trim(), parts[1].trim());
                }
            }
            System.out.println("Loaded " + gbwDictionary.size() + " GBW definitions for profile: " + profile);
        } catch (Exception e) {
            System.err.println("Failed to load Protocol.ini: " + e.getMessage());
        }
    }

    // Called by Cosmac1802.java to push text to the UI
    public void updateLCD(String line1, String line2) {
        Platform.runLater(() -> {
            if (line1LCD != null) line1LCD.setText(line1);
            if (line2LCD != null) line2LCD.setText(line2);
        });
    }
   
/*    @FXML
    public void handleJumperToggle(javafx.event.ActionEvent event) {
        if (cpu != null) {
            cpu.jumperState = jumperCheckBox.isSelected() ? 0x00 : 0xFF;
        }
    }  */

    // The Universal Button Press Handler
    // 8 columns (0 - 7) x 5 rows (0=Row B, 1=Row C, 2 = Row D, 3=Row E, 5=Row F)
    @FXML
    public void handleMatrixPress(MouseEvent event) {
        if (cpu != null) {
            javafx.scene.control.Button btn = (javafx.scene.control.Button) event.getSource();
            String data = (String) btn.getUserData();
            System.out.println(data);
            if (data != null && !data.equals("?,?")) {
                String[] coords = data.split(",");
                if (coords.length == 2) {
                    int col = Integer.parseInt(coords[0]);
                    int row = Integer.parseInt(coords[1]);
                    cpu.pressKey(col, row);
                    System.out.printf("UI Thread: Button [%s] Pressed. Col:%d Row:%d\n", 
                            btn.getText().replace("\n", " "), col, row);
                }
            } else {
                System.out.printf("UI Thread: Button [%s] Pressed, but coordinates are unmapped.\n", 
                        btn.getText().replace("\n", " "));
            }
        }
    }

    // The Universal Button Release Handler
    @FXML
    public void handleMatrixRelease(MouseEvent event) {
        if (cpu != null) {
            cpu.releaseKey();
        }
    }

    private void triggerMatrix(int colIndex, int rowIndex) {
        if (cpu != null) {
            cpu.pressKey(colIndex, rowIndex);
            // System.out.printf("UI Thread: Button Pressed. Col:%d Row:%d\n", colIndex, rowIndex);
        }
    }

    @FXML
    public void releaseBtn(MouseEvent event) {
        if (cpu != null) {
            cpu.releaseKey();
            // System.out.println("UI Thread: Button Released.");
        }
    }
    
    // --- SERIAL PROTOCOL DECODER ---
    public void receiveSerialFrame(int lowByte, int highByte) {
        
        // --- PHYSICAL HARDWARE INJECTION ---
        // Push the raw byte pair directly out the USB-to-RS232 converter
        if (comPort != null && comPort.isOpen()) {
            byte[] outBuffer = new byte[] { (byte) lowByte, (byte) highByte };
            comPort.writeBytes(outBuffer, 2);
        }
        // -----------------------------------
        
        // High Byte: 1 AAAAA i h[cite: 4, 11]
        // Low Byte:  0 g f e d c b a[cite: 4, 11]
        int address = (highByte >> 2) & 0x1F;
        int iBit = (highByte >> 1) & 0x01;
        int hBit = highByte & 0x01;
        int lower7 = lowByte & 0x7F;
        
        // Combine h (MSB) + lower 7 into the 8-bit Data Payload
        int data = (hBit << 7) | lower7;

        // --- LOGIC ANALYZER & FILTER ---
        int full9BitPayload = (iBit << 8) | data;
        int bankIdx = address / 4; // 0 to 7
        int wordIdx = address % 4; // 0 to 3 (Word 1 to 4)
        
        // Check for Bank Activation via Word 4's 'i' bit
        if (wordIdx == 3) {
            boolean isNowActive = (iBit == 1);
            // If the bank's active state changes (ON->OFF or OFF->ON), intentionally invalidate 
            // the cached states of Words 1, 2, and 3 so they trigger the filter on the next pass.
            if (isNowActive != bankActive[bankIdx]) {
                addressState[bankIdx * 4] = -1;     // Word 1
                addressState[bankIdx * 4 + 1] = -1; // Word 2
                addressState[bankIdx * 4 + 2] = -1; // Word 3
            }
            bankActive[bankIdx] = isNowActive;
        }
        
        boolean hasChanged = (addressState[address] != full9BitPayload);
        if (hasChanged) {
            addressState[address] = full9BitPayload;
        }
        
        // Drop the frame immediately if the filter is on and nothing changed
        if (showChangesOnly && !hasChanged) {
            return; 
        }
        
        boolean currentBankIsActive = bankActive[bankIdx];
        // -------------------------------

        // Decode Address to GBBWW (1-Indexed)
        int word = wordIdx + 1;
        int bank = (bankIdx % 4) + 1;
        int group = (address / 16) + 1;
        String gbbww = String.format("%d%d%d", group, bank, word);

        // Contextual Payload Formatting
        String payloadStr;
        if (word == 1 || word == 2) {
            payloadStr = String.format("%d %02X      ", iBit, data);
        } else {
            StringBuilder bits = new StringBuilder();
            for (int bit = 7; bit >= 0; bit--) {
                bits.append((data & (1 << bit)) != 0 ? (char)('a' + bit) : '.');
            }
            payloadStr = String.format("%d %s", iBit, bits.toString());
        }

        // Query the dictionary and construct the string
        String desc = gbwDictionary.getOrDefault(gbbww, "Unknown Address");
        String timestamp = LocalTime.now().format(timeFmt);
        String hexRaw = String.format("%02X %02X", lowByte, highByte);
        
        // Formatted line without the newline character (ListView handles vertical stacking)
        String line = String.format("%-12s | %-5s | %-3s | %-10s | %s", 
                timestamp, hexRaw, gbbww, payloadStr, desc);

        // Push to UI via JavaFX Thread (throttled to 100 lines)
        Platform.runLater(() -> {
            if (!isLogPaused) {
                logLinesList.add(new LogEntry(line, currentBankIsActive));
                if (logLinesList.size() > 100) {
                    logLinesList.remove(0);
                }
                serialLog.scrollTo(logLinesList.size() - 1); // Auto-scroll to bottom
            }
        });
    }
    
    // --- LED HARDWARE BINDINGS ---
    public void updateHandheldLEDs(boolean gcOn, boolean scOn) {
        // Cache the exact hardware state for future hot-swaps
        isGameClockOn = gcOn;
        isShotClockOn = scOn;
        
        Platform.runLater(() -> {
            
            // Handheld LEDs (Dynamic CSS Styles applied here!)
            if (gameClockLed != null) {
                gameClockLed.setId(gcOn ? mainLedColor + "-led-on" : mainLedColor + "-led-off");
            }
            if (shotClockLed != null) {
                shotClockLed.setId(scOn ? auxLedColor + "-led-on" : auxLedColor + "-led-off");
            }
            
            // Console Keypad LEDs (Color auto-detected from FXML id prefix, defaulting to red)
            if (powerLight != null) powerLight.setId(powerLedColor + "-led-on");
            if (mainTimerRunning != null) {
                mainTimerRunning.setId(gcOn ? mainPanelLedColor + "-led-on" : mainPanelLedColor + "-led-off");
            }
            
            if (btnRun != null) btnRun.setDisable(gcOn);
            if (btnStop != null) btnStop.setDisable(!gcOn);
        });
    }

    /**
     * Loads a keypad FXML into keypadContainer, clears detached controller hooks,
     * auto-wires matrix buttons by userData ("col,row"), and syncs panel LED colors.
     */
    private void loadKeypadFxml(String keypadFilename) {
        line1LCD = null;
        line2LCD = null;
        lblProfileName = null;
        btnConfig = null;
        powerLight = null;
        mainTimerRunning = null;
        gameClockLed = null;
        shotClockLed = null;

        try {
            java.net.URL keypadUrl = getClass().getResource("ui/keypads/" + keypadFilename);
            if (keypadUrl == null) {
                System.err.println("UI ERROR: Could not find keypad FXML at path: 'ui/keypads/" + keypadFilename + "'");
                return;
            }
            javafx.fxml.FXMLLoader loader = new javafx.fxml.FXMLLoader(keypadUrl);
            loader.setController(this);

            Pane newKeypad = loader.load();
            wireMatrixButtons(newKeypad);

            powerLedColor = extractLedColor(powerLight, "red");
            mainPanelLedColor = extractLedColor(mainTimerRunning, "red");

            keypadContainer.getChildren().clear();
            keypadContainer.getChildren().add(newKeypad);

            double kHeight = newKeypad.getPrefHeight();
            double kWidth = newKeypad.getPrefWidth();
            keypadContainer.setPrefSize(kWidth, kHeight);

            if (masterLayout.getChildren().contains(configDrawer)) {
                keypadContainer.setPrefHeight(kHeight * 0.25);
                newKeypad.setTranslateY(-(kHeight * 0.75));
            } else {
                newKeypad.setTranslateY(0);
            }

            if (lblProfileName != null && activeProfile != null) {
                lblProfileName.setText(getActiveProfileDisplayLabel());
            }
            if (btnConfig != null) {
                btnConfig.setOnAction(e -> toggleDrawer());
            }

            if (masterLayout.getScene() != null) {
                masterLayout.getScene().getWindow().sizeToScene();
            }
        } catch (Exception e) {
            System.err.println("Failed to load keypad layout: " + keypadFilename);
            e.printStackTrace();
        }
    }

    /**
     * Recursively attaches press/release handlers to any Button whose userData is "col,row".
     * Allows FXML layouts (and included sub-blocks) to omit repetitive onMousePressed/Released attributes.
     */
    private void wireMatrixButtons(javafx.scene.Parent root) {
        if (root == null) return;
        for (javafx.scene.Node node : root.getChildrenUnmodifiable()) {
            if (node instanceof Button btn) {
                Object data = btn.getUserData();
                if (data instanceof String coords && coords.matches("\\d+,\\d+")) {
                    if (btn.getOnMousePressed() == null) {
                        btn.setOnMousePressed(this::handleMatrixPress);
                    }
                    if (btn.getOnMouseReleased() == null) {
                        btn.setOnMouseReleased(this::handleMatrixRelease);
                    }
                }
            } else if (node instanceof javafx.scene.Parent childParent) {
                wireMatrixButtons(childParent);
            }
        }
    }

    private String extractLedColor(Circle led, String defaultColor) {
        if (led != null) {
            String cssId = led.getId();
            if (cssId != null && cssId.contains("-led-")) {
                return cssId.split("-led-")[0];
            }
        }
        return defaultColor;
    }
    
    private void spawnHandheldWindows() {
        try {
            // Close existing handhelds and clear stale handheld hooks
            if (gcStage != null && gcStage.isShowing()) gcStage.close();
            if (pcStage != null && pcStage.isShowing()) pcStage.close();
            btnRun = null;
            btnStop = null;
            runningLight = null;
            
            // --- MAIN TIMER (GAME CLOCK) HANDHELD ---
            if (activeProfile != null && !activeProfile.handheldMainTimer.equalsIgnoreCase("None")) {
                java.net.URL mainUrl = getClass().getResource("ui/handhelds/" + activeProfile.handheldMainTimer);
                if (mainUrl == null) {
                    System.err.println("UI ERROR: Could not find Main Timer FXML at path: '" + activeProfile.handheldMainTimer + "'");
                } else {
                    javafx.fxml.FXMLLoader gcLoader = new javafx.fxml.FXMLLoader(mainUrl);
                    gcLoader.setController(this); 
                    javafx.scene.layout.Pane gcRoot = gcLoader.load();
                    wireMatrixButtons(gcRoot);
                    
                    if (runningLight != null) {
                        mainLedColor = extractLedColor(runningLight, "red");
                        gameClockLed = runningLight; 
                        runningLight = null; 
                    }

                    gcStage = new Stage();
                    gcStage.setTitle("Main Timer Handheld");
                    gcStage.setScene(new Scene(gcRoot));
                    gcStage.setX(100); gcStage.setY(450);
                    gcStage.show();
                }
            }

            // --- SECONDARY (SHOT / PLAY CLOCK) HANDHELD ---
            if (activeProfile != null && !activeProfile.handheldAux.equalsIgnoreCase("None")) {
                java.net.URL auxUrl = getClass().getResource("ui/handhelds/" + activeProfile.handheldAux);
                if (auxUrl == null) {
                    System.err.println("UI ERROR: Could not find Aux Timer FXML at path: '" + activeProfile.handheldAux + "'");
                } else {
                    javafx.fxml.FXMLLoader pcLoader = new javafx.fxml.FXMLLoader(auxUrl);
                    pcLoader.setController(this);
                    javafx.scene.layout.Pane pcRoot = pcLoader.load();
                    wireMatrixButtons(pcRoot);
                    
                    if (runningLight != null) {
                        auxLedColor = extractLedColor(runningLight, "red");
                        shotClockLed = runningLight;
                        runningLight = null;
                    }

                    pcStage = new Stage();
                    pcStage.setTitle("Aux Handheld");
                    pcStage.setScene(new Scene(pcRoot));
                    pcStage.setX(320); pcStage.setY(450);
                    pcStage.show();
                }
            }

        } catch (Exception e) {
            System.err.println("Failed to spawn handhelds.");
            e.printStackTrace();
        }
        
        // --- FIX: Instantly sync the freshly loaded FXML to the current hardware state ---
        updateHandheldLEDs(isGameClockOn, isShotClockOn);
    }
    
    private boolean shutdownCompleted = false;

    public synchronized void shutdown() {
        if (shutdownCompleted) return;
        shutdownCompleted = true;
        isCpuPaused = true;
        if (comPort != null && comPort.isOpen()) {
            comPort.closePort();
            System.out.println("COM port released.");
        }
        if (saveActiveNvram()) {
            System.out.println("Hardware NVRAM state preserved.");
        }
    }

    private boolean saveActiveNvram() {
        if (cpu == null || activeProfile == null || activeProfile.protocolProfile == null) {
            return false;
        }
        ensureNvramDir();
        cpu.saveNVRAM("nvram/" + activeProfile.protocolProfile + ".nvram");
        return true;
    }

    private void ensureNvramDir() {
        java.io.File dir = new java.io.File("nvram");
        if (!dir.exists()) {
            dir.mkdir();
        }
    }
    
    private void scanComPorts() {
        if (cbxComSetting == null) return;
        cbxComSetting.getItems().clear();
        cbxComSetting.getItems().add("(None)");
        
        for (SerialPort port : SerialPort.getCommPorts()) {
            cbxComSetting.getItems().add(port.getSystemPortName());
        }
        cbxComSetting.getSelectionModel().select(0); // Default to (None)
    }
    
    private void applyComPort() {
        if (cbxComSetting == null) return;
        String selected = cbxComSetting.getValue();
        
        // Safely close the existing port if one is open
        if (comPort != null && comPort.isOpen()) {
            comPort.closePort();
        }
        
        if (selected == null || selected.equals("(None)")) {
            comPort = null;
            System.out.println("PHYSICAL HARDWARE: RS-232 Output Disabled.");
            return;
        }
        
        comPort = SerialPort.getCommPort(selected);
        comPort.setComPortParameters(2400, 8, SerialPort.ONE_STOP_BIT, SerialPort.NO_PARITY);
        if (comPort.openPort()) {
            System.out.println("PHYSICAL HARDWARE: Successfully locked onto " + selected);
        } else {
            System.err.println("PHYSICAL HARDWARE: Failed to open " + selected + ". Ensure no other apps are using it.");
            cbxComSetting.getSelectionModel().select(0); // Revert to None on failure
        }
    }
}