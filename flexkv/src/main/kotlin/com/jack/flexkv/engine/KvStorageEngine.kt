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

/**
 * 底层存储引擎 SPI 抽象契约。
 *
 * 当前默认实现为 FastKV；若未来出现更优存储方案，仅需实现本接口与 [KvEngineFactory]，
 * 在 [com.jack.flexkv.KvConfig] 中替换默认工厂即可，业务层零代码改动。
 */
interface KvStorageEngine {

    /** 底层引擎名称（如 "FastKV"、"InMemory"）。 */
    val engineName: String

    /** 存储分片名称。 */
    val name: String

    fun getString(key: String, defaultValue: String): String
    fun getStringOrNull(key: String): String?
    fun putString(key: String, value: String?)

    fun getInt(key: String, defaultValue: Int): Int
    fun putInt(key: String, value: Int)

    fun getLong(key: String, defaultValue: Long): Long
    fun putLong(key: String, value: Long)

    fun getFloat(key: String, defaultValue: Float): Float
    fun putFloat(key: String, value: Float)

    fun getDouble(key: String, defaultValue: Double): Double
    fun putDouble(key: String, value: Double)

    fun getBoolean(key: String, defaultValue: Boolean): Boolean
    fun putBoolean(key: String, value: Boolean)

    fun getBytes(key: String): ByteArray?
    fun putBytes(key: String, value: ByteArray?)

    fun getStringSet(key: String, defaultValue: Set<String>): Set<String>
    fun putStringSet(key: String, value: Set<String>?)

    fun contains(key: String): Boolean
    fun getAll(): Map<String, Any?>
    fun remove(key: String)
    fun clear()
    fun flush()
    fun close() = Unit
}
