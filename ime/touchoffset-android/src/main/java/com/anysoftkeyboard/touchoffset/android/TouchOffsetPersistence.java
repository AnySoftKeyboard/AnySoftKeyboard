package com.anysoftkeyboard.touchoffset.android;

import android.content.Context;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import com.anysoftkeyboard.base.utils.Logger;
import com.anysoftkeyboard.prefs.RxSharedPrefs;
import com.anysoftkeyboard.rx.GenericOnError;
import com.anysoftkeyboard.rx.RxSchedulers;
import com.anysoftkeyboard.touchoffset.TouchOffsetCalibrator;
import com.f2prateek.rx.preferences2.Preference;
import io.reactivex.Completable;
import io.reactivex.Observable;
import io.reactivex.Single;
import io.reactivex.disposables.CompositeDisposable;
import io.reactivex.disposables.Disposable;
import io.reactivex.subjects.BehaviorSubject;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Coordinates Direct-Boot-aware loading, dirty-tracked flushing, and cross-component reset of
 * {@link TouchOffsetCalibrator} profiles.
 */
public class TouchOffsetPersistence implements Disposable {

  private static final String TAG = "ASK_TouchOffsetPersist";
  public static final String RESET_COUNTER_PREF_KEY = "settings_key_touch_offset_reset_version";

  @NonNull private final TouchOffsetCalibrator mCalibrator;
  @NonNull private final TouchOffsetStorage mStorage;
  @NonNull private final Preference<Integer> mResetCounterPref;

  @NonNull
  private final BehaviorSubject<Boolean> mActiveSubject = BehaviorSubject.createDefault(false);

  @NonNull private final CompositeDisposable mDisposables = new CompositeDisposable();

  private boolean mUnlocked;
  private boolean mActive;
  private boolean mDirty;
  private boolean mLoadPending;
  private boolean mPendingFlush;
  private boolean mDiskMergeCompleted;
  private int mLoadGeneration;

  public TouchOffsetPersistence(
      @NonNull Context context,
      @NonNull RxSharedPrefs prefs,
      @NonNull Preference<Boolean> enabledPref,
      @NonNull TouchOffsetCalibrator calibrator) {
    this(prefs, enabledPref.asObservable(), calibrator, new TouchOffsetStorage(context));
  }

  @VisibleForTesting
  TouchOffsetPersistence(
      @NonNull RxSharedPrefs prefs,
      @NonNull Observable<Boolean> enabledObservable,
      @NonNull TouchOffsetCalibrator calibrator,
      @NonNull TouchOffsetStorage storage) {
    mCalibrator = calibrator;
    mStorage = storage;
    mResetCounterPref =
        prefs.getInteger(RESET_COUNTER_PREF_KEY, R.integer.touch_offset_reset_counter_default);

    mDisposables.add(
        prefs
            .getIsUnlocked()
            .distinctUntilChanged()
            .subscribe(
                unlocked -> {
                  mUnlocked = unlocked;
                  if (!unlocked) {
                    mDirty = false;
                  }
                },
                GenericOnError.onError("TouchOffsetPersistence.isUnlocked")));

    mDisposables.add(
        Observable.combineLatest(
                enabledObservable.distinctUntilChanged(),
                prefs.getIsUnlocked(),
                (enabled, unlocked) -> enabled && unlocked)
            .distinctUntilChanged()
            .doOnNext(
                active -> {
                  mActive = active;
                  mLoadGeneration++;
                  mLoadPending = active;
                  Logger.d(
                      TAG,
                      "TouchOffset: persistence active=%s unlocked=%s gen=%d",
                      active,
                      mUnlocked,
                      mLoadGeneration);
                  mActiveSubject.onNext(active);
                })
            .switchMap(
                active -> {
                  if (!active) {
                    return Observable.empty();
                  }
                  final int expectedGeneration = mLoadGeneration;
                  return Single.fromCallable(mStorage::load)
                      .subscribeOn(RxSchedulers.background())
                      .observeOn(RxSchedulers.mainThread())
                      .filter(ignored -> mActive && mLoadGeneration == expectedGeneration)
                      .toObservable();
                })
            .subscribe(
                this::onProfilesLoaded, GenericOnError.onError("TouchOffsetPersistence.load")));

    mDisposables.add(
        prefs
            .getIsUnlocked()
            .distinctUntilChanged()
            .switchMap(
                unlocked ->
                    unlocked ? mResetCounterPref.asObservable().skip(1) : Observable.empty())
            .observeOn(RxSchedulers.mainThread())
            .subscribe(
                ignored -> onResetSignalReceived(),
                GenericOnError.onError("TouchOffsetPersistence.resetSignal")));
  }

  /** Emits {@code true} when touch-offset calibration is both enabled and user-unlocked. */
  @NonNull
  public Observable<Boolean> getIsActive() {
    return mActiveSubject.hide().distinctUntilChanged();
  }

  public boolean isActive() {
    return mActive;
  }

  public boolean isDirty() {
    return mDirty;
  }

  /** Marks learned offsets as modified so the next {@link #flush()} persists them to disk. */
  public void markDirty() {
    Logger.d(TAG, "TouchOffset: markDirty mActive=%s mUnlocked=%s", mActive, mUnlocked);
    if (mActive && mUnlocked) {
      mDirty = true;
    }
  }

  /**
   * Asynchronously writes modified profiles to disk when unlocked and dirty. Defers writing until
   * any pending initial load completes so unloaded profiles on disk are preserved.
   */
  public void flush() {
    if (!mUnlocked || !mDirty) {
      Logger.d(TAG, "TouchOffset: flush skipped mUnlocked=%s mDirty=%s", mUnlocked, mDirty);
      return;
    }
    if (mLoadPending) {
      mPendingFlush = true;
      Logger.d(TAG, "TouchOffset: flush deferred (load pending)");
      return;
    }
    mPendingFlush = false;
    final Map<String, float[]> snapshot = exportLearnedProfiles(mCalibrator);
    final long saveEpoch = mStorage.nextSaveEpoch();
    final boolean mergeWithDisk = !mDiskMergeCompleted;
    mDirty = false;
    Logger.d(
        TAG,
        "TouchOffset: flush scheduling save snapshotSize=%d merge=%s epoch=%d",
        snapshot.size(),
        mergeWithDisk,
        saveEpoch);
    final Disposable unused =
        Completable.fromAction(
                () -> {
                  if (mergeWithDisk) {
                    mStorage.mergeAndSave(snapshot, saveEpoch);
                  } else {
                    mStorage.save(snapshot, saveEpoch);
                  }
                })
            .subscribeOn(RxSchedulers.background())
            .subscribe(() -> {}, GenericOnError.onError("TouchOffsetPersistence.save"));
  }

  /**
   * Resets all in-memory profiles, notifies other active listeners, and deletes persisted profiles
   * on disk when unlocked.
   */
  public void reset() {
    if (!mUnlocked) {
      return;
    }
    final long deleteEpoch = mStorage.nextDeleteEpoch();
    onResetSignalReceived();
    mResetCounterPref.set(mResetCounterPref.get() + 1);
    final Disposable unused =
        Completable.fromAction(() -> mStorage.delete(deleteEpoch))
            .subscribeOn(RxSchedulers.background())
            .subscribe(() -> {}, GenericOnError.onError("TouchOffsetPersistence.delete"));
  }

  /**
   * Asynchronously loads all persisted touch-offset profiles when the device is unlocked, or
   * returns an empty map while locked.
   */
  @NonNull
  public static Single<Map<String, float[]>> loadPersistedProfiles(
      @NonNull Context context, @NonNull RxSharedPrefs prefs) {
    return loadPersistedProfiles(prefs, new TouchOffsetStorage(context));
  }

  @VisibleForTesting
  @NonNull
  static Single<Map<String, float[]>> loadPersistedProfiles(
      @NonNull RxSharedPrefs prefs, @NonNull TouchOffsetStorage storage) {
    return prefs
        .getIsUnlocked()
        .first(false)
        .flatMap(
            unlocked -> {
              Logger.d(TAG, "TouchOffset: loadPersistedProfiles unlocked=%s", unlocked);
              if (!unlocked) {
                return Single.just(Collections.emptyMap());
              }
              return Single.fromCallable(storage::load).subscribeOn(RxSchedulers.background());
            });
  }

  /**
   * Removes a single persisted touch-offset profile from disk (writing the remaining map or
   * deleting the file when empty) and broadcasts a reset signal to active calibrators when the
   * device is unlocked.
   */
  @NonNull
  public static Completable resetPersistedProfile(
      @NonNull Context context, @NonNull RxSharedPrefs prefs, @NonNull String profileKey) {
    return resetPersistedProfile(prefs, new TouchOffsetStorage(context), profileKey);
  }

  @VisibleForTesting
  @NonNull
  static Completable resetPersistedProfile(
      @NonNull RxSharedPrefs prefs,
      @NonNull TouchOffsetStorage storage,
      @NonNull String profileKey) {
    return prefs
        .getIsUnlocked()
        .first(false)
        .flatMapCompletable(
            unlocked -> {
              if (!unlocked) {
                return Completable.complete();
              }
              final long epoch = storage.nextSaveEpoch();
              return Completable.fromAction(
                      () -> {
                        storage.removeProfile(profileKey, epoch);
                        final Preference<Integer> resetCounterPref =
                            prefs.getInteger(
                                RESET_COUNTER_PREF_KEY,
                                R.integer.touch_offset_reset_counter_default);
                        resetCounterPref.set(resetCounterPref.get() + 1);
                      })
                  .subscribeOn(RxSchedulers.background());
            });
  }

  /**
   * Deletes persisted touch-offset profiles on disk and broadcasts a reset signal to active
   * calibrators when the device is unlocked.
   */
  @NonNull
  public static Completable resetPersistedProfiles(
      @NonNull Context context, @NonNull RxSharedPrefs prefs) {
    return resetPersistedProfiles(prefs, new TouchOffsetStorage(context));
  }

  @VisibleForTesting
  @NonNull
  static Completable resetPersistedProfiles(
      @NonNull RxSharedPrefs prefs, @NonNull TouchOffsetStorage storage) {
    return prefs
        .getIsUnlocked()
        .first(false)
        .flatMapCompletable(
            unlocked -> {
              if (!unlocked) {
                return Completable.complete();
              }
              final long deleteEpoch = storage.nextDeleteEpoch();
              final Preference<Integer> resetCounterPref =
                  prefs.getInteger(
                      RESET_COUNTER_PREF_KEY, R.integer.touch_offset_reset_counter_default);
              resetCounterPref.set(resetCounterPref.get() + 1);
              return Completable.fromAction(() -> storage.delete(deleteEpoch))
                  .subscribeOn(RxSchedulers.background());
            });
  }

  @Override
  public void dispose() {
    if (mUnlocked && mPendingFlush) {
      mPendingFlush = false;
      mLoadPending = false;
      flush();
    }
    mDisposables.dispose();
  }

  @Override
  public boolean isDisposed() {
    return mDisposables.isDisposed();
  }

  private void onResetSignalReceived() {
    mLoadGeneration++;
    mLoadPending = false;
    mPendingFlush = false;
    mDiskMergeCompleted = true;
    mDirty = false;
    mCalibrator.resetAllProfiles();
    if (mActive && mUnlocked) {
      mLoadPending = true;
      final int expectedGeneration = mLoadGeneration;
      mDisposables.add(
          Single.fromCallable(mStorage::load)
              .subscribeOn(RxSchedulers.background())
              .observeOn(RxSchedulers.mainThread())
              .filter(ignored -> mActive && mLoadGeneration == expectedGeneration)
              .subscribe(
                  this::onProfilesLoaded,
                  GenericOnError.onError("TouchOffsetPersistence.reloadAfterReset")));
    }
  }

  private void onProfilesLoaded(@NonNull Map<String, float[]> loaded) {
    Logger.d(
        TAG,
        "TouchOffset: persistence onProfilesLoaded count=%d pendingFlush=%s",
        loaded.size(),
        mPendingFlush);
    mLoadPending = false;
    mDiskMergeCompleted = true;
    restoreLoadedProfiles(loaded);
    if (mPendingFlush) {
      mPendingFlush = false;
      flush();
    }
  }

  private void restoreLoadedProfiles(@NonNull Map<String, float[]> loaded) {
    if (loaded.isEmpty()) {
      return;
    }
    for (Map.Entry<String, float[]> entry : loaded.entrySet()) {
      final String key = entry.getKey();
      final float[] existingState = mCalibrator.exportProfile(key);
      if (!hasLearnedOffsets(existingState)) {
        mCalibrator.restoreProfile(key, entry.getValue());
      }
    }
  }

  @NonNull
  private static Map<String, float[]> exportLearnedProfiles(
      @NonNull TouchOffsetCalibrator calibrator) {
    final Map<String, float[]> snapshot = new LinkedHashMap<>();
    for (String key : calibrator.getProfileKeys()) {
      final float[] state = calibrator.exportProfile(key);
      if (hasLearnedOffsets(state)) {
        snapshot.put(key, state);
      }
    }
    return snapshot;
  }

  private static boolean hasLearnedOffsets(@Nullable float[] state) {
    if (state == null) {
      return false;
    }
    for (float value : state) {
      if (value != 0f) {
        return true;
      }
    }
    return false;
  }
}
