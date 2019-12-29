package com.sp.jackxu.spdata;

import android.content.Context;
import android.content.SharedPreferences;
import android.support.annotation.NonNull;
import android.support.annotation.Nullable;
import android.text.TextUtils;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;



/**
 * 本地apk使用的sp工具类
 * 1.使用分为带fileName 与 不带fileName
 * 2.注册回调也分带fileName 与 不带fileName
 * 3.回调一律根据key回调。Manager将 fileName与key组合成一个新的key。回调时只需要告诉其值
 * 4.回调时还需要通过uri 通知ipc端
 * 5.回调都走显示通知，不走sharedPreferences Change回调。sharedPreferences不爆漏出来
 */
public class SPManager extends ISharedPreferences {

    private SharedPreferences mSharedPreference;
    private boolean mInitialized = false;


    protected SPManager() {}


    @Override
    public synchronized void init(Context context) {
        super.init(context);
        mSharedPreference = context.getSharedPreferences(getFileName(), Context.MODE_PRIVATE);
        mInitialized = true;
        logD(TAG, "init context:" + context + " this:" + this);
    }

    private SharedPreferences getSharedPreference(@NonNull String fileName) {
        SharedPreferences result = null;
        if (isDefaultFile(fileName)) {
            result = mSharedPreference;
        } else {
            Context context = getContext();
            if (context != null) {
                result = context.getSharedPreferences(fileName, Context.MODE_PRIVATE);
            }
        }
        if (result == null) {
            logE(TAG, "SharedPreferences is null,may be not init,this:" + this);
        }
        return result;
    }

    @Deprecated
    @Override
    public Object getObject(@NonNull String fileName, String key, Object defValue) {
        try {
            return getObject(fileName, key, defValue, Object.class.getName());
        } catch (ClassCastException e) {
            logE(TAG, "ClassCastException fileName:" + fileName + " key:" + fileName + " defValue:" + defValue);
            return defValue;
        }
    }

    @Deprecated
    protected <T> T getObject(@NonNull String fileName, @NonNull String key, T defaultValue, String className) throws ClassCastException {
        logD(TAG, "inner getObject fileName:" + fileName + " key:" + key + " defaultValue:" + defaultValue + " clazz:" + className);
        if (defaultValue != null) {
            if (Long.class.getName().equals(className)) {
                return (T) ((Long) getLong(fileName, key, (Long) defaultValue));
            } else if (String.class.getName().equals(className)) {
                return (T) ((getString(fileName, key, (String) defaultValue)));
            } else if (Boolean.class.getName().equals(className)) {
                return (T) ((Boolean) (getBoolean(fileName, key, (Boolean) defaultValue)));
            } else if (Float.class.getName().equals(className)) {
                return (T) ((Float) (getFloat(fileName, key, (Float) defaultValue)));
            } else if (Integer.class.getName().equals(className)) {
                return (T) ((Integer) (getInt(fileName, key, (Integer) defaultValue)));
            }
        }

        Object object = getSharedPreference(fileName).getAll().get(key);
        try {
            return (T) object;
        } catch (ClassCastException e) {
            return defaultValue;
        }
    }

    @Override
    public String getString(@NonNull String fileName, String key, String defValue) {
        try {
            return getSharedPreference(fileName).getString(key, defValue);
        } catch (Exception e) {
            return defValue;
        }
    }

    @Override
    public int getInt(@NonNull String fileName, String key, int defValue) {
        try {
            return getSharedPreference(fileName).getInt(key, defValue);
        } catch (Exception e) {
            return defValue;
        }
    }

    @Override
    public long getLong(@NonNull String fileName, String key, long defValue) {
        try {
            return getSharedPreference(fileName).getLong(key, defValue);
        } catch (Exception e) {
            return defValue;
        }
    }

    @Override
    public float getFloat(@NonNull String fileName, String key, float defValue) {
        try {
            return getSharedPreference(fileName).getFloat(key, defValue);
        } catch (Exception e) {
            return defValue;
        }
    }

    @Override
    public boolean getBoolean(@NonNull String fileName, String key, boolean defValue) {
        try {
            return getSharedPreference(fileName).getBoolean(key, defValue);
        } catch (Exception e) {
            return defValue;
        }
    }

    @Deprecated
    @Override
    public SPManager putObject(@NonNull String fileName, String key, Object value) {
        return putObject(fileName, key, value, true);
    }

    @Deprecated
    protected SPManager putObject(@NonNull String fileName, String key, Object value, boolean notifyIPC) {
        if (value == null) {
            remove(fileName, key);
        }
        SharedPreferences sharedPreferences = getSharedPreference(fileName);
        if (sharedPreferences == null) {
            return this;
        }
        basePut(sharedPreferences, key, value);
        notifyPreferenceChanged(fileName, key, value, notifyIPC);
        return this;
    }

    private void basePut(@Nullable SharedPreferences sharedPreferences, @Nullable String key, @NonNull Object object) {
        if (object instanceof Integer) {
            sharedPreferences.edit().putInt(key, (Integer) object).apply();
        } else if (object instanceof Boolean) {
            sharedPreferences.edit().putBoolean(key, (Boolean) object).apply();
        } else if (object instanceof Float) {
            sharedPreferences.edit().putFloat(key, (Float) object).apply();
        } else if (object instanceof Long) {
            sharedPreferences.edit().putLong(key, (Long) object).apply();
        } else if (object instanceof String) {
            sharedPreferences.edit().putString(key, (String) object).apply();
        } else {
            sharedPreferences.edit().putString(key, object.toString()).apply();
        }
    }

    @Override
    public SPManager putString(@NonNull String fileName, @NonNull String key, String value) {
        return putString(fileName, key, value, true);
    }

    protected SPManager putString(@NonNull String fileName, String key, String value, boolean notify) {
        SharedPreferences sharedPreferences = getSharedPreference(fileName);
        if (sharedPreferences == null) {
            return this;
        }
        sharedPreferences.edit().putString(key, value).apply();
        if (notify) {
            notifyPreferenceChanged(fileName, key, value);
        }
        return this;
    }

    @Override
    public SPManager putInt(@NonNull String fileName, String key, int value) {
        SharedPreferences sharedPreferences = getSharedPreference(fileName);
        if (sharedPreferences == null) {
            return this;
        }
        sharedPreferences.edit().putInt(key, value).apply();
        notifyPreferenceChanged(fileName, key, value);
        return this;
    }

    @Override
    public SPManager putLong(@NonNull String fileName, String key, long value) {
        SharedPreferences sharedPreferences = getSharedPreference(fileName);
        if (sharedPreferences == null) {
            return this;
        }
        sharedPreferences.edit().putLong(key, value).apply();
        notifyPreferenceChanged(fileName, key, value);
        return this;
    }

    @Override
    public SPManager putFloat(@NonNull String fileName, String key, float value) {
        SharedPreferences sharedPreferences = getSharedPreference(fileName);
        if (sharedPreferences == null) {
            return this;
        }
        sharedPreferences.edit().putFloat(key, value).apply();
        notifyPreferenceChanged(fileName, key, value);
        return this;
    }

    @Override
    public SPManager putBoolean(@NonNull String fileName, String key, boolean value) {
        SharedPreferences sharedPreferences = getSharedPreference(fileName);
        if (sharedPreferences == null) {
            return this;
        }
        sharedPreferences.edit().putBoolean(key, value).apply();
        notifyPreferenceChanged(fileName, key, value);
        return this;
    }

    @Deprecated
    @Override
    public boolean contains(@NonNull String fileName, String key) {
        SharedPreferences sharedPreferences = getSharedPreference(fileName);
        if (sharedPreferences == null) {
            return false;
        }
        return sharedPreferences.contains(key);
    }

    @Override
    public SPManager remove(@NonNull String fileName, String key) {
        return remove(fileName, key, true);
    }

    protected SPManager remove(@NonNull String fileName, String key, boolean notifyIPC) {
        SharedPreferences sharedPreferences = getSharedPreference(fileName);
//        Log.d("OrderTodayFragment", "fileName = " + fileName);
        if (sharedPreferences == null) {
            return this;
        }

        if (TextUtils.isEmpty(key)) {
            Map<String, ?> allData = sharedPreferences.getAll();
            Set<String> keys = null;
            if (allData != null) {
                keys = new HashSet<>(allData.keySet());
            }
            sharedPreferences.edit().clear().apply();

            if (keys != null) {
                for (String tmpKey : keys) {
//                    Log.d("OrderTodayFragment", "poiInfo = " + tmpKey);
                    notifyPreferenceChanged(fileName, tmpKey, null, notifyIPC);
                }
            }
        } else {
            sharedPreferences.edit().remove(key).apply();
            notifyPreferenceChanged(fileName, key, null, notifyIPC);
        }
        return this;
    }

    @Override
    public ISharedPreferences removeAll(@NonNull String fileName) {
        return remove(fileName, null);
    }

    public void notifyPreferenceChanged(@NonNull String fileName, String key, Object object) {
        notifyPreferenceChanged(fileName, key, object, true);
    }

    public void notifyPreferenceChanged(@NonNull String fileName, String key, Object object, boolean notifyIPC) {
        if (notifyIPC) {
            try {
                getContext().getContentResolver().notifyChange(SharedPreferencesProvider.getNotifyUri(getContext(), fileName, key, object == null ? null : object.getClass().getName()), null);
            } catch (Exception e) {
                e.printStackTrace();
                logE(TAG, "notifyPreferenceChanged e:" + e);
            }
        }

        notifyObservers(fileName, key, object);
    }

    public synchronized boolean initialized() {
        return mInitialized;
    }
}
