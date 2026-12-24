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

import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.KSerializer
import kotlinx.serialization.serializer

/**
 * FlexKVSDK 对外统一键值存储接口。
 *
 * 业务层仅依赖本接口与 [FlexKV] 门面，完全不感知底层存储引擎实现；
 * 后续替换更优底层存储引擎时，业务侧零代码改动。
 */
interface KvStore {

    /** 当前存储分片（命名空间）名称。 */
    val name: String

    /** 当前底层存储引擎标识名称（仅用于诊断与性能观测）。 */
    val engineName: String

    // region 基础类型读写

    fun getString(key: String, defaultValue: String = ""): String
    fun getStringOrNull(key: String): String?
    fun putString(key: String, value: String?): KvStore

    fun getInt(key: String, defaultValue: Int = 0): Int
    fun putInt(key: String, value: Int): KvStore

    fun getLong(key: String, defaultValue: Long = 0L): Long
    fun putLong(key: String, value: Long): KvStore

    fun getFloat(key: String, defaultValue: Float = 0f): Float
    fun putFloat(key: String, value: Float): KvStore

    fun getDouble(key: String, defaultValue: Double = 0.0): Double
    fun putDouble(key: String, value: Double): KvStore

    fun getBoolean(key: String, defaultValue: Boolean = false): Boolean
    fun putBoolean(key: String, value: Boolean): KvStore

    fun getBytes(key: String): ByteArray?
    fun putBytes(key: String, value: ByteArray?): KvStore

    fun getStringSet(key: String, defaultValue: Set<String> = emptySet()): Set<String>
    fun putStringSet(key: String, value: Set<String>?): KvStore

    // endregion

    // region 强类型对象与集合存取

    fun <T> putObject(key: String, value: T?, serializer: KSerializer<T>): KvStore
    fun <T> getObject(key: String, serializer: KSerializer<T>, defaultValue: T? = null): T?

    fun <T> putObjectList(key: String, values: List<T>, elementSerializer: KSerializer<T>): KvStore
    fun <T> getObjectList(key: String, elementSerializer: KSerializer<T>): List<T>

    // endregion

    // region 键管理与批量编辑

    fun contains(key: String): Boolean
    fun allKeys(): Set<String>
    fun getAll(): Map<String, Any?>
    fun remove(key: String): KvStore
    fun clear(): KvStore
    fun flush()

    /**
     * 批量编辑 DSL，统一执行写操作后批量触发变更通知。
     */
    fun edit(block: KvEditor.() -> Unit): KvStore

    // endregion

    // region 响应式 Flow 与细粒度监听器

    fun observeKey(key: String): Flow<Unit>
    fun observeString(key: String, defaultValue: String = ""): Flow<String>
    fun observeInt(key: String, defaultValue: Int = 0): Flow<Int>
    fun observeLong(key: String, defaultValue: Long = 0L): Flow<Long>
    fun observeFloat(key: String, defaultValue: Float = 0f): Flow<Float>
    fun observeDouble(key: String, defaultValue: Double = 0.0): Flow<Double>
    fun observeBoolean(key: String, defaultValue: Boolean = false): Flow<Boolean>

    fun registerListener(key: String, listener: KvChangeListener)
    fun unregisterListener(key: String, listener: KvChangeListener)

    // endregion
}

/**
 * 便捷内联扩展：保存可序列化模型对象（value 为 null 时自动删除该 key）。
 */
inline fun <reified T> KvStore.putModel(key: String, value: T?): KvStore {
    return putObject(key, value, serializer())
}

/**
 * 便捷内联扩展：读取可序列化模型对象。
 */
inline fun <reified T> KvStore.getModel(key: String, defaultValue: T? = null): T? {
    return getObject(key, serializer(), defaultValue)
}

/**
 * 便捷内联扩展：原子保存可序列化对象列表。
 */
inline fun <reified T> KvStore.putModelList(key: String, values: List<T>): KvStore {
    return putObjectList(key, values, serializer())
}

/**
 * 便捷内联扩展：读取可序列化对象列表。
 */
inline fun <reified T> KvStore.getModelList(key: String): List<T> {
    return getObjectList(key, serializer())
}
