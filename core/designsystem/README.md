# Sleep timer design system

Theme, icons and the components that more than one screen uses. The look follows the pictures in [`/design`](../../design); [D100](../../docs/DECISIONS.md#d100--measure-the-design-instead-of-estimating-it) lists what was measured in them.

- `SleepTimerTheme` applies `MaterialExpressiveTheme`, expressive motion and the system font. Android 12 and newer take the colors from the wallpaper; older phones, and the *Dynamic color* switch when it is off, use the palette below.
- Screens use Material color roles, never a literal color. Glance widgets get the same colors through `sleepTimerColors`.
- Material components come first. The only custom drawing is the dial for choosing a duration, because Material has no circular slider.

## Components

| Component | Use |
|---|---|
| `SleepTimerDial` | The dial (drag, keyboard, TalkBack actions) and the wavy ring of a running timer. The countdown has tabular digits and shrinks until it fits |
| `SleepTimerConnectedChoices` | Connected buttons: durations, days, theme. If one label needs a second line, all buttons switch to their `shortLabel` |
| `SleepTimerAdjustButton` | − and + pills with an icon, or a signed text where the icon doesn't fit |
| `SleepTimerPrimaryAction` | Start and Stop |
| `SegmentedSettingsCard` | One row of a settings group, with large corners on the first and last row |
| `SleepTimerSettingsScaffold`, `SleepTimerHomeTopAppBar` | App bars. The scaffold connects the collapsing title to the list, and the content must use the padding it receives |
| `SleepTimerTimePicker` | Clock or keyboard input in the phone's 12 or 24-hour format |
| `SleepTimerIcon` | Draws a `SleepTimerSymbol` in a color role |

## Icons

The icons are [Material Symbols Rounded](https://fonts.google.com/icons?icon.set=Material+Symbols&icon.style=Rounded) (Google LLC, Apache-2.0), only the ones in use, as vector drawables. The first line of each file names its source. Icons in rows are the filled variants, as in the design. Icons that show a direction have `android:autoMirrored="true"`.

To add one, download the Android file, remove the tint, keep the comment with the source, and add an entry to `SleepTimerSymbol`.

## Fallback palette provenance

`FallbackColorSchemes.kt` and the matching `values/colors.xml` / `values-night/colors.xml` were generated with Google's official [`@material/material-color-utilities` 0.4.0](https://www.npmjs.com/package/@material/material-color-utilities/v/0.4.0), from the [Material Color Utilities source](https://github.com/material-foundation/material-color-utilities/tree/main/typescript).

Generation parameters are fixed:

- Source seed: muted violet **`0xFF63597F`**.
- Variant: **Tonal Spot** (`SchemeTonalSpot`).
- Color specification: **`2025`**, platform **`phone`**.
- Contrast level: **`0`** (standard).
- Generate both `isDark = false` and `isDark = true`.

The core generation expression is:

```js
const scheme = new SchemeTonalSpot(Hct.fromInt(0xff63597f), isDark, 0, '2025', 'phone');
const color = hexFromArgb(scheme[role]);
```

The generated Kotlin file includes all 48 roles accepted by the pinned `lightColorScheme` and `darkColorScheme` factories. XML exports the roles required by the launch window and app icon from exactly the same scheme. This is a build-time artifact: Material Color Utilities is not an app runtime dependency.

The npm package has ten extensionless internal ES-module imports. For local generation with Node 24, only those temporary package import paths were normalized to their existing `.js` files; no color algorithm was changed.

The generated dark scheme closely reproduces the supplied design:

| Role | Generated | Design sample |
|---|---|---|
| `surface` | `#0F0D12` | `#0F0D12` |
| `primary` | `#CDC0EC` | `#CDC0EC` |
| `primaryContainer` | `#574D72` | `#574D72` |
| `surfaceContainer` | `#1B191F` | `#1B191E` |
| `secondaryContainer` | `#3E384C` | `#3D384C` |
| `outline` | `#78747E` | `#7A747E` |

The small differences come from the generated scheme and are kept. Light mode has its own generated tones; it is not an inversion of the dark colors.
