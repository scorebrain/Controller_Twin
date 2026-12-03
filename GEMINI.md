# GEMINI.md — MP1802Emulator Agent Context

## 1. Project Goal
Build a cycle-accurate, skeuomorphic JavaFX desktop emulator (`Controller_Twin` / `MP1802Emulator`) for historical 1990s ("Timemark") and 2000s ("CX4/CX5") Electro-Mech scoreboard control consoles powered by the Harris CDP1802ACE COSMAC microprocessor. The architecture is data-driven via `Manifest.ini` and `Protocol.ini` to scale cleanly across ~40 historical `.HEX` firmware packages without hardcoding sport-specific logic in Java.

## 2. Build & Runtime Environment
* **IDE & Build:** Apache NetBeans + Maven (`pom.xml`), `maven-compiler-plugin` 3.15.0, `maven-resources-plugin` 3.4.0, `javafx-maven-plugin` 0.0.8.
* **Target Runtime:** Java 26 / JavaFX 26.
* **Entry Point:** `com.emech.mp1802emulator.App`
* **Required JVM Args:** `--enable-native-access=javafx.graphics,ALL-UNNAMED`
* **Run Command:** `mvn javafx:run`

## 3. Package & Resource Layout
* **Java Sources (`src/main/java/com/emech/mp1802emulator/`):**
  * `App.java` — JavaFX `Application` bootstrap.
  * `ConsoleController.java` — Master UI shell, sliding Config Drawer, FXML hot-swapping, matrix/LED bindings, serial trace window, and RS-232 output.
  * `Cosmac1802.java` — 1802 CPU core, memory bus, `EF1`–`EF4` flags, `INP`/`OUT` ports, `Q`-pin 2400-baud bit-banger, and NVRAM persistence.
  * `EmulatorProfile.java` — Data model for a `Manifest.ini` profile section.
  * `IntelHexLoader.java` — Streams Intel `.HEX` ROMs into the 64KB memory array.
* **Classpath Resources (`src/main/resources/com/emech/mp1802emulator/`):**
  * `config/` — `Manifest.ini` (UI asset lists + software profile definitions) and `Protocol.ini` (Group/Bank/Word serial decode dictionaries).
  * `firmware/` — Historical `.HEX` ROM images.
  * `fonts/` — Bundled SIL OFL static `.ttf` font files registered at startup.
  * `styles/` — `Base.css` (shared LCD, LED gradients, drawer controls), imported via `@import "Base.css";` by `Nineties.css` and `TwoThousands.css`.
  * `ui/keypads/` — Console FXML layouts (`MP_*`, `MM_*`).
  * `ui/handhelds/` — Pop-out wired switch FXMLs (`Main_Timer_*`, `Shot_Clock_*`, `Play_Clock_*`).
  * `ui/components/` — `MM_Emulator_Config.fxml` (sliding config drawer), `Emech_Logo_2017.fxml`, `Poss_Arrow_Icons.fxml`.
* **Filesystem State (`nvram/` at project root):**
  * `nvram/<ProtocolProfile>.nvram` — 64KB binary RAM snapshots read/written via standard file I/O outside the classpath.

## 4. Architectural Invariants
1. **Centralized Path Routing:** `Manifest.ini` stores bare filenames (`B23.HEX`, `MP_Basketball_B23.fxml`, `Main_Timer_Wired_Timemark.fxml`, or `"None"`). Java code prepends `firmware/`, `ui/keypads/`, and `ui/handhelds/` internally so UI ComboBoxes display clean filenames directly from the model.
2. **Strict Classpath Streaming:** Load all resources under `src/main/resources` via `getClass().getResource(...)` or `getResourceAsStream(...)`—do not use `java.nio.file.Files` on relative resource paths. Match exact filename casing (`Emech_Logo_2017.fxml`, `.HEX`, `.fxml`) so packaged JAR builds work on case-sensitive filesystems.
3. **Template vs. Instance Profile Separation:**
   * Profiles parsed from `Manifest.ini` into `availableProfiles` are read-only **Templates**.
   * `activeProfile` must be a `cloneProfile(...)` copy—including on the initial boot in `buildMasterShell()`.
   * **`[Update UI]`** hot-swaps keypad/handheld FXMLs on the active clone without resetting the CPU.
   * **`[Confirm / Reboot]`** checks `sectionId`: rebooting the *same* `sectionId` keeps custom UI selections while committing staged J6 jumpers/switches; switching to a *different* `sectionId` clones a fresh template from `Manifest.ini`, discarding temporary UI/jumper overrides. Both buttons close the Config Drawer before applying updates.
4. **Config Drawer Staging vs. Committing:** Selecting profiles, toggling graphical J6 jumper covers, or flipping the MM-136 switch inside `MM_Emulator_Config.fxml` only stages changes visually. Reopening or closing the drawer without confirming restores visuals to the committed `activeProfile` state.
5. **FXML Geometry vs. CSS Styling:**
   * Keep geometry (`layoutX`, `layoutY`, `prefWidth`, `prefHeight`), text, and `userData="col,row"` in FXML; keep colors, layered button borders, fonts, and `:hover`/`:pressed` states in CSS classes (`.key-btn`, `.key-btn-red`, etc.).
   * Reference stylesheets in FXML using root-relative classpath paths: `stylesheets="/com/emech/mp1802emulator/styles/TwoThousands.css"`.
   * Bundle static `.ttf` fonts (not variable `[wght].ttf` files) and register them via `Font.loadFont(...)` at the start of `buildMasterShell()` before loading any FXML. Do not introduce OS-specific fonts (`Arial`, `Franklin Gothic`, `Courier New`, `Consolas`).

## 5. Solved Pitfalls (Do Not Regress)
* **Dynamic Handheld LEDs & Scene Builder Defaults:** Handheld FXMLs set preview IDs like `id="green-led-on"` or `id="red-led-on"` on `fx:id="runningLight"`. `spawnHandheldWindows()` extracts the prefix before `-led-` (`red`, `green`, etc.), transfers the `Circle` reference to `gameClockLed` or `shotClockLed` (nulling `runningLight` between loads), and immediately invokes `updateHandheldLEDs(isGameClockOn, isShotClockOn)` so newly spawned windows reflect live CPU state even when the clock is stopped.
* **`fx:include` Namespace Isolation:** Pure-graphic components (`Emech_Logo_2017.fxml` centered at `(0,0)` for drift-free `scaleX`/`scaleY`, and `Poss_Arrow_Icons.fxml`) are safe to embed via `<fx:include>`. Do **not** move nodes with `ConsoleController`-bound `fx:id`s (`line1LCD`, `line2LCD`, `btnConfig`, `lblProfileName`) into `<fx:include>` files, as `FXMLLoader` isolates included `fx:id` namespaces and leaves parent controller fields `null`.
* **JavaFX `SVGPath` Parser Quirk:** JavaFX's `SVGPath` parser aborts on implicit repeated smooth-cubic (`s`) coordinate sets preceded by a comma. Use `<Circle>` + explicit `M`/`L`/`Z` `<SVGPath>` commands if vector exports fail to render.
* **Overlay Hitboxes:** Any decorative `Label`, `Rectangle`, `Polygon`, or `Group` placed above an interactive `<Button>` or pin header must include `mouseTransparent="true"`.
* **1990s Contiguous Button Grids:** `Nineties.css` `.key-btn` is `60x60` with `-fx-background-insets: 0, 2` (`0, 2, 3` on `:hover`/`:pressed` so the outer `#023f88` border never changes color). Step adjacent grid buttons by `58px` (`60 - 2`) so `2px` borders overlap cleanly instead of doubling to `4px`.

## 6. Next Roadmap Milestones
1. **Scoreboard Model Filter:** Add a Scoreboard Model selector in `MM_Emulator_Config.fxml` + `ConsoleController` backed by `EmulatorProfile.scoreboardModels` to filter `cboSoftwareProfile` to compatible firmware profiles (plus an "All" view).
2. **Serial Logger CSS Cleanup:** Move any remaining inline `Courier New`/`Consolas` font calls on `logHeader` and `serialLog` (`ListCell`) in `ConsoleController.java` into `Base.css` using a bundled monospaced `.ttf` font.
3. **Master Console Templates & Amber LEDs:** Finalize reusable base templates for 1990s/2000s MP and MM consoles, and add `#amber-led-on` / `#amber-led-off` radial gradients to `Base.css`.
4. **Full 40-ROM Catalog Expansion:** Build out keypad/handheld FXMLs, `Manifest.ini` profiles, and `Protocol.ini` GBW dictionaries across all remaining `.HEX` packages in `firmware/`.
