# X2 Pro input mapping on iPhone Air

[Report #3](https://github.com/hakami55/gamesir-x2pro-apple-patcher/issues/3)
covers one iPhone Air on iOS 27.0 and one Xbox X2 Pro running MAIN 129.24,
hardware 2.0, slave 129.3, mode 3. The tester used a local alpha1 derivative
with the same patched MAIN image as this change. The published alpha1/alpha2
APKs do not include these fixes. This was not an older-firmware upgrade test.

## Finding the mapping

The patched USB identity is 04b4:2412 with device revision 0500. On macOS,
look under /System/Library/AssetsV2/com_apple_MobileAsset_GameController_DB1
for an installed GameControllers-Custom.bundle. Match the identity in
Info.plist and inspect Personalities/Flydigi/Vader2Pro/MobileUSB*.plist
with plutil. Compare Model → Driver → Elements in both profiles. The
[Flydigi back-button bridge](https://github.com/Sisyphu5s/flydigi-back-buttons-macos-bridge)
helped locate these profiles. No Apple assets are needed to run the patcher.

For this layout the button predicate index is zero-based and the HID usages
are one-based. These profiles are clues about iOS behavior, not a universal
conversion formula. The browser reports standard Gamepad API indices. A
native app can see additional controls.

| Physical control | HID button usage | Apple profile target | Browser or native result |
| --- | --- | --- | --- |
| A, B, X, Y | 1, 2, 4, 5 | A, B, X, Y | B0–B3 |
| LB, RB | 7, 8 | Shoulders | B4, B5 |
| LT, RT | Simulation controls C4, C5 | Triggers | B6, B7, correct direction |
| View, Menu | 11, 12 | Select, Start | B8, B9 |
| Left and right stick clicks | 13, 14 | L3, R3 | B10, B11 |
| Xbox logo | 20 | Home | B16, Game Center and PXPlay |
| Capture | 17 | M3 in the back-button profile | PXPlay can bind it, browser did not show it |
| Rear M1, M2 | 15, 16 reserved | M1, M2 in the back-button profile | No independent reports observed |

## Descriptor and regression checks

The 217-byte descriptor keeps report 3 at 11 payload bytes and report 4 at
two. Report 3 bit 60 now selects Home and bits 61–62 select the stick clicks.
The trigger maxima use explicit 16-bit positive 255 values following
[xpanhol in #1](https://github.com/hakami55/gamesir-x2pro-apple-patcher/issues/1)
and [codeKthALL in #2](https://github.com/hakami55/gamesir-x2pro-apple-patcher/issues/2).
Report 4 stays in the gamepad collection. Bit 8 becomes button 17 and bit 9
becomes padding. This replaces the Android Volume Down + Power screenshot
shortcut. Report 3 skips usage 17 to avoid duplicates.

Run `python3 scripts/check-hid.py` from the repository root with Python 3.9+
and assertions enabled. It rebuilds the transport image in memory from the
documented delta and checks the changed fields. On hardware, check each
trigger at rest, mid-travel and full travel, both stick clicks separately,
and Home and Capture in a native app. Test the D-pad and ordinary buttons
again. A matching USB identity alone cannot distinguish patch revisions.
