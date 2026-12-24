/*
 * Copyright (c) 2026 Jack (xuningjack@126.com)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.jack.flexkv.migration

import android.content.Context
import android.content.SharedPreferences
import com.jack.flexkv.KvStore

/**
 * Android 原生 XML SharedPreferences 无损迁移工具。
 *
 * 幂等执行：同一份旧 SharedPreferences 仅迁移一次，迁移完成后在目标 [KvStore] 中打上完成标记。
 */
object LegacySpMigrator {

    private const val MIGRATION_MARKER_PREFIX = "__flexkv_migrated_from_sp__:"

    /**
     * 将原生 [SharedPreferences] 中的全部键值导入至目标 [KvStore]。
     *
     * @return 本次实际迁移的键值对数量（若此前已迁移过则返回 0）。
     */
    fun migrate(
        context: Context,
        legacySpName: String,
        targetStore: KvStore,
        deleteOldOnSuccess: Boolean = false
    ): Int {
        val markerKey = "$MIGRATION_MARKER_PREFIX$legacySpName"
        if (targetStore.getBoolean(markerKey, false)) {
            return 0
        }

        val legacySp = context.getSharedPreferences(legacySpName, Context.MODE_PRIVATE)
        val migratedCount = migrateFromPreferences(legacySp, targetStore)
        targetStore.putBoolean(markerKey, true)

        if (deleteOldOnSuccess) {
            legacySp.edit().clear().apply()
        }
        return migratedCount
    }

    /**
     * 直接从已打开的 [SharedPreferences] 实例迁移数据（便于测试与自定义来源）。
     */
    @Suppress("UNCHECKED_CAST")
    fun migrateFromPreferences(
        legacySp: SharedPreferences,
        targetStore: KvStore
    ): Int {
        val allEntries = legacySp.all
        if (allEntries.isEmpty()) {
            return 0
        }
        var count = 0
        targetStore.edit {
            for ((key, value) in allEntries) {
                when (value) {
                    is String -> {
                        putString(key, value)
                        count++
                    }
                    is Int -> {
                        putInt(key, value)
                        count++
                    }
                    is Long -> {
                        putLong(key, value)
                        count++
                    }
                    is Float -> {
                        putFloat(key, value)
                        count++
                    }
                    is Boolean -> {
                        putBoolean(key, value)
                        count++
                    }
                    is Set<*> -> {
                        val stringSet = value.filterIsInstance<String>().toSet()
                        putStringSet(key, stringSet)
                        count++
                    }
                }
            }
        }
        return count
    }
}
