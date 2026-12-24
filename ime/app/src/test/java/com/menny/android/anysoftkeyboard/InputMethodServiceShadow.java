package com.menny.android.anysoftkeyboard;

import android.inputmethodservice.InputMethodService;
import android.view.inputmethod.InputMethodSubtype;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.shadows.ShadowService;

@Implements(value = InputMethodService.class)
public class InputMethodServiceShadow extends ShadowService {
  private final List<SwitchCall> mSwitchCalls = new ArrayList<>();

  @Implementation
  protected void switchInputMethod(String id, InputMethodSubtype subtype) {
    mSwitchCalls.add(new SwitchCall(id, subtype));
  }

  @NonNull
  public List<SwitchCall> getSwitchInputMethodCalls() {
    return Collections.unmodifiableList(mSwitchCalls);
  }

  @Nullable
  public SwitchCall getLastSwitchInputMethodCall() {
    return mSwitchCalls.isEmpty() ? null : mSwitchCalls.get(mSwitchCalls.size() - 1);
  }

  public void clearSwitchInputMethodCalls() {
    mSwitchCalls.clear();
  }

  public static final class SwitchCall {
    public final String id;
    public final InputMethodSubtype subtype;

    SwitchCall(String id, InputMethodSubtype subtype) {
      this.id = id;
      this.subtype = subtype;
    }
  }
}
