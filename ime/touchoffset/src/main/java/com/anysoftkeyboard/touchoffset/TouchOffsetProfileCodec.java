package com.anysoftkeyboard.touchoffset;

import androidx.annotation.NonNull;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Versioned binary codec for persisting {@code Map<String, float[]>} touch-offset profile states.
 */
public final class TouchOffsetProfileCodec {

  /** ASCII "ASKT" magic header identifying touch-offset profile streams. */
  public static final int MAGIC = 0x41534B54;

  public static final int FORMAT_VERSION = 1;
  static final int MAX_PROFILES = 256;
  static final int MAX_STATE_LENGTH = 4096;

  private TouchOffsetProfileCodec() {}

  /** Serializes {@code profiles} to a newly allocated byte array. */
  @NonNull
  public static byte[] encode(@NonNull Map<String, float[]> profiles) {
    final ByteArrayOutputStream output = new ByteArrayOutputStream();
    try {
      write(profiles, output);
    } catch (IOException e) {
      throw new IllegalStateException("Unexpected IOException writing to ByteArrayOutputStream", e);
    }
    return output.toByteArray();
  }

  /** Deserializes profiles from {@code bytes}, throwing {@link IOException} if malformed. */
  @NonNull
  public static Map<String, float[]> decode(@NonNull byte[] bytes) throws IOException {
    return read(new ByteArrayInputStream(bytes));
  }

  /**
   * Writes {@code profiles} to {@code outputStream} without closing the stream.
   *
   * @throws IllegalArgumentException if any key is null or empty, any state array is null or too
   *     long, or any value is non-finite.
   */
  public static void write(
      @NonNull Map<String, float[]> profiles, @NonNull OutputStream outputStream)
      throws IOException {
    if (profiles.size() > MAX_PROFILES) {
      throw new IllegalArgumentException("Too many profiles: " + profiles.size());
    }
    final List<Map.Entry<String, float[]>> sortedEntries = new ArrayList<>(profiles.size());
    for (Map.Entry<String, float[]> entry : profiles.entrySet()) {
      final String key = entry.getKey();
      if (key == null || key.isEmpty()) {
        throw new IllegalArgumentException("Profile key must be non-empty.");
      }
      final float[] state = entry.getValue();
      if (state == null) {
        throw new IllegalArgumentException("Profile state must not be null for key: " + key);
      }
      if (state.length > MAX_STATE_LENGTH) {
        throw new IllegalArgumentException("Profile state too long: " + state.length);
      }
      for (float value : state) {
        if (!Float.isFinite(value)) {
          throw new IllegalArgumentException("Non-finite float value in profile: " + key);
        }
      }
      sortedEntries.add(entry);
    }
    sortedEntries.sort(Map.Entry.comparingByKey());

    final DataOutputStream out = new DataOutputStream(outputStream);
    out.writeInt(MAGIC);
    out.writeInt(FORMAT_VERSION);
    out.writeInt(sortedEntries.size());
    for (Map.Entry<String, float[]> entry : sortedEntries) {
      out.writeUTF(entry.getKey());
      final float[] state = entry.getValue();
      out.writeInt(state.length);
      for (float value : state) {
        out.writeFloat(value);
      }
    }
    out.flush();
  }

  /**
   * Reads a profile map from {@code inputStream} without closing the stream.
   *
   * @throws IOException if the stream is truncated, corrupt, uses an unknown magic/version, or
   *     contains invalid counts, empty/duplicate keys, or non-finite floats.
   */
  @NonNull
  public static Map<String, float[]> read(@NonNull InputStream inputStream) throws IOException {
    final DataInputStream in = new DataInputStream(inputStream);
    final int magic = in.readInt();
    if (magic != MAGIC) {
      throw new IOException("Invalid touch-offset magic header: 0x" + Integer.toHexString(magic));
    }
    final int version = in.readInt();
    if (version != FORMAT_VERSION) {
      throw new IOException("Unsupported touch-offset format version: " + version);
    }
    final int profileCount = in.readInt();
    if (profileCount < 0 || profileCount > MAX_PROFILES) {
      throw new IOException("Invalid touch-offset profile count: " + profileCount);
    }

    final Map<String, float[]> profiles = new LinkedHashMap<>(profileCount);
    for (int i = 0; i < profileCount; i++) {
      final String key = in.readUTF();
      if (key.isEmpty()) {
        throw new IOException("Empty touch-offset profile key");
      }
      if (profiles.containsKey(key)) {
        throw new IOException("Duplicate touch-offset profile key: " + key);
      }
      final int stateLength = in.readInt();
      if (stateLength < 0 || stateLength > MAX_STATE_LENGTH) {
        throw new IOException("Invalid touch-offset state length: " + stateLength);
      }
      final float[] state = new float[stateLength];
      for (int j = 0; j < stateLength; j++) {
        final float value = in.readFloat();
        if (!Float.isFinite(value)) {
          throw new IOException("Non-finite float in touch-offset profile: " + key);
        }
        state[j] = value;
      }
      profiles.put(key, state);
    }
    return profiles;
  }
}
