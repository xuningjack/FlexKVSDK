package com.sp.jackxu.spdata;

import android.content.Context;
import android.support.annotation.NonNull;
import android.text.TextUtils;
import android.util.Log;


import com.sp.jackxu.spdata.bean.JsonBean;
import com.sp.jackxu.spdata.common.CommonConfig;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Observer;




/**
 * sp操作工具类
 */
public class JSPManager extends SPManager {

    public static final String TAG = "MtSPManager";
    private static final String FILE_PREFIX_LIST = "list_";
    private static final String FILE_PREFIX_BEAN = "";

    private static volatile JSPManager sInstance;
    private String mFileName;

    private HashMap<String, Object> mJsonBeanCache = new HashMap<>();

    private JSPManager() {
        super();
        mFileName = CommonConfig.getContext().getPackageName() + "_preferences";
    }

    public static JSPManager getInstance() {
        if (sInstance == null) {
            synchronized (JSPManager.class) {
                if (sInstance == null) {
                    sInstance = new JSPManager();
                }
            }
        }
        return sInstance;
    }

    @Override
    public String getFileName() {
        return mFileName;
    }

    @Override
    public synchronized void init(Context context) {
        super.init(context);
    }

    /**
     * suggest use {@link #saveJsonBean(String, JsonBean)}
     */
    @Deprecated
    public <T extends JsonBean> void saveJsonBean(@NonNull T value) {
        saveJsonBean(value.getClass().getName(), value);
    }

    public <T extends JsonBean> void saveJsonBean(@NonNull String key, T value) {
        String fileName = getJsonBeanFileName(key);
        synchronized (mJsonBeanCache) {
            mJsonBeanCache.put(fileName, value);
        }
        putString(fileName, JSpConstants.KEY_BEAN_VALUE, value == null ? null : value.toJSONString());
    }

    /**
     * suggest use {@link #getJsonBean(String, Class, JsonBean)}
     */
    @Deprecated
    public <T extends JsonBean> T getJsonBean(@NonNull Class<? extends JsonBean<T>> clazz) {
        return getJsonBean(clazz, null);
    }

    public <T extends JsonBean> T getJsonBean(@NonNull String key, @NonNull Class<? extends JsonBean<T>> clazz, T defValue) {
        String fileName = getJsonBeanFileName(key);
        synchronized (mJsonBeanCache) {
            Object jsonBean = mJsonBeanCache.get(fileName);
            if (jsonBean != null) {
                try {
                    return (T) jsonBean;
                } catch (Exception e) {
                    Log.e(TAG, e.getMessage());
                }
            }
        }

        String jsonStr = getString(fileName, JSpConstants.KEY_BEAN_VALUE, null);
        T bean = null;
        try {
            bean = (clazz.newInstance()).parseJSON(jsonStr);
        } catch (Exception e) {
            e.printStackTrace();
        }
        if (bean == null) {
            bean = defValue;
        }
        return bean;
    }

    /**
     * suggest use {@link #getJsonBean(String, Class, JsonBean)}
     */
    @Deprecated
    public <T extends JsonBean> T getJsonBean(@NonNull Class<? extends JsonBean<T>> clazz, T defValue) {
        return getJsonBean(clazz.getName(), clazz, defValue);
    }

    public void removeJsonBean(Class<? extends JsonBean> clazz) {
        String key = clazz.getName();
        String fileName = getJsonBeanFileName(key);
        synchronized (mJsonBeanCache) {
            mJsonBeanCache.remove(fileName);
        }
        removeAll(fileName);
    }

    public String getJsonBeanListFileName(@NonNull String key) {
        return FILE_PREFIX_LIST + key;
    }

    public static String getJsonBeanFileName(@NonNull String key) {
        return FILE_PREFIX_BEAN + key;
    }

    public <T extends JsonBean> void saveJsonBeanList(@NonNull String key, List<T> values) {
        if (values == null || values.size() < 1) {
            removeJsonBeanList(key);
            return;
        }

        String fileName = getJsonBeanListFileName(key);
        removeAll(fileName);//清除原有SP文件下数据列表,避免增加或减少列后，还有原来的数据

        synchronized (mJsonBeanCache) {
            mJsonBeanCache.put(fileName, values);
        }

        JsonBean itemObj;
        for (int i = 0; values != null && i < values.size(); i++) {
            itemObj = values.get(i);
            String jsonStr = itemObj.toJSONString();
            putString(fileName, JSpConstants.KEY_BEAN_VALUE + i, jsonStr, false);
        }

        //TODO JsonBeanList暂时不支持IPC
        notifyPreferenceChanged(fileName, key, values, false);
    }

    @Deprecated
    public <T extends JsonBean> List<T> getJsonBeanList(Class<? extends JsonBean<T>> clazz) {
        return getJsonBeanList(clazz.getName(), clazz);
    }

    public <T extends JsonBean> List<T> getJsonBeanList(@NonNull String key, Class<? extends JsonBean<T>> clazz) {
        String fileName = getJsonBeanListFileName(key);
        synchronized (mJsonBeanCache) {
            Object object = mJsonBeanCache.get(fileName);
            if (object != null) {
                try {
                    return (List<T>) object;
                } catch (Exception e) {
                    Log.e(TAG, e.getMessage());
                }
            }
        }

        List<T> beans = null;

        JsonBean<T> bean = null;
        beans = new ArrayList<>();
        try {
            bean = clazz.newInstance();
        } catch (InstantiationException e) {
            e.printStackTrace();
        } catch (IllegalAccessException e) {
            e.printStackTrace();
        }

        for (int i = 0; i < Integer.MAX_VALUE; i++) {
            String jsonStr = getString(fileName, JSpConstants.KEY_BEAN_VALUE + i, null);
            if (!TextUtils.isEmpty(jsonStr)) {
                T item = bean.parseJSON(jsonStr);
                beans.add(item);
            } else {
                break;
            }
        }
        return beans;

    }

    public void removeJsonBeanList(@NonNull String key) {
        String fileName = getJsonBeanListFileName(key);

        synchronized (mJsonBeanCache) {
            mJsonBeanCache.remove(fileName);
        }
        removeAll(fileName);
        notifyPreferenceChanged(fileName, key, null, false);
    }

    public void registerObserver(Class<? extends JsonBean> clazz, Observer observer) {
        String key = clazz.getName();
        registerObserver(getJsonBeanFileName(key), JSpConstants.KEY_BEAN_VALUE, observer);
    }

    public void registerJsonBeanListObserver(@NonNull String key, Observer observer) {
        registerObserver(getJsonBeanListFileName(key), key, observer);
    }

    public void unRegisterJsonBeanListObserver(@NonNull String key, Observer observer) {
        unRegisterObserver(getJsonBeanListFileName(key), key, observer);
    }

    public void unRegisterObserver(Class<? extends JsonBean> clazz, Observer observer) {
        String key = clazz.getName();
        unRegisterObserver(getJsonBeanFileName(key), JSpConstants.KEY_BEAN_VALUE, observer);
    }

    @Override
    protected void logD(String tag, String msg) {
        Log.d(tag, msg);
    }

    @Override
    protected void logE(String tag, String msg) {
        Log.e(tag, msg);
    }

    public void clearCache() {
        if (mJsonBeanCache != null) {
            synchronized (mJsonBeanCache) {
                mJsonBeanCache.clear();
            }
        }
    }

}
