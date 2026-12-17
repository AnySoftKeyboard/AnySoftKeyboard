package com.anysoftkeyboard.touchoffset.android;

import android.content.Context;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.core.util.AtomicFile;
import com.anysoftkeyboard.base.utils.Logger;
import com.anysoftkeyboard.touchoffset.TouchOffsetProfileCodec;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Thread-safe, atomic file storage for touch-offset profiles in Credential-Encrypted storage.
 *
 * <p>Resolves {@link Context#getFilesDir()} lazily on the calling (background) thread so Direct
 * Boot construction does not touch Credential-Encrypted storage.
 */
public class TouchOffsetStorage {

  private static final String TAG = "ASK_TouchOffsetStorage";
  static final String DEFAULT_FILE_NAME = "touch_offset_profiles.bin";
  private static final Object FILE_LOCK = new Object();
  private static final Map<String, FileEpochState> FILE_STATES = new HashMap<>();

  private static final class FileEpochState {
    long mLatestScheduledEpoch;
    long mLastAppliedEpoch;
    long mLatestDeleteEpoch;
  }

  @NonNull private final Context mAppContext;
  @NonNull private final String mFileName;
  @Nullable private AtomicFile mAtomicFile;

  public TouchOffsetStorage(@NonNull Context context) {
    this(context, DEFAULT_FILE_NAME);
  }

  @VisibleForTesting
  TouchOffsetStorage(@NonNull Context context, @NonNull String fileName) {
    final Context appContext = context.getApplicationContext();
    mAppContext = appContext != null ? appContext : context;
    mFileName = fileName;
  }

  @NonNull
  private FileEpochState getFileStateLocked() {
    FileEpochState state = FILE_STATES.get(mFileName);
    if (state == null) {
      state = new FileEpochState();
      FILE_STATES.put(mFileName, state);
    }
    return state;
  }

  /** Allocates a monotonic epoch for an upcoming {@link #save} or {@link #mergeAndSave} call. */
  long nextSaveEpoch() {
    synchronized (FILE_LOCK) {
      final FileEpochState state = getFileStateLocked();
      return ++state.mLatestScheduledEpoch;
    }
  }

  /**
   * Allocates a monotonic epoch for an upcoming {@link #delete} call and invalidates older saves.
   */
  long nextDeleteEpoch() {
    synchronized (FILE_LOCK) {
      final FileEpochState state = getFileStateLocked();
      state.mLatestDeleteEpoch = ++state.mLatestScheduledEpoch;
      return state.mLatestDeleteEpoch;
    }
  }

  @Nullable
  private AtomicFile getAtomicFileLocked() {
    if (mAtomicFile == null) {
      final File filesDir = mAppContext.getFilesDir();
      if (filesDir == null) {
        return null;
      }
      mAtomicFile = new AtomicFile(new File(filesDir, mFileName));
    }
    return mAtomicFile;
  }

  /**
   * Loads persisted profiles from Credential-Encrypted storage. Must be called on a background
   * thread after user unlock. Returns an empty map if the file is missing, pending deletion, or
   * corrupt.
   */
  @NonNull
  public Map<String, float[]> load() {
    synchronized (FILE_LOCK) {
      final FileEpochState state = getFileStateLocked();
      if (state.mLastAppliedEpoch < state.mLatestDeleteEpoch) {
        Logger.d(TAG, "TouchOffset: storage.load skipped due to pending delete");
        return Collections.emptyMap();
      }
      final Map<String, float[]> loaded = loadLocked();
      Logger.d(TAG, "TouchOffset: storage.load count=%d keys=%s", loaded.size(), loaded.keySet());
      return loaded;
    }
  }

  @NonNull
  private Map<String, float[]> loadLocked() {
    final AtomicFile atomicFile = getAtomicFileLocked();
    if (atomicFile == null) {
      return Collections.emptyMap();
    }
    try (FileInputStream inputStream = atomicFile.openRead()) {
      return TouchOffsetProfileCodec.read(inputStream);
    } catch (FileNotFoundException e) {
      return Collections.emptyMap();
    } catch (IOException e) {
      Logger.w(TAG, e, "Failed to read touch-offset profiles; recovering with empty state.");
      return Collections.emptyMap();
    }
  }

  /**
   * Atomically writes {@code profiles} to Credential-Encrypted storage. Must be called on a
   * background thread after user unlock.
   */
  public void save(@NonNull Map<String, float[]> profiles) {
    save(profiles, nextSaveEpoch());
  }

  /**
   * Atomically writes {@code profiles} if {@code expectedEpoch} has not been superseded by a newer
   * save or delete request.
   */
  void save(@NonNull Map<String, float[]> profiles, long expectedEpoch) {
    final byte[] encoded = TouchOffsetProfileCodec.encode(profiles);
    synchronized (FILE_LOCK) {
      final FileEpochState state = getFileStateLocked();
      if (expectedEpoch <= state.mLatestDeleteEpoch || expectedEpoch <= state.mLastAppliedEpoch) {
        Logger.d(TAG, "TouchOffset: storage.save skipped stale epoch=%d", expectedEpoch);
        return;
      }
      if (writeLocked(encoded)) {
        state.mLastAppliedEpoch = expectedEpoch;
        Logger.d(
            TAG,
            "TouchOffset: storage.save wrote count=%d keys=%s epoch=%d",
            profiles.size(),
            profiles.keySet(),
            expectedEpoch);
      }
    }
  }

  /**
   * Merges {@code updatedProfiles} on top of any non-deleted profiles already on disk and writes
   * the result atomically if {@code expectedEpoch} has not been superseded.
   */
  void mergeAndSave(@NonNull Map<String, float[]> updatedProfiles, long expectedEpoch) {
    synchronized (FILE_LOCK) {
      final FileEpochState state = getFileStateLocked();
      if (expectedEpoch <= state.mLatestDeleteEpoch || expectedEpoch <= state.mLastAppliedEpoch) {
        Logger.d(TAG, "TouchOffset: storage.mergeAndSave skipped stale epoch=%d", expectedEpoch);
        return;
      }
      final Map<String, float[]> existing =
          state.mLastAppliedEpoch < state.mLatestDeleteEpoch
              ? Collections.emptyMap()
              : loadLocked();
      final Map<String, float[]> merged = new LinkedHashMap<>(existing);
      merged.putAll(updatedProfiles);
      final byte[] encoded = TouchOffsetProfileCodec.encode(merged);
      if (writeLocked(encoded)) {
        state.mLastAppliedEpoch = expectedEpoch;
        Logger.d(
            TAG,
            "TouchOffset: storage.mergeAndSave wrote count=%d keys=%s epoch=%d",
            merged.size(),
            merged.keySet(),
            expectedEpoch);
      }
    }
  }

  private boolean writeLocked(@NonNull byte[] encoded) {
    final AtomicFile atomicFile = getAtomicFileLocked();
    if (atomicFile == null) {
      return false;
    }
    FileOutputStream outputStream = null;
    try {
      outputStream = atomicFile.startWrite();
      outputStream.write(encoded);
      outputStream.flush();
      atomicFile.finishWrite(outputStream);
      return true;
    } catch (IOException e) {
      Logger.w(TAG, e, "Failed to save touch-offset profiles.");
      if (outputStream != null) {
        atomicFile.failWrite(outputStream);
      }
      return false;
    }
  }

  /**
   * Atomically removes {@code profileKey} from persisted profiles and writes the remaining map (or
   * deletes the file if empty), unless {@code expectedEpoch} has been superseded.
   */
  void removeProfile(@NonNull String profileKey, long expectedEpoch) {
    synchronized (FILE_LOCK) {
      final FileEpochState state = getFileStateLocked();
      if (expectedEpoch <= state.mLatestDeleteEpoch || expectedEpoch <= state.mLastAppliedEpoch) {
        return;
      }
      final Map<String, float[]> existing =
          state.mLastAppliedEpoch < state.mLatestDeleteEpoch
              ? Collections.emptyMap()
              : loadLocked();
      if (!existing.containsKey(profileKey)) {
        state.mLastAppliedEpoch = expectedEpoch;
        return;
      }
      final Map<String, float[]> remaining = new LinkedHashMap<>(existing);
      remaining.remove(profileKey);
      if (remaining.isEmpty()) {
        final AtomicFile atomicFile = getAtomicFileLocked();
        if (atomicFile != null) {
          atomicFile.delete();
        }
        state.mLastAppliedEpoch = expectedEpoch;
      } else {
        final byte[] encoded = TouchOffsetProfileCodec.encode(remaining);
        if (writeLocked(encoded)) {
          state.mLastAppliedEpoch = expectedEpoch;
        }
      }
    }
  }

  /**
   * Deletes the persisted profiles file from Credential-Encrypted storage. Must be called on a
   * background thread after user unlock.
   */
  public void delete() {
    delete(nextDeleteEpoch());
  }

  /** Deletes the persisted profiles file unless a newer epoch has already been applied. */
  void delete(long expectedEpoch) {
    synchronized (FILE_LOCK) {
      final FileEpochState state = getFileStateLocked();
      if (expectedEpoch <= state.mLastAppliedEpoch) {
        return;
      }
      final AtomicFile atomicFile = getAtomicFileLocked();
      if (atomicFile != null) {
        atomicFile.delete();
      }
      state.mLastAppliedEpoch = expectedEpoch;
    }
  }
}
