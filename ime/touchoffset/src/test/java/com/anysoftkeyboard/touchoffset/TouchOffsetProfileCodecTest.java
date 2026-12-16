package com.anysoftkeyboard.touchoffset;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.Test;

public class TouchOffsetProfileCodecTest {

  @Test
  public void testRoundTripMultipleProfiles() throws Exception {
    final Map<String, float[]> input = new LinkedHashMap<>();
    input.put("portrait:alphabet:mode_0:condense_None", new float[] {1.5f, -2.25f, 0f, 3.75f});
    input.put("landscape:alphabet:mode_2:condense_Split", new float[] {-0.125f, 4.5f});
    input.put("portrait:non_alphabet:mode_0:condense_CompactToLeft", new float[0]);

    final byte[] encoded = TouchOffsetProfileCodec.encode(input);
    final Map<String, float[]> decoded = TouchOffsetProfileCodec.decode(encoded);

    assertEquals(input.keySet(), decoded.keySet());
    for (Map.Entry<String, float[]> entry : input.entrySet()) {
      assertArrayEquals(entry.getValue(), decoded.get(entry.getKey()), 0f);
    }
  }

  @Test
  public void testRoundTripEmptyMap() throws Exception {
    final byte[] encoded = TouchOffsetProfileCodec.encode(Collections.emptyMap());
    final Map<String, float[]> decoded = TouchOffsetProfileCodec.decode(encoded);
    assertTrue(decoded.isEmpty());
  }

  @Test
  public void testRejectsInvalidMagic() throws Exception {
    final ByteArrayOutputStream baos = new ByteArrayOutputStream();
    final DataOutputStream out = new DataOutputStream(baos);
    out.writeInt(0x12345678);
    out.writeInt(TouchOffsetProfileCodec.FORMAT_VERSION);
    out.writeInt(0);
    out.flush();
    final byte[] bytes = baos.toByteArray();
    assertThrows(IOException.class, () -> TouchOffsetProfileCodec.decode(bytes));
  }

  @Test
  public void testRejectsUnknownVersion() throws Exception {
    final ByteArrayOutputStream baos = new ByteArrayOutputStream();
    final DataOutputStream out = new DataOutputStream(baos);
    out.writeInt(TouchOffsetProfileCodec.MAGIC);
    out.writeInt(TouchOffsetProfileCodec.FORMAT_VERSION + 1);
    out.writeInt(0);
    out.flush();
    final byte[] bytes = baos.toByteArray();
    assertThrows(IOException.class, () -> TouchOffsetProfileCodec.decode(bytes));
  }

  @Test
  public void testRejectsTruncatedStreams() {
    final Map<String, float[]> input =
        Collections.singletonMap("portrait:alphabet:mode_0:condense_None", new float[] {1f, 2f});
    final byte[] valid = TouchOffsetProfileCodec.encode(input);

    for (int len = 0; len < valid.length; len++) {
      final byte[] truncated = Arrays.copyOf(valid, len);
      assertThrows(
          "Expected IOException for truncated length " + len,
          IOException.class,
          () -> TouchOffsetProfileCodec.decode(truncated));
    }
  }

  @Test
  public void testRejectsGarbageData() {
    final byte[] garbage = "not valid binary data".getBytes(StandardCharsets.UTF_8);
    assertThrows(IOException.class, () -> TouchOffsetProfileCodec.decode(garbage));
  }

  @Test
  public void testRejectsNegativeAndOversizedProfileCounts() throws Exception {
    for (int badCount :
        new int[] {-1, TouchOffsetProfileCodec.MAX_PROFILES + 1, Integer.MAX_VALUE}) {
      final ByteArrayOutputStream baos = new ByteArrayOutputStream();
      final DataOutputStream out = new DataOutputStream(baos);
      out.writeInt(TouchOffsetProfileCodec.MAGIC);
      out.writeInt(TouchOffsetProfileCodec.FORMAT_VERSION);
      out.writeInt(badCount);
      out.flush();
      final byte[] bytes = baos.toByteArray();
      assertThrows(IOException.class, () -> TouchOffsetProfileCodec.decode(bytes));
    }
  }

  @Test
  public void testRejectsNegativeAndOversizedStateLengths() throws Exception {
    for (int badLen :
        new int[] {-1, TouchOffsetProfileCodec.MAX_STATE_LENGTH + 1, Integer.MAX_VALUE}) {
      final ByteArrayOutputStream baos = new ByteArrayOutputStream();
      final DataOutputStream out = new DataOutputStream(baos);
      out.writeInt(TouchOffsetProfileCodec.MAGIC);
      out.writeInt(TouchOffsetProfileCodec.FORMAT_VERSION);
      out.writeInt(1);
      out.writeUTF("profile");
      out.writeInt(badLen);
      out.flush();
      final byte[] bytes = baos.toByteArray();
      assertThrows(IOException.class, () -> TouchOffsetProfileCodec.decode(bytes));
    }
  }

  @Test
  public void testRejectsEmptyAndDuplicateKeys() throws Exception {
    final ByteArrayOutputStream emptyKey = new ByteArrayOutputStream();
    final DataOutputStream emptyOut = new DataOutputStream(emptyKey);
    emptyOut.writeInt(TouchOffsetProfileCodec.MAGIC);
    emptyOut.writeInt(TouchOffsetProfileCodec.FORMAT_VERSION);
    emptyOut.writeInt(1);
    emptyOut.writeUTF("");
    emptyOut.writeInt(0);
    emptyOut.flush();
    final byte[] emptyKeyBytes = emptyKey.toByteArray();
    assertThrows(IOException.class, () -> TouchOffsetProfileCodec.decode(emptyKeyBytes));

    final ByteArrayOutputStream dupKey = new ByteArrayOutputStream();
    final DataOutputStream dupOut = new DataOutputStream(dupKey);
    dupOut.writeInt(TouchOffsetProfileCodec.MAGIC);
    dupOut.writeInt(TouchOffsetProfileCodec.FORMAT_VERSION);
    dupOut.writeInt(2);
    dupOut.writeUTF("same");
    dupOut.writeInt(1);
    dupOut.writeFloat(1f);
    dupOut.writeUTF("same");
    dupOut.writeInt(1);
    dupOut.writeFloat(2f);
    dupOut.flush();
    final byte[] dupKeyBytes = dupKey.toByteArray();
    assertThrows(IOException.class, () -> TouchOffsetProfileCodec.decode(dupKeyBytes));
  }

  @Test
  public void testRejectsNonFiniteFloatsOnDecodeAndEncode() throws Exception {
    for (float badFloat :
        new float[] {Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY}) {
      final ByteArrayOutputStream baos = new ByteArrayOutputStream();
      final DataOutputStream out = new DataOutputStream(baos);
      out.writeInt(TouchOffsetProfileCodec.MAGIC);
      out.writeInt(TouchOffsetProfileCodec.FORMAT_VERSION);
      out.writeInt(1);
      out.writeUTF("profile");
      out.writeInt(2);
      out.writeFloat(1f);
      out.writeFloat(badFloat);
      out.flush();
      final byte[] badFloatBytes = baos.toByteArray();
      assertThrows(IOException.class, () -> TouchOffsetProfileCodec.decode(badFloatBytes));

      final Map<String, float[]> badMap =
          Collections.singletonMap("profile", new float[] {badFloat});
      assertThrows(IllegalArgumentException.class, () -> TouchOffsetProfileCodec.encode(badMap));
    }
  }

  @Test
  public void testRejectsNullKeyInMultiEntryMapWithoutWritingPartialHeader() {
    final Map<String, float[]> badMap = new LinkedHashMap<>();
    badMap.put("portrait:alphabet:mode_0:condense_None", new float[] {1f});
    badMap.put(null, new float[] {2f});

    final ByteArrayOutputStream out = new ByteArrayOutputStream();
    assertThrows(IllegalArgumentException.class, () -> TouchOffsetProfileCodec.write(badMap, out));
    assertEquals(0, out.size());
  }
}
