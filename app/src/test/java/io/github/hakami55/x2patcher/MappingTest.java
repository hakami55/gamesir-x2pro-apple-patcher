package io.github.hakami55.x2patcher;

import static org.junit.Assert.*;

import java.io.IOException;
import org.junit.Test;

public class MappingTest {
  @Test
  public void capturesAndKnownCommands() throws Exception {
    assertArrayEquals(Protocol.unhex("1f0001000020"), Mapping.packet(1, -1));
    assertArrayEquals(Protocol.unhex("1f0002000021"), Mapping.packet(2, -1));
    assertArrayEquals(Protocol.unhex("1f0101b400d5"), Mapping.packet(1, 0xb400));
    assertArrayEquals(Protocol.unhex("1f0102000022"), Mapping.packet(2, 0));
    assertEquals(0xc300, Mapping.decode(Protocol.unhex("1f0001c300e3"), 1, 0));
    assertFalse(Mapping.reversible(0xc300));
    assertThrows(IllegalArgumentException.class, () -> Mapping.packet(1, 0xc300));
    assertThrows(IllegalArgumentException.class, () -> Mapping.packet(3, 0));
  }

  @Test
  public void checksumAndReplyIdentity() throws Exception {
    for (int p = 1; p <= 2; p++)
      for (int a : Mapping.codes)
        for (int b : Mapping.codes) {
          if (a == 0 && b != 0) continue;
          byte[] r = Mapping.packet(p, a * 256 + b);
          assertEquals(a * 256 + b, Mapping.decode(r, p, 1));
          for (int i = 0; i < 6; i++) {
            r[i] ^= 1;
            final int paddle = p;
            assertThrows(IOException.class, () -> Mapping.decode(r, paddle, 1));
            r[i] ^= 1;
          }
        }
    assertThrows(IOException.class, () -> Mapping.decode(new byte[5], 1, 0));
  }

  @Test
  public void slotsUseReportThreeBitOffsets() {
    byte[] r = new byte[12];
    r[0] = 3;
    r[8] = (byte) 128;
    r[9] = 1;
    assertEquals("16 + 17", Mapping.buttons(r));
    r[8] = 112;
    r[9] = 0;
    assertEquals("13 + 14 + 15", Mapping.buttons(r));
    r[0] = 4;
    assertEquals("", Mapping.buttons(r));
  }
}
