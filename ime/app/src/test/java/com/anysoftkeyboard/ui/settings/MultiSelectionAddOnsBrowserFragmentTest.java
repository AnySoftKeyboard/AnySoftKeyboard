package com.anysoftkeyboard.ui.settings;

import android.annotation.TargetApi;
import android.content.Context;
import android.os.Build;
import android.view.Menu;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;
import com.anysoftkeyboard.RobolectricFragmentTestCase;
import com.menny.android.anysoftkeyboard.InputMethodManagerShadow;
import com.menny.android.anysoftkeyboard.R;
import com.menny.android.anysoftkeyboard.SoftKeyboard;
import org.junit.Assert;
import org.junit.Test;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.util.ReflectionHelpers;

@TargetApi(Build.VERSION_CODES.JELLY_BEAN)
public class MultiSelectionAddOnsBrowserFragmentTest
    extends RobolectricFragmentTestCase<KeyboardAddOnBrowserFragment> {
  @Override
  protected int getStartFragmentNavigationId() {
    return R.id.keyboardAddOnBrowserFragment;
  }

  @Test
  public void testNoDemoKeyboardViewAtRoot() {
    KeyboardAddOnBrowserFragment fragment = startFragment();
    View demoView = fragment.getView().findViewById(R.id.demo_keyboard_view);
    Assert.assertNull(demoView);
  }

  @Test
  @Config(qualifiers = "w480dp-h800dp-land-mdpi")
  public void testNoDemoKeyboardViewInLandscape() {
    Fragment fragment = startFragment();
    View demoView = fragment.getView().findViewById(R.id.demo_keyboard_view);
    Assert.assertNull(demoView);
  }

  @Test
  public void testNoListShadow() {
    Fragment fragment = startFragment();
    View foreground = fragment.getView().findViewById(R.id.list_foreground);
    Assert.assertNull(foreground);
  }

  @Test
  @Config(qualifiers = "w480dp-h800dp-land-mdpi")
  public void testNoListShadowInLandscape() {
    Fragment fragment = startFragment();
    View foreground = fragment.getView().findViewById(R.id.list_foreground);
    Assert.assertNull(foreground);
  }

  @Test
  public void testJustRecyclerRoot() {
    Fragment fragment = startFragment();
    View rootView = fragment.getView();
    Assert.assertNotNull(rootView);
    Assert.assertTrue(rootView instanceof RecyclerView);
  }

  @Test
  @Config(qualifiers = "w480dp-h800dp-land-mdpi")
  public void testJustRecyclerInLandscape() {
    Fragment fragment = startFragment();
    View rootView = fragment.getView();
    Assert.assertNotNull(rootView);
    Assert.assertTrue(rootView instanceof RecyclerView);
  }

  @Test
  public void testHasTweaksAndMarket() {
    KeyboardAddOnBrowserFragment fragment = startFragment();
    Assert.assertNotEquals(0, fragment.getMarketSearchTitle());
    Menu menu = Shadows.shadowOf(fragment.getActivity()).getOptionsMenu();
    Assert.assertNotNull(menu);
    Assert.assertNotNull(menu.findItem(R.id.tweaks_menu_option));
    Assert.assertFalse(menu.findItem(R.id.tweaks_menu_option).isVisible());

    Assert.assertNotNull(menu);
    Assert.assertNotNull(menu.findItem(R.id.add_on_market_search_menu_option));
    Assert.assertTrue(menu.findItem(R.id.add_on_market_search_menu_option).isVisible());
  }

  @Test
  @Config(sdk = Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
  public void testTogglingKeyboardReportsUpdatedSubtypesOnApi34() {
    KeyboardAddOnBrowserFragment fragment = startFragment();
    final Context appContext = fragment.requireContext().getApplicationContext();
    final InputMethodManager imm =
        (InputMethodManager) appContext.getSystemService(Context.INPUT_METHOD_SERVICE);
    final InputMethodManagerShadow immShadow = Shadow.extract(imm);
    final RecyclerView recyclerView = (RecyclerView) fragment.getView();
    Assert.assertNotNull(recyclerView);
    recyclerView.measure(
        View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
    recyclerView.layout(0, 0, 1080, 1920);
    final RecyclerView.ViewHolder secondItem = recyclerView.findViewHolderForAdapterPosition(1);
    Assert.assertNotNull(secondItem);

    secondItem.itemView.performClick();

    final String expectedImeId = SoftKeyboard.getInputMethodId(appContext);
    Assert.assertEquals(expectedImeId, immShadow.getLastAdditionalSubtypesImeId());
    Assert.assertNotNull(immShadow.getLastAdditionalSubtypes());
    Assert.assertEquals(2, immShadow.getLastAdditionalSubtypes().length);
    Assert.assertEquals(expectedImeId, immShadow.getLastExplicitlyEnabledImeId());
    Assert.assertNotNull(immShadow.getLastExplicitlyEnabledSubtypeHashCodes());
    Assert.assertEquals(2, immShadow.getLastExplicitlyEnabledSubtypeHashCodes().length);
  }

  @Test
  @Config(sdk = Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
  public void testDragReorderReportsSubtypesOnceWhenDragEndsOnApi34() {
    KeyboardAddOnBrowserFragment fragment = startFragment();
    final Context appContext = fragment.requireContext().getApplicationContext();

    final RecyclerView recyclerView = (RecyclerView) fragment.getView();
    Assert.assertNotNull(recyclerView);
    recyclerView.measure(
        View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
    recyclerView.layout(0, 0, 1080, 1920);
    final RecyclerView.ViewHolder firstItem = recyclerView.findViewHolderForAdapterPosition(0);
    final RecyclerView.ViewHolder secondItem = recyclerView.findViewHolderForAdapterPosition(1);
    Assert.assertNotNull(firstItem);
    Assert.assertNotNull(secondItem);

    final ItemTouchHelper itemTouchHelper =
        ReflectionHelpers.getField(fragment, "mRecyclerViewItemTouchHelper");
    final ItemTouchHelper.SimpleCallback callback =
        ReflectionHelpers.getField(itemTouchHelper, "mCallback");

    final InputMethodManagerShadow immShadow =
        Shadow.extract(appContext.getSystemService(Context.INPUT_METHOD_SERVICE));
    Assert.assertNull(immShadow.getLastExplicitlyEnabledSubtypeHashCodes());

    // Multiple swaps during drag must not trigger subtype reporting mid-drag.
    Assert.assertTrue(callback.onMove(recyclerView, firstItem, secondItem));
    Assert.assertTrue(callback.onMove(recyclerView, secondItem, firstItem));
    Assert.assertNull(immShadow.getLastExplicitlyEnabledSubtypeHashCodes());

    // Dropping the dragged item calls clearView once and updates subtypes.
    callback.clearView(recyclerView, firstItem);
    Assert.assertEquals(
        SoftKeyboard.getInputMethodId(appContext), immShadow.getLastExplicitlyEnabledImeId());
    Assert.assertNotNull(immShadow.getLastExplicitlyEnabledSubtypeHashCodes());
    Assert.assertEquals(2, immShadow.getLastExplicitlyEnabledSubtypeHashCodes().length);
  }

  @Test
  @Config(sdk = Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
  public void testClearViewAfterFragmentDetachedDoesNotCrash() {
    KeyboardAddOnBrowserFragment fragment = startFragment();
    final Context appContext = fragment.requireContext().getApplicationContext();
    final RecyclerView recyclerView = (RecyclerView) fragment.getView();
    Assert.assertNotNull(recyclerView);
    recyclerView.measure(
        View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
    recyclerView.layout(0, 0, 1080, 1920);
    final RecyclerView.ViewHolder firstItem = recyclerView.findViewHolderForAdapterPosition(0);
    final RecyclerView.ViewHolder secondItem = recyclerView.findViewHolderForAdapterPosition(1);
    Assert.assertNotNull(firstItem);
    Assert.assertNotNull(secondItem);

    final ItemTouchHelper itemTouchHelper =
        ReflectionHelpers.getField(fragment, "mRecyclerViewItemTouchHelper");
    final ItemTouchHelper.SimpleCallback callback =
        ReflectionHelpers.getField(itemTouchHelper, "mCallback");

    Assert.assertTrue(callback.onMove(recyclerView, firstItem, secondItem));

    // Detach fragment before clearView fires at the end of RecoverAnimation.
    getActivityController().destroy();
    Assert.assertNull(fragment.getContext());

    final InputMethodManagerShadow immShadow =
        Shadow.extract(appContext.getSystemService(Context.INPUT_METHOD_SERVICE));
    callback.clearView(recyclerView, firstItem);
    Assert.assertNull(immShadow.getLastExplicitlyEnabledSubtypeHashCodes());
  }
}
