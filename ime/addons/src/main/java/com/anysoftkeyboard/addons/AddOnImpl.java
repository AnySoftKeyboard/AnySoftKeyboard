/*
 * Copyright (c) 2013 Menny Even-Danan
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

package com.anysoftkeyboard.addons;

import android.content.Context;
import android.content.pm.PackageManager.NameNotFoundException;
import android.content.res.Configuration;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.SparseIntArray;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.collection.SparseArrayCompat;
import com.anysoftkeyboard.base.utils.Logger;
import java.lang.ref.WeakReference;
import java.util.Arrays;
import java.util.Locale;

public abstract class AddOnImpl implements AddOn {

  private static final String TAG = "ASKAddOnImpl";
  private final String mId;
  private final String mName;
  private final CharSequence mDescription;
  private final String mPackageName;
  private final boolean mIsLocalAddOn;
  @NonNull private final Context mBaseAskAppContext;
  private Context mAskAppContext;
  private WeakReference<Context> mPackageContext;
  private final int mSortIndex;
  private final AddOnResourceMapping mAddOnResourceMapping;
  private final boolean mHiddenAddOn;
  private final int mApiVersion;

  protected AddOnImpl(
      Context askContext,
      Context packageContext,
      int apiVersion,
      CharSequence id,
      CharSequence name,
      CharSequence description,
      boolean hidden,
      int sortIndex) {
    mId = id.toString();
    mBaseAskAppContext = askContext;
    mAskAppContext = askContext;
    mApiVersion = apiVersion;
    mName = name.toString();
    mDescription = description;
    mPackageName = packageContext.getPackageName();
    mSortIndex = sortIndex;
    mIsLocalAddOn = askContext.getPackageName().equals(packageContext.getPackageName());
    mPackageContext = new WeakReference<>(packageContext);
    if (mIsLocalAddOn) {
      mAddOnResourceMapping = new AddOnResourceMappingLocalImpl(apiVersion);
    } else {
      mAddOnResourceMapping = new AddOnResourceMappingImpl(this);
    }
    mHiddenAddOn = hidden;
  }

  @Override
  public final String getId() {
    return mId;
  }

  @Override
  public final CharSequence getDescription() {
    return mDescription;
  }

  @Override
  public String getPackageName() {
    return mPackageName;
  }

  @Override
  public int getApiVersion() {
    return mApiVersion;
  }

  @Nullable
  @Override
  public final Context getPackageContext() {
    if (mIsLocalAddOn) return mAskAppContext;

    Context c = mPackageContext.get();
    if (c == null) {
      try {
        c =
            mBaseAskAppContext
                .createPackageContext(mPackageName, Context.CONTEXT_IGNORE_SECURITY)
                .createConfigurationContext(mAskAppContext.getResources().getConfiguration());
        mPackageContext = new WeakReference<>(c);
      } catch (NameNotFoundException e) {
        Logger.w(TAG, "Failed to find package %s!", mPackageName);
        Logger.w(TAG, "Failed to find package! ", e);
      }
    }
    return c;
  }

  /**
   * Returns the host AnySoftKeyboard application context. Distinct from {@link
   * #getPackageContext()} for separately-installed addons: package-context returns the addon APK's
   * own context (used for resource lookup), while the ask-context is always the host app's context
   * (used for user preferences, file directories, etc.).
   */
  @NonNull
  protected final Context getAskContext() {
    return mAskAppContext;
  }

  @Override
  public final int getSortIndex() {
    return mSortIndex;
  }

  @Override
  public String getName() {
    return mName;
  }

  @Override
  public int hashCode() {
    return getId().hashCode();
  }

  @Override
  public boolean equals(Object o) {
    return o instanceof AddOn
        && TextUtils.equals(((AddOn) o).getId(), getId())
        && ((AddOn) o).getApiVersion() == getApiVersion();
  }

  @NonNull
  @Override
  public AddOnResourceMapping getResourceMapping() {
    return mAddOnResourceMapping;
  }

  /**
   * Returns true if {@code configuration} has usable screen bounds and density (treating Android's
   * {@code *_UNDEFINED} sentinel values as valid partial overrides while rejecting degenerate
   * teardown bounds such as {@code 1x1}).
   */
  public static boolean isValidConfiguration(@Nullable Configuration configuration) {
    if (configuration == null) {
      return false;
    }
    if (configuration.screenWidthDp != Configuration.SCREEN_WIDTH_DP_UNDEFINED
        && configuration.screenWidthDp <= 1) {
      return false;
    }
    if (configuration.screenHeightDp != Configuration.SCREEN_HEIGHT_DP_UNDEFINED
        && configuration.screenHeightDp <= 1) {
      return false;
    }
    if (configuration.smallestScreenWidthDp != Configuration.SMALLEST_SCREEN_WIDTH_DP_UNDEFINED
        && configuration.smallestScreenWidthDp <= 1) {
      return false;
    }
    if (configuration.densityDpi != Configuration.DENSITY_DPI_UNDEFINED
        && configuration.densityDpi <= 0) {
      return false;
    }
    return true;
  }

  /** Returns true if {@code displayMetrics} has non-degenerate pixel dimensions and density. */
  public static boolean isValidDisplayMetrics(@Nullable DisplayMetrics displayMetrics) {
    if (displayMetrics == null) {
      return false;
    }
    return displayMetrics.widthPixels > 1
        && displayMetrics.heightPixels > 1
        && displayMetrics.density > 0f
        && displayMetrics.densityDpi > 0;
  }

  public void resetConfiguration() {
    mAskAppContext = mBaseAskAppContext;
    mPackageContext.clear();
  }

  public void setNewConfiguration(@NonNull Configuration newConfiguration) {
    if (!isValidConfiguration(newConfiguration)) {
      Logger.w(
          TAG,
          "Ignoring degenerate configuration for addon %s: w=%d h=%d sw=%d dpi=%d",
          mId,
          newConfiguration.screenWidthDp,
          newConfiguration.screenHeightDp,
          newConfiguration.smallestScreenWidthDp,
          newConfiguration.densityDpi);
      return;
    }
    final Configuration baseConfig = mBaseAskAppContext.getResources().getConfiguration();
    // Keep identity guard (newConfiguration != baseConfig) so callers/tests that mutate
    // baseContext's Configuration in place still produce an updated override context.
    if (newConfiguration != baseConfig && baseConfig.equals(newConfiguration)) {
      mAskAppContext = mBaseAskAppContext;
    } else if (mAskAppContext == mBaseAskAppContext
        || !mAskAppContext.getResources().getConfiguration().equals(newConfiguration)) {
      mAskAppContext = mBaseAskAppContext.createConfigurationContext(newConfiguration);
    }
    mPackageContext.clear();
  }

  private static class AddOnResourceMappingLocalImpl implements AddOnResourceMapping {
    private final int mLocalApiLevel;

    private AddOnResourceMappingLocalImpl(int apiLevel) {
      mLocalApiLevel = apiLevel;
    }

    @Override
    public int[] getRemoteStyleableArrayFromLocal(int[] localStyleableArray) {
      // same thing
      return localStyleableArray;
    }

    @Override
    public int getApiVersion() {
      return mLocalApiLevel;
    }

    @Override
    public int getLocalAttrId(int remoteAttrId) {
      // same thing
      return remoteAttrId;
    }
  }

  private static class AddOnResourceMappingImpl implements AddOnResourceMapping {
    private final WeakReference<AddOnImpl> mAddOnWeakReference;
    // a mapping between the remote-id -> local-id
    private final SparseIntArray mAttributesMapping = new SparseIntArray();
    private final SparseArrayCompat<int[]> mStyleableArrayMapping = new SparseArrayCompat<>();
    private final int mApiVersion;

    private AddOnResourceMappingImpl(@NonNull AddOnImpl addOn) {
      mAddOnWeakReference = new WeakReference<>(addOn);
      mApiVersion = addOn.mApiVersion;
    }

    @Override
    public int[] getRemoteStyleableArrayFromLocal(int[] localStyleableArray) {
      int localStyleableId = Arrays.hashCode(localStyleableArray);
      int indexOfRemoteArray = mStyleableArrayMapping.indexOfKey(localStyleableId);
      if (indexOfRemoteArray >= 0) return mStyleableArrayMapping.valueAt(indexOfRemoteArray);
      AddOnImpl addOn = mAddOnWeakReference.get();
      if (addOn == null) return new int[0];
      Context remoteContext = addOn.getPackageContext();
      if (remoteContext == null) return new int[0];
      int[] remoteAttrIds =
          Support.createBackwardCompatibleStyleable(
              localStyleableArray, addOn.mAskAppContext, remoteContext, mAttributesMapping);
      mStyleableArrayMapping.put(localStyleableId, remoteAttrIds);
      return remoteAttrIds;
    }

    @Override
    public int getApiVersion() {
      return mApiVersion;
    }

    @Override
    public int getLocalAttrId(int remoteAttrId) {
      return mAttributesMapping.get(remoteAttrId, 0);
    }
  }

  /*package*/
  final boolean isHiddenAddon() {
    return mHiddenAddOn;
  }

  @Override
  public String toString() {
    return String.format(
        Locale.US,
        "%s '%s' from %s (id %s), API-%d",
        getClass().getName(),
        mName,
        mPackageName,
        mId,
        mApiVersion);
  }
}
