package io.github.hakami55.x2patcher;

import java.io.*;
import java.util.*;

final class Mapping {
  static final int[] codes = {
    0, 180, 181, 183, 184, 186, 187, 190, 191, 192, 193, 188, 189, 194, 176, 177, 178, 179
  };
  static final String[] names = {
    "Clear",
    "A",
    "B",
    "X",
    "Y",
    "LB",
    "RB",
    "LT",
    "RT",
    "L3",
    "R3",
    "Menu TL",
    "Menu TR",
    "Home / BR",
    "D-pad up",
    "D-pad down",
    "D-pad left",
    "D-pad right"
  };

  static String label(int a) {
    for (int i = 0; i < codes.length; i++) if (codes[i] == a) return names[i];
    return String.format("Unknown %02X", a);
  }

  static String describe(int v) {
    return v == 0 ? "Unassigned" : label(v >> 8) + ((v & 255) == 0 ? "" : " + " + label(v & 255));
  }

  static boolean known(int v) {
    for (int a : codes) if (a == v) return true;
    return false;
  }

  static boolean reversible(int v) {
    return known(v >> 8) && known(v & 255) && (v == 0 || v >= 256);
  }

  // Vendor command 1F, read/write, paddle, two assignment bytes, additive checksum.
  // -1 reads. Zero clears. Other values contain the two target codes in wire order.
  static byte[] packet(int p, int value) {
    if (p < 1 || p > 2 || value < -1 || value > 65535) throw new IllegalArgumentException();
    int w = value < 0 ? 0 : 1, a = w == 0 ? 0 : value >> 8, b = w == 0 ? 0 : value & 255;
    if (!known(a) || !known(b) || (a == 0 && b != 0))
      throw new IllegalArgumentException("Unsupported target");
    return new byte[] {31, (byte) w, (byte) p, (byte) a, (byte) b, (byte) (31 + w + p + a + b)};
  }

  static String hex(byte[] r) {
    StringBuilder s = new StringBuilder();
    for (int i = 0; i < Math.min(12, r.length); i++) s.append(String.format("%02X ", r[i] & 255));
    return s.toString().trim();
  }

  static int decode(byte[] r, int p, int w) throws IOException {
    if (r == null) throw new IOException("Missing response");
    if (r.length < 6
        || r[0] != 31
        || r[1] != w
        || r[2] != p
        || r[5] != (byte) (31 + w + p + r[3] + r[4]))
      throw new IOException("Unexpected reply • " + hex(r));
    return ((r[3] & 255) << 8) | (r[4] & 255);
  }

  static String buttons(byte[] r) {
    if (r.length < 12 || r[0] != 3) return "";
    // Physical report slots, independent of the installed HID descriptor revision.
    String s = "";
    for (int i = 0; i < 20; i++)
      if ((r[7 + i / 8] & (1 << (i % 8))) != 0) s += (s.isEmpty() ? "" : " + ") + (i + 1);
    return s;
  }
}
