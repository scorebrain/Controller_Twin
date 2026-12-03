# Keypad FXML Authoring Guide

Quick reference for hand-coding new keypad layouts under
`src/main/resources/com/emech/mp1802emulator/ui/keypads/`.

## 1. Workflow for a New Console Layout
1. Copy `TEMPLATE_MP_1990s.fxml` or `TEMPLATE_MP_2000s.fxml` into `ui/keypads/`.
2. Update the sport title `<Label>`(s) and each `<Button>`'s `text` and `userData="col,row"`.
   * Leave out `onMousePressed` / `onMouseReleased` — `ConsoleController.wireMatrixButtons(...)` attaches them automatically to any `Button` with `userData="col,row"`.
   * For unpopulated blank keys, leave `userData` unset (or `"?,?"`).
3. Add the new `.fxml` filename to `[UI_ASSETS] Keypads = [...]` in `config/Manifest.ini` and reference it in any matching profile's `KeypadLayout="..."`.

> **Important:** Always keep `fx:id="line1LCD"`, `fx:id="line2LCD"`, `fx:id="btnConfig"`, `fx:id="lblProfileName"`, and MM panel LEDs (`fx:id="powerLight"`, `fx:id="mainTimerRunning"`) directly in the keypad FXML — never inside an `<fx:include>`.

## 2. Split & Multi-Line Keys (`<Button><graphic>`)
Instead of placing separate `<Label>` and `<Rectangle>` nodes over a `<Button>`, embed a `<VBox>` inside `<Button><graphic>`:

```xml
<Button userData="4,4" styleClass="key-btn" layoutX="318.75" layoutY="402.75">
    <graphic>
        <VBox styleClass="key-split">
            <Label styleClass="key-lbl, lbl-green, lbl-sm" text="PER +1" />
            <Region styleClass="key-divider" />
            <Label styleClass="key-lbl, lbl-red, lbl-sm" text="QTR +1" />
        </VBox>
    </graphic>
</Button>
```

* Use `key-split-tight` instead of `key-split` for dense 3–4 line keys (`TEAM FOULS / POINTS / WON`).
* Use `Region` with `styleClass="key-divider"` (45px) or `styleClass="key-divider-short"` (34px).

## 3. Composable CSS Classes
* **Button Styles:** `key-btn`, `key-btn-red`, `key-btn-number` (1990s), plus density modifiers `lbl-sm`, `lbl-xs`, `lbl-tight` directly on `<Button>` when text needs tighter spacing.
* **Label Base & Modifiers:** `key-lbl` combined with:
  * Colors (2000s): `lbl-red`, `lbl-green`, `lbl-gray`, `lbl-white` (1990s: `lbl-red`)
  * Sizes & Spacing: `lbl-sm` (11px / 9.5px in 1990s), `lbl-xs` (10px / 8.5px), `lbl-2xs` (9px), `lbl-tight` (`-fx-line-spacing: -2; -fx-padding: 0;`)
* **Panel / Handheld LEDs (`Base.css`):** Set `id="red-led-on"`, `id="green-led-on"`, or `id="amber-led-on"` (or `-off`) on `powerLight`, `mainTimerRunning`, or `runningLight`; `ConsoleController` preserves the color prefix dynamically.
