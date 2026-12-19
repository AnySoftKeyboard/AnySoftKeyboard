package com.anysoftkeyboard.touchoffset.android;

import static androidx.test.core.app.ApplicationProvider.getApplicationContext;

import android.app.Application;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.os.UserManager;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.anysoftkeyboard.prefs.RxSharedPrefs;
import com.anysoftkeyboard.rx.TestRxSchedulers;
import com.anysoftkeyboard.touchoffset.KeyInfo;
import com.anysoftkeyboard.touchoffset.TouchOffsetCalibrator;
import io.reactivex.subjects.BehaviorSubject;
import java.io.File;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;
import org.robolectric.Shadows;
import org.robolectric.shadows.ShadowUserManager;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class TouchOffsetPersistenceTest {

  private Application mApplication;
  private ShadowUserManager mShadowUserManager;
  private TouchOffsetPersistence mUnderTest;

  @Before
  public void setUp() {
    mApplication = getApplicationContext();
    mShadowUserManager = Shadows.shadowOf(mApplication.getSystemService(UserManager.class));
    mShadowUserManager.setUserUnlocked(true);
  }

  @After
  public void tearDown() {
    if (mUnderTest != null && !mUnderTest.isDisposed()) {
      mUnderTest.dispose();
    }
  }

  private static void trainLetterA(TouchOffsetCalibrator calibrator, String profileKey) {
    calibrator.configureProfile(profileKey, 1000f, 400f, 18f, 75f);
    final KeyInfo keyA =
        new KeyInfo() {
          @Override
          public float getCenterX() {
            return 100f;
          }

          @Override
          public float getCenterY() {
            return 200f;
          }

          @Override
          public float getWidth() {
            return 100f;
          }

          @Override
          public int getCodePoint() {
            return 'a';
          }
        };
    for (int i = 0; i < 15; i++) {
      calibrator.recordTap(106f, 196f, keyA);
      Assert.assertTrue(calibrator.commitWord("a", "a", codePoint -> keyA));
    }
  }

  @Test
  public void testFlushAndRestoreAcrossCalibratorInstances() {
    final RxSharedPrefs prefs = new RxSharedPrefs(mApplication, file -> {});
    final BehaviorSubject<Boolean> enabled = BehaviorSubject.createDefault(true);
    final TouchOffsetStorage storage =
        new TouchOffsetStorage(mApplication, "persist_roundtrip.bin");

    final TouchOffsetCalibrator writerCalibrator = new TouchOffsetCalibrator();
    final TouchOffsetPersistence writer =
        new TouchOffsetPersistence(prefs, enabled, writerCalibrator, storage);
    TestRxSchedulers.drainAllTasks();
    Assert.assertTrue(writer.isActive());

    trainLetterA(writerCalibrator, "portrait:None");
    final float[] expectedOffset = new float[2];
    writerCalibrator.getOffset(100f, 200f, expectedOffset);
    Assert.assertTrue(expectedOffset[0] < -1f);

    writer.markDirty();
    writer.flush();
    Assert.assertFalse(writer.isDirty());
    TestRxSchedulers.drainAllTasks();
    writer.dispose();

    final TouchOffsetCalibrator readerCalibrator = new TouchOffsetCalibrator();
    readerCalibrator.configureProfile("portrait:None", 1000f, 400f, 18f, 75f);
    mUnderTest = new TouchOffsetPersistence(prefs, enabled, readerCalibrator, storage);
    TestRxSchedulers.drainAllTasks();

    final float[] restoredOffset = new float[2];
    readerCalibrator.getOffset(100f, 200f, restoredOffset);
    Assert.assertEquals(expectedOffset[0], restoredOffset[0], 0.001f);
    Assert.assertEquals(expectedOffset[1], restoredOffset[1], 0.001f);
  }

  @Test
  public void testDirtyFlagSkipsWriteWhenClean() {
    final RxSharedPrefs prefs = new RxSharedPrefs(mApplication, file -> {});
    final BehaviorSubject<Boolean> enabled = BehaviorSubject.createDefault(true);
    final TouchOffsetStorage spyStorage =
        Mockito.spy(new TouchOffsetStorage(mApplication, "dirty_skip.bin"));
    final TouchOffsetCalibrator calibrator = new TouchOffsetCalibrator();

    mUnderTest = new TouchOffsetPersistence(prefs, enabled, calibrator, spyStorage);
    TestRxSchedulers.drainAllTasks();
    Mockito.verify(spyStorage, Mockito.times(1)).load();

    // Flush when clean must not queue background work or invoke save.
    mUnderTest.flush();
    Assert.assertFalse(TestRxSchedulers.backgroundHasQueuedJobs());
    Mockito.verify(spyStorage, Mockito.never()).save(Mockito.anyMap(), Mockito.anyLong());

    // After marking dirty, flush writes once and clears dirty flag.
    trainLetterA(calibrator, "portrait:None");
    mUnderTest.markDirty();
    mUnderTest.flush();
    TestRxSchedulers.drainAllTasks();
    Mockito.verify(spyStorage, Mockito.times(1)).save(Mockito.anyMap(), Mockito.anyLong());

    // Subsequent flush without changes does nothing.
    mUnderTest.flush();
    Assert.assertFalse(TestRxSchedulers.backgroundHasQueuedJobs());
    Mockito.verify(spyStorage, Mockito.times(1)).save(Mockito.anyMap(), Mockito.anyLong());
  }

  @Test
  public void testDirectBootLockedSkipsCeAccessAndLoadsOnUnlock() {
    final TouchOffsetStorage seedStorage = new TouchOffsetStorage(mApplication, "direct_boot.bin");
    final TouchOffsetCalibrator seedCalibrator = new TouchOffsetCalibrator();
    trainLetterA(seedCalibrator, "portrait:None");
    seedStorage.save(
        Collections.singletonMap("portrait:None", seedCalibrator.exportProfile("portrait:None")));

    mShadowUserManager.setUserUnlocked(false);
    final AtomicInteger filesDirCalls = new AtomicInteger(0);
    final Context trackingContext =
        new ContextWrapper(mApplication) {
          @Override
          public Context getApplicationContext() {
            return this;
          }

          @Override
          public File getFilesDir() {
            filesDirCalls.incrementAndGet();
            return super.getFilesDir();
          }
        };

    final RxSharedPrefs prefs = new RxSharedPrefs(mApplication, file -> {});
    final BehaviorSubject<Boolean> enabled = BehaviorSubject.createDefault(true);
    final TouchOffsetStorage storage = new TouchOffsetStorage(trackingContext, "direct_boot.bin");
    final TouchOffsetCalibrator calibrator = new TouchOffsetCalibrator();
    calibrator.configureProfile("portrait:None", 1000f, 400f, 18f, 75f);

    mUnderTest = new TouchOffsetPersistence(prefs, enabled, calibrator, storage);
    TestRxSchedulers.drainAllTasks();

    Assert.assertFalse(mUnderTest.isActive());
    Assert.assertEquals(0, filesDirCalls.get());

    // Marking dirty / flushing / resetting while locked must not queue CE writes or access files.
    mUnderTest.markDirty();
    Assert.assertFalse(mUnderTest.isDirty());
    mUnderTest.flush();
    mUnderTest.reset();
    TouchOffsetPersistence.resetPersistedProfiles(prefs, storage).blockingAwait();
    Assert.assertFalse(TestRxSchedulers.backgroundHasQueuedJobs());
    Assert.assertEquals(0, filesDirCalls.get());

    // Unlock user and verify stored profiles load automatically.
    mShadowUserManager.setUserUnlocked(true);
    Shadows.shadowOf(mApplication).getRegisteredReceivers().stream()
        .filter(w -> w.intentFilter.hasAction(Intent.ACTION_USER_UNLOCKED))
        .forEach(
            w ->
                w.broadcastReceiver.onReceive(
                    mApplication, new Intent(Intent.ACTION_USER_UNLOCKED)));
    TestRxSchedulers.drainAllTasks();

    Assert.assertTrue(mUnderTest.isActive());
    Assert.assertTrue(filesDirCalls.get() > 0);
    final float[] offset = new float[2];
    calibrator.getOffset(100f, 200f, offset);
    Assert.assertTrue(offset[0] < -1f);
  }

  @Test
  public void testAsyncLoadDoesNotOverwriteNewerInMemoryLearning() {
    final RxSharedPrefs prefs = new RxSharedPrefs(mApplication, file -> {});
    final TouchOffsetStorage storage = new TouchOffsetStorage(mApplication, "no_overwrite.bin");

    // Seed disk with positive-drifting offsets for portrait and landscape.
    final TouchOffsetCalibrator diskSeed = new TouchOffsetCalibrator();
    diskSeed.configureProfile("portrait", 1000f, 400f, 18f, 75f);
    final KeyInfo keyA =
        new KeyInfo() {
          @Override
          public float getCenterX() {
            return 100f;
          }

          @Override
          public float getCenterY() {
            return 200f;
          }

          @Override
          public float getWidth() {
            return 100f;
          }

          @Override
          public int getCodePoint() {
            return 'a';
          }
        };
    for (int i = 0; i < 15; i++) {
      diskSeed.recordTap(94f, 200f, keyA); // error +6 -> positive X offset on disk
      Assert.assertTrue(diskSeed.commitWord("a", "a", codePoint -> keyA));
    }
    trainLetterA(diskSeed, "landscape"); // negative X offset for landscape
    storage.save(
        java.util.Map.of(
            "portrait", diskSeed.exportProfile("portrait"),
            "landscape", diskSeed.exportProfile("landscape")));

    final BehaviorSubject<Boolean> enabled = BehaviorSubject.createDefault(true);
    final TouchOffsetCalibrator liveCalibrator = new TouchOffsetCalibrator();
    mUnderTest = new TouchOffsetPersistence(prefs, enabled, liveCalibrator, storage);

    // Before background load finishes, user learns negative X offset for portrait in memory.
    trainLetterA(liveCalibrator, "portrait");
    mUnderTest.markDirty();
    final float[] inMemoryPortrait = new float[2];
    liveCalibrator.getOffset(100f, 200f, inMemoryPortrait);
    Assert.assertTrue(inMemoryPortrait[0] < -1f);

    // Now finish background load.
    TestRxSchedulers.drainAllTasks();

    // Portrait kept newer in-memory learning; landscape restored from disk.
    final float[] afterLoadPortrait = new float[2];
    liveCalibrator.getOffset(100f, 200f, afterLoadPortrait);
    Assert.assertEquals(inMemoryPortrait[0], afterLoadPortrait[0], 0.001f);

    liveCalibrator.configureProfile("landscape", 1000f, 400f, 18f, 75f);
    final float[] restoredLandscape = new float[2];
    liveCalibrator.getOffset(100f, 200f, restoredLandscape);
    Assert.assertTrue(restoredLandscape[0] < -1f);
  }

  @Test
  public void testResetDeletesPersistedFileAndPropagatesToActiveCalibrators() {
    final RxSharedPrefs prefs = new RxSharedPrefs(mApplication, file -> {});
    final BehaviorSubject<Boolean> enabled = BehaviorSubject.createDefault(true);
    final TouchOffsetStorage storage = new TouchOffsetStorage(mApplication, "reset_test.bin");
    final TouchOffsetCalibrator calibrator = new TouchOffsetCalibrator();

    mUnderTest = new TouchOffsetPersistence(prefs, enabled, calibrator, storage);
    TestRxSchedulers.drainAllTasks();

    trainLetterA(calibrator, "portrait:None");
    mUnderTest.markDirty();
    mUnderTest.flush();
    TestRxSchedulers.drainAllTasks();

    final File file = new File(mApplication.getFilesDir(), "reset_test.bin");
    Assert.assertTrue(file.isFile());

    // Learn more in memory (dirty) then trigger reset from Settings helper.
    trainLetterA(calibrator, "portrait:None");
    mUnderTest.markDirty();
    Assert.assertTrue(mUnderTest.isDirty());

    TouchOffsetPersistence.resetPersistedProfiles(prefs, storage)
        .subscribe(() -> {}, throwable -> Assert.fail(throwable.getMessage()));
    TestRxSchedulers.drainAllTasks();

    Assert.assertFalse(file.exists());
    Assert.assertFalse(mUnderTest.isDirty());
    final float[] offsetAfterReset = new float[2];
    calibrator.getOffset(100f, 200f, offsetAfterReset);
    Assert.assertEquals(0f, offsetAfterReset[0], 0f);
    Assert.assertEquals(0f, offsetAfterReset[1], 0f);
  }

  @Test
  public void testEarlyFlushBeforeInitialLoadCompletesPreservesDiskProfiles() {
    final RxSharedPrefs prefs = new RxSharedPrefs(mApplication, file -> {});
    final TouchOffsetStorage storage =
        new TouchOffsetStorage(mApplication, "early_flush_preserve.bin");

    final TouchOffsetCalibrator seedCalibrator = new TouchOffsetCalibrator();
    trainLetterA(seedCalibrator, "landscape");
    trainLetterA(seedCalibrator, "split");
    final float[] expectedLandscape = seedCalibrator.exportProfile("landscape");
    final float[] expectedSplit = seedCalibrator.exportProfile("split");
    storage.save(
        Map.of(
            "landscape", expectedLandscape,
            "split", expectedSplit));

    final BehaviorSubject<Boolean> enabled = BehaviorSubject.createDefault(true);
    final TouchOffsetCalibrator liveCalibrator = new TouchOffsetCalibrator();
    mUnderTest = new TouchOffsetPersistence(prefs, enabled, liveCalibrator, storage);

    // Train and flush portrait before background load finishes.
    trainLetterA(liveCalibrator, "portrait");
    final float[] expectedPortrait = liveCalibrator.exportProfile("portrait");
    mUnderTest.markDirty();
    mUnderTest.flush();
    Assert.assertTrue(mUnderTest.isDirty());

    TestRxSchedulers.drainAllTasks();

    Assert.assertFalse(mUnderTest.isDirty());
    final Map<String, float[]> persisted = storage.load();
    Assert.assertArrayEquals(expectedLandscape, persisted.get("landscape"), 0f);
    Assert.assertArrayEquals(expectedSplit, persisted.get("split"), 0f);
    Assert.assertArrayEquals(expectedPortrait, persisted.get("portrait"), 0f);

    Assert.assertArrayEquals(expectedLandscape, liveCalibrator.exportProfile("landscape"), 0f);
    Assert.assertArrayEquals(expectedSplit, liveCalibrator.exportProfile("split"), 0f);
  }

  @Test
  public void testEarlyFlushFollowedByDisposeBeforeInitialLoadPreservesDiskProfiles() {
    final RxSharedPrefs prefs = new RxSharedPrefs(mApplication, file -> {});
    final TouchOffsetStorage storage =
        new TouchOffsetStorage(mApplication, "early_flush_dispose.bin");

    final TouchOffsetCalibrator seedCalibrator = new TouchOffsetCalibrator();
    trainLetterA(seedCalibrator, "landscape");
    final float[] expectedLandscape = seedCalibrator.exportProfile("landscape");
    storage.save(Collections.singletonMap("landscape", expectedLandscape));

    final BehaviorSubject<Boolean> enabled = BehaviorSubject.createDefault(true);
    final TouchOffsetCalibrator liveCalibrator = new TouchOffsetCalibrator();
    mUnderTest = new TouchOffsetPersistence(prefs, enabled, liveCalibrator, storage);

    // Train, flush, and dispose before background load completes.
    trainLetterA(liveCalibrator, "portrait");
    final float[] expectedPortrait = liveCalibrator.exportProfile("portrait");
    mUnderTest.markDirty();
    mUnderTest.flush();
    mUnderTest.dispose();

    TestRxSchedulers.drainAllTasks();

    final Map<String, float[]> persisted = storage.load();
    Assert.assertArrayEquals(expectedLandscape, persisted.get("landscape"), 0f);
    Assert.assertArrayEquals(expectedPortrait, persisted.get("portrait"), 0f);
  }

  @Test
  public void testStaleFlushCannotResurrectProfilesAfterReset() {
    final RxSharedPrefs prefs = new RxSharedPrefs(mApplication, file -> {});
    final BehaviorSubject<Boolean> enabled = BehaviorSubject.createDefault(true);
    final AtomicReference<Runnable> deferredSave = new AtomicReference<>();
    final TouchOffsetStorage deferringStorage =
        new TouchOffsetStorage(mApplication, "stale_flush_after_reset.bin") {
          @Override
          void save(Map<String, float[]> profiles, long expectedEpoch) {
            if (deferredSave.get() == null) {
              deferredSave.set(() -> super.save(profiles, expectedEpoch));
            } else {
              super.save(profiles, expectedEpoch);
            }
          }
        };
    final TouchOffsetCalibrator calibrator = new TouchOffsetCalibrator();
    mUnderTest = new TouchOffsetPersistence(prefs, enabled, calibrator, deferringStorage);
    TestRxSchedulers.drainAllTasks();

    // Flush queues a save whose execution is delayed behind a subsequent reset delete.
    trainLetterA(calibrator, "portrait:None");
    mUnderTest.markDirty();
    mUnderTest.flush();
    TestRxSchedulers.drainAllTasks();
    Assert.assertNotNull(deferredSave.get());

    final TouchOffsetStorage resetStorage =
        new TouchOffsetStorage(mApplication, "stale_flush_after_reset.bin");
    TouchOffsetPersistence.resetPersistedProfiles(prefs, resetStorage)
        .subscribe(() -> {}, throwable -> Assert.fail(throwable.getMessage()));
    TestRxSchedulers.drainAllTasks();

    // Now execute the stale in-flight save after delete finished.
    deferredSave.get().run();

    final File file = new File(mApplication.getFilesDir(), "stale_flush_after_reset.bin");
    Assert.assertFalse(file.exists());
    Assert.assertTrue(resetStorage.load().isEmpty());
  }

  @Test
  public void testLoadPersistedProfilesRespectsUnlockStateAndLoadsAsync() {
    final TouchOffsetStorage seedStorage =
        new TouchOffsetStorage(mApplication, "load_profiles_test.bin");
    final TouchOffsetCalibrator seedCalibrator = new TouchOffsetCalibrator();
    trainLetterA(seedCalibrator, "portrait:None");
    final float[] expectedState = seedCalibrator.exportProfile("portrait:None");
    seedStorage.save(Collections.singletonMap("portrait:None", expectedState));

    mShadowUserManager.setUserUnlocked(false);
    final AtomicInteger filesDirCalls = new AtomicInteger(0);
    final Context trackingContext =
        new ContextWrapper(mApplication) {
          @Override
          public Context getApplicationContext() {
            return this;
          }

          @Override
          public File getFilesDir() {
            filesDirCalls.incrementAndGet();
            return super.getFilesDir();
          }
        };
    final RxSharedPrefs lockedPrefs = new RxSharedPrefs(mApplication, file -> {});
    final TouchOffsetStorage lockedStorage =
        new TouchOffsetStorage(trackingContext, "load_profiles_test.bin");

    final Map<String, float[]> lockedResult =
        TouchOffsetPersistence.loadPersistedProfiles(lockedPrefs, lockedStorage).blockingGet();
    Assert.assertTrue(lockedResult.isEmpty());
    Assert.assertEquals(0, filesDirCalls.get());

    mShadowUserManager.setUserUnlocked(true);
    final RxSharedPrefs unlockedPrefs = new RxSharedPrefs(mApplication, file -> {});
    final AtomicReference<Map<String, float[]>> loadedRef = new AtomicReference<>();
    TouchOffsetPersistence.loadPersistedProfiles(unlockedPrefs, seedStorage)
        .subscribe(loadedRef::set, throwable -> Assert.fail(throwable.getMessage()));
    TestRxSchedulers.drainAllTasks();

    Assert.assertNotNull(loadedRef.get());
    Assert.assertEquals(Collections.singleton("portrait:None"), loadedRef.get().keySet());
    Assert.assertArrayEquals(expectedState, loadedRef.get().get("portrait:None"), 0f);
  }

  @Test
  public void testResetPersistedProfileWhenLockedIsNoOp() {
    final TouchOffsetStorage seedStorage =
        new TouchOffsetStorage(mApplication, "reset_single_locked.bin");
    final TouchOffsetCalibrator seedCalibrator = new TouchOffsetCalibrator();
    trainLetterA(seedCalibrator, "portrait:None");
    final float[] expectedState = seedCalibrator.exportProfile("portrait:None");
    seedStorage.save(Collections.singletonMap("portrait:None", expectedState));

    mShadowUserManager.setUserUnlocked(false);
    final RxSharedPrefs prefs = new RxSharedPrefs(mApplication, file -> {});
    TouchOffsetPersistence.resetPersistedProfile(prefs, seedStorage, "portrait:None")
        .blockingAwait();
    Assert.assertFalse(TestRxSchedulers.backgroundHasQueuedJobs());

    mShadowUserManager.setUserUnlocked(true);
    Assert.assertArrayEquals(expectedState, seedStorage.load().get("portrait:None"), 0f);
  }

  @Test
  public void testResetPersistedProfileRemovesOnlyTargetAndActiveImeReloadsRemaining() {
    final RxSharedPrefs prefs = new RxSharedPrefs(mApplication, file -> {});
    final BehaviorSubject<Boolean> enabled = BehaviorSubject.createDefault(true);
    final TouchOffsetStorage storage =
        new TouchOffsetStorage(mApplication, "reset_single_active_ime.bin");
    final TouchOffsetCalibrator calibrator = new TouchOffsetCalibrator();

    mUnderTest = new TouchOffsetPersistence(prefs, enabled, calibrator, storage);
    TestRxSchedulers.drainAllTasks();

    trainLetterA(calibrator, "portrait:None");
    trainLetterA(calibrator, "landscape:Split");
    final float[] expectedLandscape = calibrator.exportProfile("landscape:Split");
    mUnderTest.markDirty();
    mUnderTest.flush();
    TestRxSchedulers.drainAllTasks();

    TouchOffsetPersistence.resetPersistedProfile(prefs, storage, "portrait:None")
        .subscribe(() -> {}, throwable -> Assert.fail(throwable.getMessage()));
    TestRxSchedulers.drainAllTasks();

    // Disk retains landscape:Split and drops portrait:None.
    final Map<String, float[]> persisted = storage.load();
    Assert.assertEquals(Collections.singleton("landscape:Split"), persisted.keySet());
    Assert.assertArrayEquals(expectedLandscape, persisted.get("landscape:Split"), 0f);

    // Active IME cleared portrait:None and reloaded landscape:Split.
    calibrator.configureProfile("portrait:None", 1000f, 400f, 18f, 75f);
    final float[] portraitOffset = new float[2];
    calibrator.getOffset(100f, 200f, portraitOffset);
    Assert.assertEquals(0f, portraitOffset[0], 0f);
    Assert.assertEquals(0f, portraitOffset[1], 0f);

    calibrator.configureProfile("landscape:Split", 1000f, 400f, 18f, 75f);
    final float[] landscapeOffset = new float[2];
    calibrator.getOffset(100f, 200f, landscapeOffset);
    Assert.assertTrue(landscapeOffset[0] < -1f);

    // Removing the last remaining profile deletes the file and clears everything in active IME.
    TouchOffsetPersistence.resetPersistedProfile(prefs, storage, "landscape:Split")
        .subscribe(() -> {}, throwable -> Assert.fail(throwable.getMessage()));
    TestRxSchedulers.drainAllTasks();

    final File file = new File(mApplication.getFilesDir(), "reset_single_active_ime.bin");
    Assert.assertFalse(file.exists());
    Assert.assertTrue(storage.load().isEmpty());
    calibrator.getOffset(100f, 200f, landscapeOffset);
    Assert.assertEquals(0f, landscapeOffset[0], 0f);
    Assert.assertEquals(0f, landscapeOffset[1], 0f);
  }
}
