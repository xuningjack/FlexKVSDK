package com.sp.jackxu.spdata;

import android.content.Context;
import android.support.annotation.NonNull;
import android.util.Log;

import java.util.HashMap;
import java.util.Map;
import java.util.Observable;
import java.util.Observer;

/**
 * sp操作抽象类
 */
public abstract class ISharedPreferences {

    public static final String TAG = "ISharedPreferences";
    public static final boolean DEBUG = BuildConfig.DEBUG;
    public static final String DEFAULT_FILE_NAME = "default_sp";
    private Context mContext;
    private Map<String, Observable> mObservables;
    private final String mFileName = DEFAULT_FILE_NAME;

    public Object getObject(@NonNull String key, Object defValue) {
        return getObject(getFileName(), key, defValue);
    }

    public abstract Object getObject(@NonNull String fileName, @NonNull String key, Object defValue);


    public ISharedPreferences putObject(@NonNull String key, Object value) {
        return putObject(getFileName(), key, value);
    }

    public abstract ISharedPreferences putObject(@NonNull String fileName, @NonNull String key, Object value);

    public String getString(@NonNull String key, String defValue) {
        return getString(getFileName(), key, defValue);
    }

    public String getString(@NonNull String key) {
        return getString(key, null);
    }

    public abstract String getString(@NonNull String fileName, @NonNull String key, String defValue);

    public int getInt(@NonNull String key, int defValue) {
        return getInt(getFileName(), key, defValue);
    }

    public abstract int getInt(@NonNull String fileName, @NonNull String key, int defValue);

    public long getLong(@NonNull String key, long defValue) {
        return getLong(getFileName(), key, defValue);
    }

    public abstract long getLong(@NonNull String fileName, @NonNull String key, long defValue);

    public float getFloat(@NonNull String key, float defValue) {
        return getFloat(getFileName(), key, defValue);
    }

    public abstract float getFloat(@NonNull String fileName, @NonNull String key, float defValue);

    public boolean getBoolean(@NonNull String key, boolean defValue) {
        return getBoolean(getFileName(), key, defValue);
    }

    public abstract boolean getBoolean(@NonNull String fileName, @NonNull String key, boolean defValue);


    public ISharedPreferences putString(@NonNull String key, String value) {
        return putString(getFileName(), key, value);
    }

    public abstract ISharedPreferences putString(@NonNull String fileName, @NonNull String key, String value);

    public ISharedPreferences putInt(@NonNull String key, int value) {
        return putInt(getFileName(), key, value);
    }

    public abstract ISharedPreferences putInt(@NonNull String fileName, @NonNull String key, int value);

    public ISharedPreferences putLong(@NonNull String key, long value) {
        return putLong(getFileName(), key, value);
    }

    public abstract ISharedPreferences putLong(@NonNull String fileName, @NonNull String key, long value);

    public ISharedPreferences putFloat(@NonNull String key, float value) {
        return putFloat(getFileName(), key, value);
    }

    public abstract ISharedPreferences putFloat(@NonNull String fileName, @NonNull String key, float value);

    public ISharedPreferences putBoolean(@NonNull String key, boolean value) {
        return putBoolean(getFileName(), key, value);
    }

    public abstract ISharedPreferences putBoolean(@NonNull String fileName, @NonNull String key, boolean value);


    public boolean contains(@NonNull String key) {
        return contains(getFileName(), key);
    }

    public abstract boolean contains(@NonNull String fileName, @NonNull String key);

    public ISharedPreferences remove(@NonNull String key) {
        return remove(getFileName(), key);
    }

    public abstract ISharedPreferences remove(@NonNull String fileName, @NonNull String key);

    public ISharedPreferences removeAll() {
        return removeAll(getFileName());
    }

    public abstract ISharedPreferences removeAll(@NonNull String fileName);

    public String getFileName() {
        return mFileName;
    }

    public synchronized void init(Context context) {
        mContext = context.getApplicationContext();
        mObservables = new HashMap<>();
    }

    public synchronized void destroy() {
        if (mObservables != null) {
            for (Map.Entry<String, Observable> entry : mObservables.entrySet()) {
                if (entry != null && entry.getValue() != null) {
                    entry.getValue().deleteObservers();
                }
            }
            mObservables.clear();
        }
    }

    public Context getContext() {
        return mContext;
    }

    public synchronized void unRegisterObserver(@NonNull String key, Observer observer) {
        unRegisterObserver(getFileName(), key, observer);
    }

    public synchronized void unRegisterObserver(@NonNull String fileName, @NonNull String key, Observer observer) {
        String observableKey = getObservableKey(fileName, key);
        Observable observable = mObservables.get(observableKey);

        if (observable == null) {
            return;
        }
        observable.deleteObserver(observer);

        if (observable.countObservers() < 1) {
            mObservables.remove(observableKey);
        }
    }

    public synchronized void registerObserver(@NonNull String key, Observer observer) {
        registerObserver(getFileName(), key, observer);
    }

    public synchronized void registerObserver(@NonNull String fileName, @NonNull String key, Observer observer) {
        String observableKey = getObservableKey(fileName, key);
        Observable observable = mObservables.get(observableKey);

        if (observable == null) {
            observable = new SPObservable();
            mObservables.put(observableKey, observable);
        }
        observable.addObserver(observer);
    }

    public String getObservableKey(@NonNull String fileName, @NonNull String key) {
        return fileName + ":" + key;
    }

    public synchronized void notifyObservers(@NonNull String fileName, @NonNull String key, Object value) {
        String observableKey = getObservableKey(fileName, key);
        Observable observable = mObservables.get(observableKey);
        if (observable instanceof SPObservable) {
            ((SPObservable) observable).setChanged();
            observable.notifyObservers(value);
        }
    }

    private static class SPObservable extends Observable {
        @Override
        protected void setChanged() {
            super.setChanged();
        }
    }

    public boolean isDefaultFile(@NonNull String fileName) {
        return mFileName.equals(fileName);
    }

    protected void logD(String tag, String msg) {
        if (DEBUG) {
            Log.d(tag, msg);
        }
    }

    protected void logE(String tag, String msg) {
        if (DEBUG) {
            Log.e(tag, msg);
        }
    }
}
