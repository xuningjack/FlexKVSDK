/*
 * Copyright (c) 2026 Jack (xuningjack@126.com)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.jack.flexkv

import android.content.Context
import android.os.UserManager
import com.jack.flexkv.engine.KvStorageEngine
import com.jack.flexkv.engine.fastkv.FastKvEngineFactory
import com.jack.flexkv.internal.DefaultKvStore
import com.jack.flexkv.ipc.IpcStorageStore
import com.jack.flexkv.ipc.KvIpcProvider
import com.jack.flexkv.migration.LegacySpMigrator
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * FlexKVSDK 统一全局门面。
 *
 * - 已通过 Jetpack App Startup 自动初始化，宿主无需手动调用 [init] 即可直接使用；
 * - 如需自定义引擎、目录、序列化器或 Direct Boot 模式，可在 `Application.onCreate()` 显式调用 [init]。
 */
object FlexKV {

    private const val STORAGE_SUB_DIR = "flexkv_store"

    private val lock = Any()

    @Volatile
    private var initialized: Boolean = false

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var activeConfig: KvConfig = KvConfig()

    @Volatile
    private var resolvedStorageDir: File? = null

    @Volatile
    private var activeLogger: KvLogger = NoOpKvLogger

    private val singleProcessStores = ConcurrentHashMap<String, DefaultKvStore>()
    private val activeEngines = ConcurrentHashMap<String, KvStorageEngine>()
    private val multiProcessStores = ConcurrentHashMap<String, IpcStorageStore>()

    /**
     * 使用 Android [Context] 初始化（或使用自定义 [KvConfig] 重新配置）FlexKVSDK。
     */
    fun init(context: Context, config: KvConfig = KvConfig()) {
        synchronized(lock) {
            closeExistingEnginesLocked()
            val applicationContext = context.applicationContext ?: context
            appContext = applicationContext
            activeConfig = config
            activeLogger = config.logger ?: AndroidKvLogger(config.enableDebugLog)
            resolvedStorageDir = resolveAndroidStorageDir(applicationContext, config)
            FastKvEngineFactory.configureLogger(activeLogger)
            initialized = true
        }
    }

    /**
     * 仅在尚未初始化时使用默认配置自动初始化（由 Jetpack App Startup 与 IPC Provider 调用）。
     */
    internal fun ensureInitialized(context: Context) {
        if (initialized) return
        synchronized(lock) {
            if (!initialized) {
                init(context, KvConfig())
            }
        }
    }

    /**
     * 使用本地目录初始化 FlexKVSDK（无 Android Context 依赖，适用于纯 JVM 单元测试与桌面工具）。
     */
    fun initWithDirectory(storageDir: File, config: KvConfig = KvConfig()) {
        synchronized(lock) {
            closeExistingEnginesLocked()
            appContext = null
            activeConfig = config.copy(storageDir = storageDir)
            activeLogger = config.logger ?: NoOpKvLogger
            if (!storageDir.exists()) {
                storageDir.mkdirs()
            }
            resolvedStorageDir = storageDir
            FastKvEngineFactory.configureLogger(activeLogger)
            initialized = true
        }
    }

    /**
     * 是否已完成初始化。
     */
    fun isInitialized(): Boolean = initialized

    /**
     * 返回当前配置的默认存储分片名称。
     */
    fun defaultStoreName(): String = activeConfig.defaultStoreName

    /**
     * 获取默认命名空间的 [KvStore]。
     */
    fun defaultStore(mode: KvMode = KvMode.SINGLE_PROCESS): KvStore {
        return store(activeConfig.defaultStoreName, mode)
    }

    /**
     * 获取指定命名空间 [name] 的 [KvStore]。
     *
     * @param name 存储分片名称（按业务域划分，如 `"user"`、`"settings"`）。
     * @param mode 运行模式：默认 [KvMode.SINGLE_PROCESS]；需要跨进程同步时传 [KvMode.MULTI_PROCESS]。
     */
    fun store(name: String, mode: KvMode = KvMode.SINGLE_PROCESS): KvStore {
        require(name.isNotBlank()) { "Store name must not be blank." }
        check(initialized) {
            "FlexKV is not initialized. Ensure Jetpack App Startup is enabled or call FlexKV.init(context)."
        }

        return when (mode) {
            KvMode.SINGLE_PROCESS -> getOrCreateSingleProcessStore(name)
            KvMode.MULTI_PROCESS -> getOrCreateMultiProcessStore(name)
        }
    }

    /**
     * 一键将旧版 Android 原生 SharedPreferences 数据无损迁移至 FlexKVSDK。
     *
     * @return 本次迁移的键值对数量（已迁移过返回 0）。
     */
    fun migrateFromSharedPreferences(
        legacySpName: String,
        targetStoreName: String = legacySpName,
        deleteOldOnSuccess: Boolean = false
    ): Int {
        val ctx = checkNotNull(appContext) {
            "migrateFromSharedPreferences requires Android Context initialization."
        }
        return LegacySpMigrator.migrate(
            context = ctx,
            legacySpName = legacySpName,
            targetStore = store(targetStoreName, KvMode.SINGLE_PROCESS),
            deleteOldOnSuccess = deleteOldOnSuccess
        )
    }

    /**
     * 关闭所有已打开的底层引擎实例并清空缓存（主要用于测试重新加载持久化验证或进程退出清理）。
     */
    fun shutdown() {
        synchronized(lock) {
            closeExistingEnginesLocked()
            initialized = false
        }
    }

    private fun getOrCreateSingleProcessStore(name: String): KvStore {
        return singleProcessStores.computeIfAbsent(name) { storeName ->
            val dir = checkNotNull(resolvedStorageDir) { "Storage directory is not resolved." }
            val engine = activeConfig.engineFactory.create(dir, storeName)
            activeEngines[storeName] = engine
            val ctx = appContext
            val ipcNotifier: ((String, String?, Boolean) -> Unit)? = if (ctx != null) {
                { targetStore, key, cleared ->
                    runCatching {
                        ctx.contentResolver.notifyChange(
                            KvIpcProvider.notifyUri(ctx, targetStore, key, cleared),
                            null
                        )
                    }
                }
            } else {
                null
            }
            DefaultKvStore(
                engine = engine,
                serializer = activeConfig.serializer,
                logger = activeLogger,
                onExternalNotify = ipcNotifier
            )
        }
    }

    private fun getOrCreateMultiProcessStore(name: String): KvStore {
        val ctx = appContext ?: return getOrCreateSingleProcessStore(name)
        return multiProcessStores.computeIfAbsent(name) { storeName ->
            IpcStorageStore(
                appContext = ctx,
                name = storeName,
                serializer = activeConfig.serializer,
                logger = activeLogger
            )
        }
    }

    private fun resolveAndroidStorageDir(context: Context, config: KvConfig): File {
        config.storageDir?.let { customDir ->
            if (!customDir.exists()) customDir.mkdirs()
            return customDir
        }
        val userUnlocked = runCatching {
            val userManager = context.getSystemService(Context.USER_SERVICE) as? UserManager
            userManager?.isUserUnlocked ?: true
        }.getOrDefault(true)

        val storageContext = if (config.useDeviceProtectedStorage || !userUnlocked) {
            context.createDeviceProtectedStorageContext()
        } else {
            context
        }
        return File(storageContext.filesDir, STORAGE_SUB_DIR).apply {
            if (!exists()) mkdirs()
        }
    }

    private fun closeExistingEnginesLocked() {
        activeEngines.values.forEach { engine ->
            runCatching { engine.close() }
        }
        activeEngines.clear()
        singleProcessStores.clear()
        multiProcessStores.clear()
    }
}
