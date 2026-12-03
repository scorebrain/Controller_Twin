# Appendix: Console Hardware Quirks, Matrix Quirks & Firmware Organization

*(Supplements `emulator_spec.md` with J6 bit-mapping, front-panel switch overrides, handheld matrix wiring, console era differences, and multi-profile ROM conventions.)*

## 1. J6 Option Header (`INP 7`) Bit Ordering & Polarity
* **Physical Layout:** Header J6 consists of 8 two-pin jumper positions labeled `1` through `8`.
* **MSB-to-LSB Bit Mapping:** Position index `i` (`0..7` for `J6-1..J6-8`) maps to bit `7 - i` on `INP 7`:
  * `J6-1` = Bit 7 (decimal weight `128` / `0x80`)
  * `J6-2` = Bit 6 (`64`) ... `J6-7` = Bit 1 (`2`) ... `J6-8` = Bit 0 (`1`)
* **Active-Low Electrical Sense:** Unpopulated pins float high (`1`, resting byte `0xFF`). Installing a shunt pulls that bit to ground (`0`).
* **Manifest Convention:** `OptionJumpers` in `Manifest.ini` stores the positive decimal sum of *installed* shunts (`0` = all open, `1` = `J6-8`, `3` = `J6-7` + `J6-8`, `16` = `J6-4`, `48` = `J6-3` + `J6-4`, `128` = `J6-1`). The emulator applies bitwise inversion (`~customJumpers & 0xFF`) before presenting the byte to `INP 7`. Because most ROMs sample J6 only during cold/warm reset initialization, changing J6 shunts requires a CPU reboot.

## 2. Multi-Sport Toggle Switch Override (`MM-136` / `MC4`)
* Certain multi-sport MM consoles (such as the MM-136 combo console running `MC4.HEX`) wire a physical SPST Sport Select toggle switch directly across a J6 header position rather than using a dedicated input port.
* In `Manifest.ini`, `SelectSwitchJ6Pins=1` binds the switch to `J6-1` (Bit 7 / weight `128`), and `SelectSwitchClosed` defines the default state (`false` / `0` = Football mode in `MC4.A`; `true` / `128` = Baseball mode in `MC4.B`).

## 3. Keypad Matrix Topology & Parallel Handheld Quirks
* **Matrix Coordinates (`col,row`):** 8 columns (`0..7`) × 5 rows (`0..4`).
  * **MP 37-Key Consoles:** Columns `0..3` × Rows `0..3` form the 16-key left function block; Columns `4..6` × Rows `0..3` form the 12-key center numeric/alphanumeric pad (`7-8-9`, `4-5-6`, `1-2-3`, `CLEAR-0-ENTER`); Column `7` × Rows `0..3` forms the 4-key right setup column (`NEW GAME` at `7,1`); Row `4` populates up to 5 spaced primary game keys along the bottom (`0,4`, `2,4`, `4,4`, `6,4`, `7,4`).
* **Main Timer Handheld (`RUN` vs. `STOP` on `7,4`):**
  * Both buttons on 2-button wired main-timer handhelds (`Main_Timer_Wired_Timemark`, `Main_Timer_Wired_CX5`) short **`7,4`**, the exact same matrix node as the console's `CLOCK ON / OFF` key.
  * To prevent `RUN` from stopping an active clock (or `STOP` from starting a stopped clock), the UI gates `btnRun` (disabled when the game-clock PoV LED is active) and `btnStop` (disabled when the game-clock PoV LED is off).
* **Aux Handhelds (Shot / Play Clock on Odd Columns of Row 4):**
  * Aux handheld switches wire into the unpopulated odd columns of Row `4`:
    * `1,4` — Primary reset (`RESET 1` / top round button)
    * `3,4` — Secondary reset (`RESET 2` / middle round button)
    * `5,4` — Display blanking (`BLANK` / bottom square button on 3-button CX5 assemblies; omitted on 1- and 2-button handhelds)

## 4. Hardware Platform & Era Distinctions
* **MP vs. MM Enclosures:**
  * **MP Series:** Full-width consoles equipped with an ST7066U/HD44780 2×16 character LCD (`line1LCD`, `line2LCD`) and no discrete LEDs on the main keypad overlay.
  * **MM Series:** Compact (~15-key) consoles without an LCD; status feedback relies on discrete front-panel LEDs (`powerLight` continuously lit while powered; `mainTimerRunning` tracking main timer status) plus handheld LEDs.
* **1990s ("Timemark") vs. 2000s ("CX4 / CX5") Consoles:**
  * **1990s Era:** `#d2d9d9` light-gray overlays, `#023f88` royal-blue contiguous `2px` square button grids (`#cc2200` red `CLOCK ON / OFF`), sans-serif silkscreen address block (`P.O. BOX 102 #3 INDUSTRIAL PARKWAY, WRIGHTSVILLE, GA`), round black handheld buttons, and **red** `RUNNING` LEDs.
  * **2000s CX4/CX5 Era:** `#bbbbbb` medium-gray overlays, `#222222` rounded framing outlines, `#011e41` navy-bordered white rounded-square keys (`#a32035` crimson `CLOCK ON / OFF`), parallelogram Electro-Mech logo badge (`72 Industrial Blvd.`), condensed alphanumeric sub-legends (`A B C` .. `& - . !`) on keys `7`–`0` for Electronic Team Names (ETN), white round/square handheld switches, and **green** (or **amber** on select variants) `RUNNING` LEDs.

## 5. Multi-Personality ROMs & Firmware Catalog Conventions
* **NVRAM & Protocol Isolation:** Single `.HEX` binaries frequently host multiple operational personalities selected via J6 shunts (e.g., `B23.HEX` supports bullet vs. numeric quarters; `MBBA.HEX` supports runs to 99 vs. 19 and 4-digit vs. 2-digit timers; `MC4.HEX` supports Football vs. Baseball). Keying `.nvram` files and `Protocol.ini` sections by `ProtocolProfile` rather than `.HEX` filename prevents incompatible RAM structures from colliding across jumper modes.
* **ROM Prefix Families in `firmware/` (Typical Groupings — Verify Per Disassembly/Manual):**
  * **Basketball / Volleyball / Wrestling:** `B23`, `BX3`, `BX4`, `BY1`, `N23`
  * **Baseball / Linescore:** `BB4`, `BB5`, `BB6`, `BBH`, `LB2`
  * **Football / Track:** `F16`, `FC1`, `FR2`, `T17`, `RT4`, `RX1`, `RX2`
  * **Hockey / Lacrosse / Soccer:** `H17`, `HL1`, `HS1`, `S01`, `S02`, `SK2`, `SS1`
  * **Combo / Specialty MP:** `C04` (Football/Baseball), `CT2`, `BMX`, `E01`, `R02`, `ST2`, `SW3`
  * **MM Compact Series:** `MB5`, `MBB8`, `MBB9`, `MBBA` (MM Baseball), `MC4` (MM-136 Combo), `MF5`
