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
    input.put("portrait:alphabet:mode_0:condense_None", new float[] {1f, -2f, 3.5f});
    input.put("landscape:alphabet:mode_0:condense_Split", new float[] {-0.5f, 0.25f});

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
}
