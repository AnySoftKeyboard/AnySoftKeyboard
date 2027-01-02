package com.anysoftkeyboard.rx;

import android.app.Application;
import android.content.Intent;
import android.content.IntentFilter;
import androidx.test.core.app.ApplicationProvider;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import io.reactivex.disposables.Disposable;
import java.util.ArrayList;
import java.util.List;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Shadows;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class RxBroadcastReceiversTest {

  private static final String TEST_ACTION = "com.anysoftkeyboard.rx.TEST_BROADCAST_ACTION";

  @Test
  public void testRegistersReceivesAndUnregistersOnDispose() {
    Application app = ApplicationProvider.getApplicationContext();
    IntentFilter filter = new IntentFilter(TEST_ACTION);
    List<String> receivedActions = new ArrayList<>();

    Assert.assertFalse(Shadows.shadowOf(app).hasReceiverForIntent(new Intent(TEST_ACTION)));

    Disposable disposable =
        RxBroadcastReceivers.fromIntentFilter(app, filter)
            .subscribe(intent -> receivedActions.add(intent.getAction()));

    Assert.assertTrue(Shadows.shadowOf(app).hasReceiverForIntent(new Intent(TEST_ACTION)));

    app.sendBroadcast(new Intent(TEST_ACTION));
    TestRxSchedulers.drainAllTasks();
    Assert.assertEquals(List.of(TEST_ACTION), receivedActions);

    disposable.dispose();
    Assert.assertFalse(Shadows.shadowOf(app).hasReceiverForIntent(new Intent(TEST_ACTION)));

    app.sendBroadcast(new Intent(TEST_ACTION));
    TestRxSchedulers.drainAllTasks();
    Assert.assertEquals(1, receivedActions.size());
  }

  @Test
  public void testDoesNotEmitUnmatchedActions() {
    Application app = ApplicationProvider.getApplicationContext();
    IntentFilter filter = new IntentFilter(TEST_ACTION);
    List<Intent> received = new ArrayList<>();

    Disposable disposable =
        RxBroadcastReceivers.fromIntentFilter(app, filter).subscribe(received::add);

    app.sendBroadcast(new Intent("com.anysoftkeyboard.rx.OTHER_ACTION"));
    TestRxSchedulers.drainAllTasks();
    Assert.assertTrue(received.isEmpty());

    disposable.dispose();
  }
}
