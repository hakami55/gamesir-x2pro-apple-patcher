# Rear button assignments

On a patched X2 Pro, open **Configure rear buttons** and tap **Read M1 and M2**.
Choose one paddle, select a target under **Assign**, then confirm the change.
Compare the paddle with the physical target. **Clear** removes a binding.
**Undo last** remembers one previous supported binding per paddle while this
screen and USB connection remain active. Unknown bindings can only be cleared
with confirmation. Clearing one loses it.

No firmware install or restore is required. This screen checks the same patched
USB identity, exact descriptors, MAIN 129.24, hardware 2.0, slave 129.3 and
mode 3 as the patcher. It uses the same USB operation lock as firmware updates.
Do not swap controllers during a session.

## USB behavior

The normal-mode interface accepts a six-byte message padded to 64 bytes.
The command is 1F, followed by 00 for read or 01 for write, the paddle
number (01 or 02), two target bytes and the low byte of the sum of the
first five bytes. Example hex messages follow.

| Operation | Bytes |
| --- | --- |
| Read M1 | 1F 00 01 00 00 20 |
| Read M2 | 1F 00 02 00 00 21 |
| Set M1 to A | 1F 01 01 B4 00 D5 |
| Clear M2 | 1F 01 02 00 00 22 |

The target codes are GameSir assignments. They differ from HID usage numbers.
The app reads both assignments before and after a confirmed write, verifies
reply headers and checksums, and does not retry an uncertain write. A timeout
can follow a successful write. Read again before deciding what to do next.

The optional 30-second test shows one-based slots in report 3 starting at
payload bit 48. It temporarily claims interface 0. Check A first and compare
M1 or M2 against the same physical button. The test only covers this button
field. It omits axes, hat and separate reports. Pressing two controls mapped
to the same bit cannot identify which one was pressed.

A prototype on a Redmi K40 confirmed ordinary duplicate bindings on one
patched controller. Experimental codes C3 and C4 could be read back but did
not produce independent button events in this test. They are excluded from
the assignment list. The integrated screen and the complete set of targets
still need device testing.
