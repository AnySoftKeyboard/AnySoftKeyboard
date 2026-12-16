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
   * thread after user unlock. Returns an empty map if the file is missing or corrupt.
   */
  @NonNull
  public Map<String, float[]> load() {
    synchronized (FILE_LOCK) {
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
  }

  /**
   * Atomically writes {@code profiles} to Credential-Encrypted storage. Must be called on a
   * background thread after user unlock.
   */
  public void save(@NonNull Map<String, float[]> profiles) {
    final byte[] encoded = TouchOffsetProfileCodec.encode(profiles);
    synchronized (FILE_LOCK) {
      final AtomicFile atomicFile = getAtomicFileLocked();
      if (atomicFile == null) {
        return;
      }
      FileOutputStream outputStream = null;
      try {
        outputStream = atomicFile.startWrite();
        outputStream.write(encoded);
        outputStream.flush();
        atomicFile.finishWrite(outputStream);
      } catch (IOException e) {
        Logger.w(TAG, e, "Failed to save touch-offset profiles.");
        if (outputStream != null) {
          atomicFile.failWrite(outputStream);
        }
      }
    }
  }

  /**
   * Deletes the persisted profiles file from Credential-Encrypted storage. Must be called on a
   * background thread after user unlock.
   */
  public void delete() {
    synchronized (FILE_LOCK) {
      final AtomicFile atomicFile = getAtomicFileLocked();
      if (atomicFile != null) {
        atomicFile.delete();
      }
    }
  }
}
