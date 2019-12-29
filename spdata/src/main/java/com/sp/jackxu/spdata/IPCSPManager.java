package com.sp.jackxu.spdata;

import android.content.ContentValues;
import android.content.Context;
import android.database.ContentObserver;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.support.annotation.NonNull;
import android.text.TextUtils;

/**
 * 跨进程使用SharedPreferenceManager
 * 可以在任意进程使用,主进程推荐使用SPManager
 */
public class IPCSPManager extends ISharedPreferences {
    private static final String TAG = "IPCSPManager";

    private MyContentObserver mContentObserver;

    public IPCSPManager() {

    }

    @Override
    public synchronized void init(Context context) {
        super.init(context);
        if (mContentObserver != null) {
            unregisterOnSharedPreferenceChangeListener(mContentObserver);
        }
        mContentObserver = new MyContentObserver(new Handler(Looper.getMainLooper()));

        registerOnSharedPreferenceChangeListener(mContentObserver);
        logD(TAG, "init context:" + context + " this:" + this);
    }

    @Deprecated
    @Override
    public Object getObject(@NonNull String fileName, @NonNull String key, Object defValue) {
        return getObject(fileName, key, defValue, defValue == null ? null : defValue.getClass().getName());
    }

    @Deprecated
    private <T> T getObject(@NonNull String fileName, @NonNull String key, T defValue, @NonNull Class<T> clazz) {
        try {
            return (T)getObject(fileName, key, defValue, clazz.getName());
        } catch (Exception e) {
            throwExceptionInDebugMode(new RuntimeException(e));
            return defValue;
        }
    }

    @Deprecated
    private Object getObject(@NonNull String fileName, @NonNull String key,
                             Object defValue, String className) {
        Context context = getContext();
        Uri uri = SharedPreferencesProvider.getNotifyUri(context, fileName, key, className);
        Cursor cursor = null;
        try {
            cursor = context.getContentResolver().query(uri, null, null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                Object result = null;
                int columnIndex = cursor.getColumnIndex(SharedPreferencesProvider.TITLE_VALUE);
                if (Long.class.getName().equals(className)) {
                    result = cursor.getLong(columnIndex);
                } else if (Boolean.class.getName().equals(className)) {
                    result = cursor.getShort(columnIndex) == ((short) 1);
                } else if (Float.class.getName().equals(className)) {
                    result = cursor.getFloat(columnIndex);
                } else if (Integer.class.getName().equals(className)) {
                    result = cursor.getInt(columnIndex);
                } else if (String.class.getName().equals(className)) {
                    result = cursor.getString(columnIndex);
                } else {
                    int type = cursor.getType(columnIndex);
                    switch (type) {
                        case Cursor.FIELD_TYPE_INTEGER:
                            result = cursor.getInt(cursor.getColumnIndex(SharedPreferencesProvider.TITLE_VALUE));
                            break;
                        case Cursor.FIELD_TYPE_FLOAT:
                            result = cursor.getFloat(cursor.getColumnIndex(SharedPreferencesProvider.TITLE_VALUE));
                            break;
                        case Cursor.FIELD_TYPE_STRING:
                            result = cursor.getString(cursor.getColumnIndex(SharedPreferencesProvider.TITLE_VALUE));
                            break;
                        default:
                            result = null;
                    }
                }

                return result == null ? defValue : result;
            }
        } catch (Exception e) {
            throwExceptionInDebugMode(new RuntimeException(e));
        } finally {
            if (cursor != null) {
                try {
                    cursor.close();
                } catch (Exception e) {
                    throwExceptionInDebugMode(new RuntimeException(e));
                }
            }
        }
        return defValue;
    }

    @Override
    public String getString(@NonNull String fileName, @NonNull String key, String defValue) {
        return getObject(fileName, key, defValue, String.class);
    }

    @Override
    public int getInt(@NonNull String fileName, @NonNull String key, int defValue) {
        return getObject(fileName, key, defValue, Integer.class);
    }

    @Override
    public long getLong(@NonNull String fileName, @NonNull String key, long defValue) {
        return getObject(fileName, key, defValue, Long.class);
    }

    @Override
    public float getFloat(@NonNull String fileName, @NonNull String key, float defValue) {
        return getObject(fileName, key, defValue, Float.class);
    }

    @Override
    public boolean getBoolean(@NonNull String fileName, @NonNull String key, boolean defValue) {
        return getObject(fileName, key, defValue, Boolean.class);
    }

    @Deprecated
    @Override
    public ISharedPreferences putObject(@NonNull String fileName, @NonNull String key, Object value) {
        if (value == null) {
            remove(fileName, key);
            return this;
        }

        Class clazz = value.getClass();
        basePut(fileName, key, value, clazz);
        return this;
    }

    private <T> IPCSPManager basePut(@NonNull String fileName, @NonNull String key, T value, @NonNull Class<T> clazz) {
        if (value == null) {
            remove(fileName, key);
            return this;
        }
        ContentValues contentValues = new ContentValues();
        String className = clazz.getName();
        if (className.equals(Long.class.getName())) {
            contentValues.put(key, (Long) value);
        } else if (className.equals(Boolean.class.getName())) {
            contentValues.put(key, (Boolean) value);
        } else if (className.equals(Float.class.getName())) {
            contentValues.put(key, (Float) value);
        } else if (className.equals(Integer.class.getName())) {
            contentValues.put(key, (Integer) value);
        } else {
            contentValues.put(key, value.toString());
        }

        save(fileName, key, contentValues);
        notifyObservers(fileName, key, value);
        return this;
    }

    private void save(@NonNull String fileName, @NonNull String key, ContentValues values) {
        getContext().getContentResolver().insert(getUri(fileName, key), values);
    }

    @Override
    public IPCSPManager putString(@NonNull String fileName, @NonNull String key, String value) {
        return basePut(fileName, key, value, String.class);
    }

    @Override
    public IPCSPManager putInt(@NonNull String fileName, @NonNull String key, int value) {
        return basePut(fileName, key, value, Integer.class);
    }

    @Override
    public IPCSPManager putLong(@NonNull String fileName, @NonNull String key, long value) {
        return basePut(fileName, key, value, Long.class);
    }

    @Override
    public IPCSPManager putFloat(@NonNull String fileName, @NonNull String key, float value) {
        return basePut(fileName, key, value, Float.class);
    }

    @Override
    public IPCSPManager putBoolean(@NonNull String fileName, @NonNull String key, boolean value) {
        return basePut(fileName, key, value, Boolean.class);
    }

    @Deprecated
    @Override
    public boolean contains(@NonNull String fileName, @NonNull String key) {
        return getObject(fileName, key, null) != null;
    }

    @Override
    public IPCSPManager remove(@NonNull String fileName, @NonNull String key) {
        return baseRemove(fileName, key);
    }

    @Override
    public IPCSPManager removeAll(@NonNull String fileName) {
        return baseRemove(fileName, null);
    }

    private IPCSPManager baseRemove(@NonNull String fileName, String key) {
        Context context = getContext();
        context.getContentResolver().delete(getUri(fileName, key), null, null);
        if (!TextUtils.isEmpty(key)) {
            notifyObservers(fileName, key, null);
        } else {
            //清除整个文件的回调通过IPC来,这里不知道有哪些key，因此不再次直接回调
        }
        return this;
    }

    private void registerOnSharedPreferenceChangeListener(ContentObserver listener) {
        logD(TAG, "start registerOnSharedPreferenceChangeListener");
        Context context = getContext();
        context.getContentResolver().registerContentObserver(SharedPreferencesProvider.getReadWriteUri(getContext()), true, listener);
    }

    private void unregisterOnSharedPreferenceChangeListener(ContentObserver listener) {
        Context context = getContext();
        context.getContentResolver().unregisterContentObserver(listener);
    }

    private void throwExceptionInDebugMode(RuntimeException throwable) {
        if (DEBUG) {
            throwable.printStackTrace();
            throw throwable;
        }
    }

    @Override
    public synchronized void destroy() {
        super.destroy();
        unregisterOnSharedPreferenceChangeListener(mContentObserver);
    }

    private Uri getUri(@NonNull String fileName, @NonNull String key) {
        return SharedPreferencesProvider.getNotifyUri(getContext(), fileName, key);
    }

    private class MyContentObserver extends ContentObserver {
        /**
         * Creates a content observer.
         *
         * @param handler The handler to run {@link #onChange} on, or null if none.
         */
        public MyContentObserver(Handler handler) {
            super(handler);
        }

        @Override
        public void onChange(boolean selfChange, Uri uri) {
            super.onChange(selfChange, uri);
            logD(TAG, "onChange selfChange:" + selfChange + " uri:" + uri + " this:" + this);
            if (uri != null) {
                String fileName = SharedPreferencesProvider.getFileName(uri);
                String key = SharedPreferencesProvider.getKey(uri);
                if (fileName != null && key != null) {
                    notifyObservers(fileName, key, getObject(fileName, key, null));
                }
            }
        }
    }

}