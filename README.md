# GigaUI – Read the Fight. Win the Fight.

**[⬇ Download](https://github.com/BooroH/GigaUI/releases/latest)**

GigaUI is a custom UI for Age of Conan, designed to improve your gameplay.

Don't let a hard-to-read UI cause you to lose a fight.

GigaUI passes the Age of Conan Patcher's file integrity check (no core game files are modified).

## Features
- Better readability – clear visual hierarchy so key information stands out
- 4K support – scales cleanly at 4K resolution
- Highly customizable – resize, reposition, color shift, and more
- Emote window editor – build your own quick-access panel for options, scripts, and addons
- Built-in DPS parser – no background app required

| Readability | Emote window editor | DPS parser |
|:---:|:---:|:---:|
| <img src="src/preview/clarity.png" height="200"> | <img src="https://github.com/user-attachments/assets/c1714318-bca4-49aa-9986-560428521144" height="200"> | <img src="src/preview/analyzer.png" height="200"> |

## Coming Soon
- Overhead debuff tracker – see debuffs above enemy nameplates
- Rotation simulator – plan and test your combo rotations

| Rotation simulator *(Work in progress)* |
|:---:|
| <img src="src/preview/simulator.png" height="200"> |

## Installation
1. Download the [latest release](https://github.com/BooroH/GigaUI/releases/latest).
2. Extract the zip and run `GigaUI.exe`.

If a Windows warning appears, click "More info" and then "Run anyway". Windows shows this warning because the exe is not code-signed (signing certificates are costly for a free project).

To uninstall, run `GigaUI.exe` and use the Uninstall button.

## Usage
#### Customization
- Change settings in `GigaUI.exe`, then type `/reloadui` in the game chat to apply them instantly. Some font changes require a game restart.
- Save or load your settings with the Import / Export buttons on the Customize page.
#### Analyzer
1. Open the Analyzer from the Emote window, or type `/loadclip GigaUI_Analyzer.swf` in chat.
2. Before the fight, click **Logcombat ON** in the Emote window (or type `/logcombat on`).
3. After the fight, click **Logcombat OFF** (or type `/logcombat off`).
4. In the Analyzer, click **Scan**, select a combat log, and click **Parse**.
5. To share the results, click **Print**, then click the link in chat. System messages must be enabled.

## Build
- JDK 25 (targeting Java 24), JavaFX SDK 27.0.1
- Eclipse + e(fx)clipse
- Encoding: UTF-8

## Contact
- Bug reports & suggestions: [GitHub Issues](https://github.com/BooroH/GigaUI/issues)
- YouTube: https://www.youtube.com/@booro7349
- Discord DM: official_booro

## License
© 2026 BooroH. All rights reserved.

- You may download, build, use, and modify GigaUI for personal use.
- You may not redistribute GigaUI or any modified version of it without permission.

Age of Conan and its original assets are property of Funcom.
