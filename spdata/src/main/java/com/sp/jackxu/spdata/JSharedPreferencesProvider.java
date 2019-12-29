package com.sp.jackxu.spdata;


/**
 *
 */
public class JSharedPreferencesProvider extends SharedPreferencesProvider {

    @Override
    public SPManager getSPManager() {
        JSPManager spManager = JSPManager.getInstance();

        /**
         * 主进程被杀时，如果子进程操作SPManager，调用的ContentProvider是在子线程，会导致此时获取的MtSPManager
         * 因此此处判断是否需要初始化
         */
        synchronized (spManager) {
            if (!spManager.initialized()) {
                spManager.init(getContext());
            }
        }
        return spManager;
    }
}
