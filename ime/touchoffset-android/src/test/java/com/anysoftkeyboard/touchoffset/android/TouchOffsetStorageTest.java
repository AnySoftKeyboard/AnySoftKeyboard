package com.anysoftkeyboard.touchoffset.android;

import static androidx.test.core.app.ApplicationProvider.getApplicationContext;

import android.app.Application;
import android.content.Context;
import android.content.ContextWrapper;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class TouchOffsetStorageTest {

  @Test
  public void testRoundTripSaveLoadAndDeleteViaAtomicFile() {
    final Application context = getApplicationContext();
    final TouchOffsetStorage storage = new TouchOffsetStorage(context, "test_profiles.bin");

    final Map<String, float[]> input = new LinkedHashMap<>();
    input.put("portrait:None", new float[] {1f, -2f, 3.5f});
    input.put("landscape:Split", new float[] {-0.5f, 0.25f});

    storage.save(input);
    final File persistedFile = new File(context.getFilesDir(), "test_profiles.bin");
    Assert.assertTrue(persistedFile.isFile());

    final Map<String, float[]> loaded = storage.load();
    Assert.assertEquals(input.keySet(), loaded.keySet());
    for (Map.Entry<String, float[]> entry : input.entrySet()) {
      Assert.assertArrayEquals(entry.getValue(), loaded.get(entry.getKey()), 0f);
    }

    storage.delete();
    Assert.assertFalse(persistedFile.exists());
    Assert.assertTrue(storage.load().isEmpty());
  }

  @Test
  public void testMissingFileReturnsEmptyMap() {
    final TouchOffsetStorage storage =
        new TouchOffsetStorage(getApplicationContext(), "does_not_exist.bin");
    Assert.assertTrue(storage.load().isEmpty());
  }

  @Test
  public void testCorruptFileRecoversWithEmptyMap() throws Exception {
    final Application context = getApplicationContext();
    final File corruptFile = new File(context.getFilesDir(), "corrupt_profiles.bin");
    try (FileOutputStream out = new FileOutputStream(corruptFile)) {
      out.write("corrupt binary payload".getBytes(StandardCharsets.UTF_8));
    }

    final TouchOffsetStorage storage = new TouchOffsetStorage(context, "corrupt_profiles.bin");
    final Map<String, float[]> loaded = storage.load();
    Assert.assertTrue(loaded.isEmpty());

    // Subsequent save recovers cleanly.
    storage.save(Collections.singletonMap("p1", new float[] {2.5f}));
    Assert.assertArrayEquals(new float[] {2.5f}, storage.load().get("p1"), 0f);
  }

  @Test
  public void testConstructorResolvesFilesDirLazily() {
    final AtomicInteger filesDirCalls = new AtomicInteger(0);
    final Application base = getApplicationContext();
    final Context trackingContext =
        new ContextWrapper(base) {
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

    final TouchOffsetStorage storage = new TouchOffsetStorage(trackingContext, "lazy_test.bin");
    Assert.assertEquals(0, filesDirCalls.get());

    storage.load();
    Assert.assertEquals(1, filesDirCalls.get());
  }

  @Test
  public void testStaleSaveCannotResurrectDeletedData() {
    final Application context = getApplicationContext();
    final TouchOffsetStorage storageA = new TouchOffsetStorage(context, "epoch_race.bin");
    final TouchOffsetStorage storageB = new TouchOffsetStorage(context, "epoch_race.bin");

    storageA.save(Collections.singletonMap("p1", new float[] {1f}));
    final long staleSaveEpoch = storageA.nextSaveEpoch();
    final long deleteEpoch = storageB.nextDeleteEpoch();

    storageB.delete(deleteEpoch);
    final File persistedFile = new File(context.getFilesDir(), "epoch_race.bin");
    Assert.assertFalse(persistedFile.exists());

    // Stale save captured before delete must not resurrect deleted profiles.
    storageA.save(Collections.singletonMap("p1", new float[] {2f}), staleSaveEpoch);
    Assert.assertFalse(persistedFile.exists());
    Assert.assertTrue(storageA.load().isEmpty());
  }

  @Test
  public void testOutOfOrderOlderDeleteDoesNotRemoveNewerSave() {
    final Application context = getApplicationContext();
    final TouchOffsetStorage storage = new TouchOffsetStorage(context, "epoch_newer_save.bin");

    final long deleteEpoch = storage.nextDeleteEpoch();
    final long newerSaveEpoch = storage.nextSaveEpoch();

    storage.save(Collections.singletonMap("p1", new float[] {3f}), newerSaveEpoch);
    storage.delete(deleteEpoch);

    Assert.assertArrayEquals(new float[] {3f}, storage.load().get("p1"), 0f);
  }

  @Test
  public void testRemoveProfilePreservesOthersAndDeletesFileWhenEmpty() {
    final Application context = getApplicationContext();
    final TouchOffsetStorage storage = new TouchOffsetStorage(context, "remove_profile.bin");
    final File persistedFile = new File(context.getFilesDir(), "remove_profile.bin");

    final Map<String, float[]> input = new LinkedHashMap<>();
    input.put("portrait:None", new float[] {1f, 2f});
    input.put("landscape:Split", new float[] {3f, 4f});
    storage.save(input);

    storage.removeProfile("portrait:None", storage.nextSaveEpoch());
    Assert.assertTrue(persistedFile.isFile());
    final Map<String, float[]> afterFirstRemove = storage.load();
    Assert.assertEquals(Collections.singleton("landscape:Split"), afterFirstRemove.keySet());
    Assert.assertArrayEquals(new float[] {3f, 4f}, afterFirstRemove.get("landscape:Split"), 0f);

    storage.removeProfile("landscape:Split", storage.nextSaveEpoch());
    Assert.assertFalse(persistedFile.exists());
    Assert.assertTrue(storage.load().isEmpty());
  }

  @Test
  public void testStaleSaveCannotResurrectRemovedProfile() {
    final Application context = getApplicationContext();
    final TouchOffsetStorage storage = new TouchOffsetStorage(context, "remove_epoch_race.bin");
    storage.save(Collections.singletonMap("portrait:None", new float[] {1f}));

    final long staleSaveEpoch = storage.nextSaveEpoch();
    final long removeEpoch = storage.nextSaveEpoch();

    storage.removeProfile("portrait:None", removeEpoch);
    storage.save(Collections.singletonMap("portrait:None", new float[] {9f}), staleSaveEpoch);

    Assert.assertTrue(storage.load().isEmpty());
  }
}
