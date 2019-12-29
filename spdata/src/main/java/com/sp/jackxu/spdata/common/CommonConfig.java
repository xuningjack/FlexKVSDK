package com.sp.jackxu.spdata.common;

import android.app.Application;
import android.content.Context;




/**
 * 全局配置
 */
public class CommonConfig {

    private static Application sApp;
    private static int mType;
    private static int DEBUG = 1;
    private static int mFlavor;
    public static final int FLAVOR_COMMON = 0;
    public static final int FLAVOR_MONKEY = 1;
    public static final int FLAVOR_TEST = 2;
    public static final int FLAVOR_CRASH_ENVIRONMENT = 3;


    //appId 1:点评主APP 2:点评团APP 10:美团主APP 11:美团外卖APP 12:美团猫眼APP 15:外卖商家APP
    public static final int APPID = 15;

    public static void init(Application context, int type, int flavor) {
        sApp = context;
        mType = type;
        mFlavor = flavor;
    }

    public static Application getApplication() {
        if (null == sApp) {
            throw new IllegalArgumentException("context cannot be null in getApplication method!!! check is init");
        }
        return sApp;
    }

    public static Context getContext() {
        return getApplication().getApplicationContext();
    }

    public static boolean getIsDebugMode() {
        return DEBUG == mType;
    }

    public static int getFlavor() {
        return mFlavor;
    }


}
