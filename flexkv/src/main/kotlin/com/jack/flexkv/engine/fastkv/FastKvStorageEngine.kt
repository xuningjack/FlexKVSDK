/*
 * Copyright (c) 2026 Jack (xuningjack@126.com)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.jack.flexkv.engine.fastkv

import com.jack.flexkv.KvLogger
import com.jack.flexkv.engine.KvEngineFactory
import com.jack.flexkv.engine.KvStorageEngine
import io.fastkv.FastKV
import io.fastkv.FastKVConfig
import io.fastkv.interfaces.FastLogger
import java.io.File

/**
 * 基于 FastKV 3.0.1（纯 JVM mmap + 双写 CRC 防损）的底层存储引擎实现。
 *
 * 刻意声明为 internal，仅通过 [KvStorageEngine] 与 [KvEngineFactory] SPI 对外提供服务，
 * 确保业务层彻底无感知；未来替换更优存储引擎时，业务侧零改动。
 */
internal class FastKvStorageEngine(
    storageDir: File,
    override val name: String
) : KvStorageEngine {

    override val engineName: String = "FastKV"

    private val fastKv: FastKV

    init {
        if (!storageDir.exists()) {
            storageDir.mkdirs()
        }
        fastKv = FastKV.Builder(storageDir.absolutePath, name).build()
    }

    override fun getString(key: String, defaultValue: String): String =
        fastKv.getString(key, defaultValue) ?: defaultValue

    override fun getStringOrNull(key: String): String? =
        fastKv.getString(key, null)

    override fun putString(key: String, value: String?) {
        fastKv.putString(key, value)
    }

    override fun getInt(key: String, defaultValue: Int): Int =
        fastKv.getInt(key, defaultValue)

    override fun putInt(key: String, value: Int) {
        fastKv.putInt(key, value)
    }

    override fun getLong(key: String, defaultValue: Long): Long =
        fastKv.getLong(key, defaultValue)

    override fun putLong(key: String, value: Long) {
        fastKv.putLong(key, value)
    }

    override fun getFloat(key: String, defaultValue: Float): Float =
        fastKv.getFloat(key, defaultValue)

    override fun putFloat(key: String, value: Float) {
        fastKv.putFloat(key, value)
    }

    override fun getDouble(key: String, defaultValue: Double): Double =
        fastKv.getDouble(key, defaultValue)

    override fun putDouble(key: String, value: Double) {
        fastKv.putDouble(key, value)
    }

    override fun getBoolean(key: String, defaultValue: Boolean): Boolean =
        fastKv.getBoolean(key, defaultValue)

    override fun putBoolean(key: String, value: Boolean) {
        fastKv.putBoolean(key, value)
    }

    override fun getBytes(key: String): ByteArray? =
        fastKv.getArray(key, null)?.copyOf()

    override fun putBytes(key: String, value: ByteArray?) {
        fastKv.putArray(key, value?.copyOf())
    }

    override fun getStringSet(key: String, defaultValue: Set<String>): Set<String> {
        val raw = fastKv.getStringSet(key, null) ?: return defaultValue
        return HashSet(raw)
    }

    override fun putStringSet(key: String, value: Set<String>?) {
        fastKv.putStringSet(key, value?.let { HashSet(it) })
    }

    override fun contains(key: String): Boolean = fastKv.contains(key)

    override fun getAll(): Map<String, Any?> = HashMap(fastKv.all)

    override fun remove(key: String) {
        fastKv.remove(key)
    }

    override fun clear() {
        fastKv.clear()
    }

    override fun flush() {
        fastKv.force()
    }

    override fun close() {
        fastKv.close()
    }
}

/**
 * 默认 FastKV 引擎工厂实现（internal 封装，业务层仅通过 [com.jack.flexkv.KvConfig] 间接使用）。
 */
internal class FastKvEngineFactory : KvEngineFactory {
    override fun create(storageDir: File, name: String): KvStorageEngine {
        return FastKvStorageEngine(storageDir, name)
    }

    companion object {
        fun configureLogger(logger: KvLogger) {
            FastKVConfig.setLogger(object : FastLogger {
                override fun i(name: String, message: String) {
                    logger.d("FlexKV.FastKV[$name]", message)
                }

                override fun w(name: String, e: Exception) {
                    logger.w("FlexKV.FastKV[$name]", e.message ?: "FastKV warning", e)
                }

                override fun e(name: String, e: Exception) {
                    logger.e("FlexKV.FastKV[$name]", e.message ?: "FastKV error", e)
                }
            })
        }
    }
}
