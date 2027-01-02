package com.anysoftkeyboard.rx;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import io.reactivex.Observable;

public final class RxBroadcastReceivers {
  private RxBroadcastReceivers() {}

  @NonNull
  public static Observable<Intent> fromIntentFilter(
      @NonNull Context context, @NonNull IntentFilter intentFilter) {
    return Observable.create(
        emitter -> {
          final BroadcastReceiver receiver =
              new BroadcastReceiver() {
                @Override
                public void onReceive(Context c, Intent intent) {
                  if (!emitter.isDisposed() && intent != null) {
                    emitter.onNext(intent);
                  }
                }
              };
          ContextCompat.registerReceiver(
              context, receiver, intentFilter, ContextCompat.RECEIVER_EXPORTED);
          emitter.setCancellable(() -> context.unregisterReceiver(receiver));
        });
  }
}
