package com.sp.jackxu.spdata;

import android.support.annotation.NonNull;

import com.sp.jackxu.spdata.bean.JsonBean;




/**
 * 跨进程通信的sp操作类
 */
public class JIPCSPManager extends IPCSPManager {
    private static volatile JIPCSPManager sInstance;

    private JIPCSPManager() {
    }

    public static JIPCSPManager getInstance() {
        if (sInstance == null) {
            synchronized (JIPCSPManager.class) {
                if (sInstance == null) {
                    sInstance = new JIPCSPManager();
                }
            }
        }

        return sInstance;
    }

    /**
     * suggest use {@link #getJsonBean(String, Class, JsonBean)}
     */
    @Deprecated
    public <T extends JsonBean> T getJsonBean(@NonNull Class<? extends JsonBean<T>> clazz) {
        return getJsonBean(clazz, null);
    }

    /**
     * suggest use {@link #getJsonBean(String, Class, JsonBean)}
     */
    @Deprecated
    public <T extends JsonBean> T getJsonBean(@NonNull Class<? extends JsonBean<T>> clazz, T defValue) {
        return getJsonBean(clazz.getName(), clazz, defValue);
    }

    public <T extends JsonBean> T getJsonBean(@NonNull String key, @NonNull Class<? extends JsonBean<T>> clazz, T defValue) {
        String fileName = JSPManager.getJsonBeanFileName(key);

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
}
