/*
 * Copyright (c) 2026 Jack (xuningjack@126.com)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.jack.flexkv.engine

import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * 线程安全的纯内存存储引擎实现，适用于单元测试、预览环境及引擎可插拔替换验证。
 */
class InMemoryStorageEngine(
    override val name: String
) : KvStorageEngine {

    override val engineName: String = "InMemory"

    private val data = ConcurrentHashMap<String, Any>()

    override fun getString(key: String, defaultValue: String): String =
        data[key] as? String ?: defaultValue

    override fun getStringOrNull(key: String): String? = data[key] as? String

    override fun putString(key: String, value: String?) {
        if (value == null) data.remove(key) else data[key] = value
    }

    override fun getInt(key: String, defaultValue: Int): Int =
        data[key] as? Int ?: defaultValue

    override fun putInt(key: String, value: Int) {
        data[key] = value
    }

    override fun getLong(key: String, defaultValue: Long): Long =
        data[key] as? Long ?: defaultValue

    override fun putLong(key: String, value: Long) {
        data[key] = value
    }

    override fun getFloat(key: String, defaultValue: Float): Float =
        data[key] as? Float ?: defaultValue

    override fun putFloat(key: String, value: Float) {
        data[key] = value
    }

    override fun getDouble(key: String, defaultValue: Double): Double =
        data[key] as? Double ?: defaultValue

    override fun putDouble(key: String, value: Double) {
        data[key] = value
    }

    override fun getBoolean(key: String, defaultValue: Boolean): Boolean =
        data[key] as? Boolean ?: defaultValue

    override fun putBoolean(key: String, value: Boolean) {
        data[key] = value
    }

    override fun getBytes(key: String): ByteArray? =
        (data[key] as? ByteArray)?.copyOf()

    override fun putBytes(key: String, value: ByteArray?) {
        if (value == null) data.remove(key) else data[key] = value.copyOf()
    }

    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String, defaultValue: Set<String>): Set<String> =
        (data[key] as? Set<String>)?.toSet() ?: defaultValue

    override fun putStringSet(key: String, value: Set<String>?) {
        if (value == null) data.remove(key) else data[key] = value.toSet()
    }

    override fun contains(key: String): Boolean = data.containsKey(key)

    override fun getAll(): Map<String, Any?> = HashMap(data)

    override fun remove(key: String) {
        data.remove(key)
    }

    override fun clear() {
        data.clear()
    }

    override fun flush() = Unit
}

/**
 * 纯内存引擎工厂实现。
 */
class InMemoryEngineFactory : KvEngineFactory {
    override fun create(storageDir: File, name: String): KvStorageEngine =
        InMemoryStorageEngine(name)
}
