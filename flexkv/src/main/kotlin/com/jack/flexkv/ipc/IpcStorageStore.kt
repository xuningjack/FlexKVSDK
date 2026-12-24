/*
 * Copyright (c) 2026 Jack (xuningjack@126.com)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.jack.flexkv.ipc

import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import com.jack.flexkv.KvChangeListener
import com.jack.flexkv.KvEditor
import com.jack.flexkv.KvLogger
import com.jack.flexkv.KvSerializer
import com.jack.flexkv.KvStore
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArraySet

/**
 * 跨进程模式 ([com.jack.flexkv.KvMode.MULTI_PROCESS]) 下的 [KvStore] 实现。
 *
 * 通过 [KvIpcProvider] 统一委托主进程底层存储引擎落盘，并通过 [ContentObserver] 接收多进程实时变更广播。
 */
internal class IpcStorageStore(
    private val appContext: Context,
    override val name: String,
    private val serializer: KvSerializer,
    private val logger: KvLogger
) : KvStore {

    override val engineName: String
        get() {
            val remote = callProvider(KvIpcProvider.METHOD_ENGINE_NAME, Bundle.EMPTY)
                ?.getString(KvIpcProvider.EXTRA_VALUE)
                ?: "Unknown"
            return "IPC->$remote"
        }

    private data class IpcChangeEvent(val key: String?)

    private val changeEvents = MutableSharedFlow<IpcChangeEvent>(
        replay = 0,
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    private val listeners = ConcurrentHashMap<String, CopyOnWriteArraySet<KvChangeListener>>()

    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean, uri: Uri?) {
            if (uri == null) return
            val cleared = uri.getQueryParameter(KvIpcProvider.PARAM_CLEARED) == "true"
            val key = uri.getQueryParameter(KvIpcProvider.PARAM_KEY)
            if (cleared) {
                changeEvents.tryEmit(IpcChangeEvent(null))
                listeners.forEach { (k, set) ->
                    set.forEach { it.onChanged(name, k, null) }
                }
            } else if (key != null) {
                changeEvents.tryEmit(IpcChangeEvent(key))
                listeners[key]?.forEach { listener ->
                    listener.onChanged(name, key, null)
                }
            }
        }
    }

    init {
        runCatching {
            appContext.contentResolver.registerContentObserver(
                KvIpcProvider.storeUri(appContext, name),
                true,
                observer
            )
        }.onFailure { error ->
            logger.w(TAG, "Failed to register ContentObserver for store=$name", error)
        }
    }

    override fun getString(key: String, defaultValue: String): String {
        val res = callProvider(
            KvIpcProvider.METHOD_GET,
            Bundle().apply {
                putString(KvIpcProvider.EXTRA_KEY, key)
                putString(KvIpcProvider.EXTRA_TYPE, KvIpcProvider.TYPE_STRING)
                putString(KvIpcProvider.EXTRA_DEFAULT, defaultValue)
            }
        )
        return res?.getString(KvIpcProvider.EXTRA_VALUE) ?: defaultValue
    }

    override fun getStringOrNull(key: String): String? {
        val res = callProvider(
            KvIpcProvider.METHOD_GET,
            Bundle().apply {
                putString(KvIpcProvider.EXTRA_KEY, key)
                putString(KvIpcProvider.EXTRA_TYPE, KvIpcProvider.TYPE_STRING_NULLABLE)
            }
        ) ?: return null
        return if (res.getBoolean(KvIpcProvider.EXTRA_HAS_VALUE, false)) {
            res.getString(KvIpcProvider.EXTRA_VALUE)
        } else {
            null
        }
    }

    override fun putString(key: String, value: String?): KvStore {
        callProvider(
            KvIpcProvider.METHOD_PUT,
            Bundle().apply {
                putString(KvIpcProvider.EXTRA_KEY, key)
                putString(KvIpcProvider.EXTRA_TYPE, KvIpcProvider.TYPE_STRING)
                putBoolean(KvIpcProvider.EXTRA_HAS_VALUE, value != null)
                if (value != null) putString(KvIpcProvider.EXTRA_VALUE, value)
            }
        )
        return this
    }

    override fun getInt(key: String, defaultValue: Int): Int {
        val res = callProvider(
            KvIpcProvider.METHOD_GET,
            Bundle().apply {
                putString(KvIpcProvider.EXTRA_KEY, key)
                putString(KvIpcProvider.EXTRA_TYPE, KvIpcProvider.TYPE_INT)
                putInt(KvIpcProvider.EXTRA_DEFAULT, defaultValue)
            }
        )
        return res?.getInt(KvIpcProvider.EXTRA_VALUE, defaultValue) ?: defaultValue
    }

    override fun putInt(key: String, value: Int): KvStore {
        callProvider(
            KvIpcProvider.METHOD_PUT,
            Bundle().apply {
                putString(KvIpcProvider.EXTRA_KEY, key)
                putString(KvIpcProvider.EXTRA_TYPE, KvIpcProvider.TYPE_INT)
                putInt(KvIpcProvider.EXTRA_VALUE, value)
            }
        )
        return this
    }

    override fun getLong(key: String, defaultValue: Long): Long {
        val res = callProvider(
            KvIpcProvider.METHOD_GET,
            Bundle().apply {
                putString(KvIpcProvider.EXTRA_KEY, key)
                putString(KvIpcProvider.EXTRA_TYPE, KvIpcProvider.TYPE_LONG)
                putLong(KvIpcProvider.EXTRA_DEFAULT, defaultValue)
            }
        )
        return res?.getLong(KvIpcProvider.EXTRA_VALUE, defaultValue) ?: defaultValue
    }

    override fun putLong(key: String, value: Long): KvStore {
        callProvider(
            KvIpcProvider.METHOD_PUT,
            Bundle().apply {
                putString(KvIpcProvider.EXTRA_KEY, key)
                putString(KvIpcProvider.EXTRA_TYPE, KvIpcProvider.TYPE_LONG)
                putLong(KvIpcProvider.EXTRA_VALUE, value)
            }
        )
        return this
    }

    override fun getFloat(key: String, defaultValue: Float): Float {
        val res = callProvider(
            KvIpcProvider.METHOD_GET,
            Bundle().apply {
                putString(KvIpcProvider.EXTRA_KEY, key)
                putString(KvIpcProvider.EXTRA_TYPE, KvIpcProvider.TYPE_FLOAT)
                putFloat(KvIpcProvider.EXTRA_DEFAULT, defaultValue)
            }
        )
        return res?.getFloat(KvIpcProvider.EXTRA_VALUE, defaultValue) ?: defaultValue
    }

    override fun putFloat(key: String, value: Float): KvStore {
        callProvider(
            KvIpcProvider.METHOD_PUT,
            Bundle().apply {
                putString(KvIpcProvider.EXTRA_KEY, key)
                putString(KvIpcProvider.EXTRA_TYPE, KvIpcProvider.TYPE_FLOAT)
                putFloat(KvIpcProvider.EXTRA_VALUE, value)
            }
        )
        return this
    }

    override fun getDouble(key: String, defaultValue: Double): Double {
        val res = callProvider(
            KvIpcProvider.METHOD_GET,
            Bundle().apply {
                putString(KvIpcProvider.EXTRA_KEY, key)
                putString(KvIpcProvider.EXTRA_TYPE, KvIpcProvider.TYPE_DOUBLE)
                putDouble(KvIpcProvider.EXTRA_DEFAULT, defaultValue)
            }
        )
        return res?.getDouble(KvIpcProvider.EXTRA_VALUE, defaultValue) ?: defaultValue
    }

    override fun putDouble(key: String, value: Double): KvStore {
        callProvider(
            KvIpcProvider.METHOD_PUT,
            Bundle().apply {
                putString(KvIpcProvider.EXTRA_KEY, key)
                putString(KvIpcProvider.EXTRA_TYPE, KvIpcProvider.TYPE_DOUBLE)
                putDouble(KvIpcProvider.EXTRA_VALUE, value)
            }
        )
        return this
    }

    override fun getBoolean(key: String, defaultValue: Boolean): Boolean {
        val res = callProvider(
            KvIpcProvider.METHOD_GET,
            Bundle().apply {
                putString(KvIpcProvider.EXTRA_KEY, key)
                putString(KvIpcProvider.EXTRA_TYPE, KvIpcProvider.TYPE_BOOLEAN)
                putBoolean(KvIpcProvider.EXTRA_DEFAULT, defaultValue)
            }
        )
        return res?.getBoolean(KvIpcProvider.EXTRA_VALUE, defaultValue) ?: defaultValue
    }

    override fun putBoolean(key: String, value: Boolean): KvStore {
        callProvider(
            KvIpcProvider.METHOD_PUT,
            Bundle().apply {
                putString(KvIpcProvider.EXTRA_KEY, key)
                putString(KvIpcProvider.EXTRA_TYPE, KvIpcProvider.TYPE_BOOLEAN)
                putBoolean(KvIpcProvider.EXTRA_VALUE, value)
            }
        )
        return this
    }

    override fun getBytes(key: String): ByteArray? {
        val res = callProvider(
            KvIpcProvider.METHOD_GET,
            Bundle().apply {
                putString(KvIpcProvider.EXTRA_KEY, key)
                putString(KvIpcProvider.EXTRA_TYPE, KvIpcProvider.TYPE_BYTES)
            }
        ) ?: return null
        return if (res.getBoolean(KvIpcProvider.EXTRA_HAS_VALUE, false)) {
            res.getByteArray(KvIpcProvider.EXTRA_VALUE)
        } else {
            null
        }
    }

    override fun putBytes(key: String, value: ByteArray?): KvStore {
        callProvider(
            KvIpcProvider.METHOD_PUT,
            Bundle().apply {
                putString(KvIpcProvider.EXTRA_KEY, key)
                putString(KvIpcProvider.EXTRA_TYPE, KvIpcProvider.TYPE_BYTES)
                putBoolean(KvIpcProvider.EXTRA_HAS_VALUE, value != null)
                if (value != null) putByteArray(KvIpcProvider.EXTRA_VALUE, value)
            }
        )
        return this
    }

    override fun getStringSet(key: String, defaultValue: Set<String>): Set<String> {
        val res = callProvider(
            KvIpcProvider.METHOD_GET,
            Bundle().apply {
                putString(KvIpcProvider.EXTRA_KEY, key)
                putString(KvIpcProvider.EXTRA_TYPE, KvIpcProvider.TYPE_STRING_SET)
                putStringArrayList(KvIpcProvider.EXTRA_DEFAULT, ArrayList(defaultValue))
            }
        )
        return res?.getStringArrayList(KvIpcProvider.EXTRA_VALUE)?.toSet() ?: defaultValue
    }

    override fun putStringSet(key: String, value: Set<String>?): KvStore {
        callProvider(
            KvIpcProvider.METHOD_PUT,
            Bundle().apply {
                putString(KvIpcProvider.EXTRA_KEY, key)
                putString(KvIpcProvider.EXTRA_TYPE, KvIpcProvider.TYPE_STRING_SET)
                putBoolean(KvIpcProvider.EXTRA_HAS_VALUE, value != null)
                if (value != null) putStringArrayList(KvIpcProvider.EXTRA_VALUE, ArrayList(value))
            }
        )
        return this
    }

    override fun <T> putObject(key: String, value: T?, serializer: KSerializer<T>): KvStore {
        if (value == null) return remove(key)
        return putString(key, this.serializer.encodeToString(serializer, value))
    }

    override fun <T> getObject(key: String, serializer: KSerializer<T>, defaultValue: T?): T? {
        val raw = getStringOrNull(key) ?: return defaultValue
        return runCatching {
            this.serializer.decodeFromString(serializer, raw)
        }.onFailure { error ->
            logger.e(TAG, "Failed to decode IPC object for store=$name, key=$key", error)
        }.getOrDefault(defaultValue)
    }

    override fun <T> putObjectList(
        key: String,
        values: List<T>,
        elementSerializer: KSerializer<T>
    ): KvStore {
        val encoded = this.serializer.encodeToString(ListSerializer(elementSerializer), values)
        return putString(key, encoded)
    }

    override fun <T> getObjectList(key: String, elementSerializer: KSerializer<T>): List<T> {
        val raw = getStringOrNull(key) ?: return emptyList()
        return runCatching {
            this.serializer.decodeFromString(ListSerializer(elementSerializer), raw)
        }.onFailure { error ->
            logger.e(TAG, "Failed to decode IPC list for store=$name, key=$key", error)
        }.getOrDefault(emptyList())
    }

    override fun contains(key: String): Boolean {
        val res = callProvider(
            KvIpcProvider.METHOD_CONTAINS,
            Bundle().apply { putString(KvIpcProvider.EXTRA_KEY, key) }
        )
        return res?.getBoolean(KvIpcProvider.EXTRA_VALUE, false) ?: false
    }

    override fun allKeys(): Set<String> = getAll().keys

    @Suppress("DEPRECATION")
    override fun getAll(): Map<String, Any?> {
        val res = callProvider(KvIpcProvider.METHOD_GET_ALL, Bundle.EMPTY) ?: return emptyMap()
        val keys = res.getStringArrayList(KvIpcProvider.EXTRA_ALL_KEYS) ?: return emptyMap()
        val result = LinkedHashMap<String, Any?>(keys.size)
        for (k in keys) {
            result[k] = res.get("v:$k")
        }
        return result
    }

    override fun remove(key: String): KvStore {
        callProvider(
            KvIpcProvider.METHOD_REMOVE,
            Bundle().apply { putString(KvIpcProvider.EXTRA_KEY, key) }
        )
        return this
    }

    override fun clear(): KvStore {
        callProvider(KvIpcProvider.METHOD_CLEAR, Bundle.EMPTY)
        return this
    }

    override fun flush() {
        callProvider(KvIpcProvider.METHOD_FLUSH, Bundle.EMPTY)
    }

    override fun edit(block: KvEditor.() -> Unit): KvStore {
        val editor = object : KvEditor {
            override fun putString(key: String, value: String?): KvEditor = apply { this@IpcStorageStore.putString(key, value) }
            override fun putInt(key: String, value: Int): KvEditor = apply { this@IpcStorageStore.putInt(key, value) }
            override fun putLong(key: String, value: Long): KvEditor = apply { this@IpcStorageStore.putLong(key, value) }
            override fun putFloat(key: String, value: Float): KvEditor = apply { this@IpcStorageStore.putFloat(key, value) }
            override fun putDouble(key: String, value: Double): KvEditor = apply { this@IpcStorageStore.putDouble(key, value) }
            override fun putBoolean(key: String, value: Boolean): KvEditor = apply { this@IpcStorageStore.putBoolean(key, value) }
            override fun putBytes(key: String, value: ByteArray?): KvEditor = apply { this@IpcStorageStore.putBytes(key, value) }
            override fun putStringSet(key: String, value: Set<String>?): KvEditor = apply { this@IpcStorageStore.putStringSet(key, value) }
            override fun remove(key: String): KvEditor = apply { this@IpcStorageStore.remove(key) }
            override fun clear(): KvEditor = apply { this@IpcStorageStore.clear() }
        }
        editor.block()
        return this
    }

    override fun observeKey(key: String): Flow<Unit> = flow {
        emit(Unit)
        changeEvents.collect { event ->
            if (event.key == null || event.key == key) {
                emit(Unit)
            }
        }
    }

    override fun observeString(key: String, defaultValue: String): Flow<String> =
        observeKey(key).map { getString(key, defaultValue) }.distinctUntilChanged()

    override fun observeInt(key: String, defaultValue: Int): Flow<Int> =
        observeKey(key).map { getInt(key, defaultValue) }.distinctUntilChanged()

    override fun observeLong(key: String, defaultValue: Long): Flow<Long> =
        observeKey(key).map { getLong(key, defaultValue) }.distinctUntilChanged()

    override fun observeFloat(key: String, defaultValue: Float): Flow<Float> =
        observeKey(key).map { getFloat(key, defaultValue) }.distinctUntilChanged()

    override fun observeDouble(key: String, defaultValue: Double): Flow<Double> =
        observeKey(key).map { getDouble(key, defaultValue) }.distinctUntilChanged()

    override fun observeBoolean(key: String, defaultValue: Boolean): Flow<Boolean> =
        observeKey(key).map { getBoolean(key, defaultValue) }.distinctUntilChanged()

    override fun registerListener(key: String, listener: KvChangeListener) {
        listeners.computeIfAbsent(key) { CopyOnWriteArraySet() }.add(listener)
    }

    override fun unregisterListener(key: String, listener: KvChangeListener) {
        val set = listeners[key] ?: return
        set.remove(listener)
        if (set.isEmpty()) {
            listeners.remove(key, set)
        }
    }

    private fun callProvider(method: String, extras: Bundle): Bundle? {
        return runCatching {
            appContext.contentResolver.call(
                KvIpcProvider.baseUri(appContext),
                method,
                name,
                extras
            )
        }.onFailure { error ->
            logger.e(TAG, "IPC call failed: method=$method, store=$name", error)
        }.getOrNull()
    }

    private companion object {
        const val TAG = "FlexKV.IPC"
    }
}
