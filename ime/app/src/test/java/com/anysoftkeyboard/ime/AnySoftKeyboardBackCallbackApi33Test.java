/*
 * Copyright (c) 2026 Menny Even-Danan
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.anysoftkeyboard.ime;

import android.app.Dialog;
import android.os.Build;
import android.view.Window;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.menny.android.anysoftkeyboard.SoftKeyboard;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.robolectric.annotation.Config;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class AnySoftKeyboardBackCallbackApi33Test {

  private static class TestableKeyboard extends SoftKeyboard {
    private Dialog mDialog;
    private final AtomicInteger mHandleCloseRequestCalls = new AtomicInteger(0);

    @Override
    public Dialog getWindow() {
      return mDialog;
    }

    @Override
    protected boolean handleCloseRequest() {
      mHandleCloseRequestCalls.incrementAndGet();
      return true;
    }
  }

  @Test
  @Config(sdk = Build.VERSION_CODES.TIRAMISU)
  public void testBackCallbackRegistersAndUnregistersWithDialogStateOnApi33() {
    final Window window = Mockito.mock(Window.class);
    final OnBackInvokedDispatcher dispatcher = Mockito.mock(OnBackInvokedDispatcher.class);
    Mockito.doReturn(dispatcher).when(window).getOnBackInvokedDispatcher();

    final Dialog dialog = Mockito.mock(Dialog.class);
    Mockito.doReturn(window).when(dialog).getWindow();

    final TestableKeyboard ime = new TestableKeyboard();
    ime.mDialog = dialog;

    // Nothing to close -> should not register a callback (native OS handles main-keyboard back)
    ime.updateBackCallbackState();
    Mockito.verify(dispatcher, Mockito.never())
        .registerOnBackInvokedCallback(Mockito.anyInt(), Mockito.any());
    Mockito.verify(dispatcher, Mockito.never()).unregisterOnBackInvokedCallback(Mockito.any());

    // Dialog opens -> registers callback once
    ime.onDialogStateChanged(true);
    final ArgumentCaptor<OnBackInvokedCallback> callbackCaptor =
        ArgumentCaptor.forClass(OnBackInvokedCallback.class);
    Mockito.verify(dispatcher, Mockito.times(1))
        .registerOnBackInvokedCallback(
            Mockito.eq(OnBackInvokedDispatcher.PRIORITY_DEFAULT), callbackCaptor.capture());

    // Updating again while already registered is idempotent
    ime.updateBackCallbackState();
    Mockito.verify(dispatcher, Mockito.times(1))
        .registerOnBackInvokedCallback(Mockito.anyInt(), Mockito.any());

    // Invoking the registered callback delegates to handleCloseRequest()
    final OnBackInvokedCallback callback = callbackCaptor.getValue();
    Assert.assertNotNull(callback);
    callback.onBackInvoked();
    Assert.assertEquals(1, ime.mHandleCloseRequestCalls.get());

    // Dialog closes -> unregisters the exact callback
    ime.onDialogStateChanged(false);
    Mockito.verify(dispatcher, Mockito.times(1))
        .unregisterOnBackInvokedCallback(Mockito.eq(callback));

    // Updating again while already unregistered is a no-op
    ime.updateBackCallbackState();
    Mockito.verify(dispatcher, Mockito.times(1)).unregisterOnBackInvokedCallback(Mockito.any());
  }
}
