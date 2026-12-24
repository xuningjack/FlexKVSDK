/*
 * Copyright (c) 2026 Jack (xuningjack@126.com)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.jack.flexkv.internal

import com.jack.flexkv.KvChangeListener
import com.jack.flexkv.KvEditor
import com.jack.flexkv.KvLogger
import com.jack.flexkv.KvSerializer
import com.jack.flexkv.KvStore
import com.jack.flexkv.engine.KvStorageEngine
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
 * [KvStore] 的标准实现：将所有持久化读写委托给可插拔的 [KvStorageEngine]，
 * 并提供线程安全的细粒度 [Flow] 与 [KvChangeListener] 变更分发能力。
 */
internal class DefaultKvStore(
    private val engine: KvStorageEngine,
    private val serializer: KvSerializer,
    private val logger: KvLogger,
    private val onExternalNotify: ((storeName: String, key: String?, cleared: Boolean) -> Unit)? = null
) : KvStore {

    override val name: String get() = engine.name
    override val engineName: String get() = engine.engineName

    private data class ChangeEvent(val key: String?, val value: Any?)

    private val changeEvents = MutableSharedFlow<ChangeEvent>(
        replay = 0,
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    private val listeners = ConcurrentHashMap<String, CopyOnWriteArraySet<KvChangeListener>>()

    override fun getString(key: String, defaultValue: String): String =
        engine.getString(key, defaultValue)

    override fun getStringOrNull(key: String): String? =
        engine.getStringOrNull(key)

    override fun putString(key: String, value: String?): KvStore {
        engine.putString(key, value)
        dispatchChange(key, value)
        return this
    }

    override fun getInt(key: String, defaultValue: Int): Int =
        engine.getInt(key, defaultValue)

    override fun putInt(key: String, value: Int): KvStore {
        engine.putInt(key, value)
        dispatchChange(key, value)
        return this
    }

    override fun getLong(key: String, defaultValue: Long): Long =
        engine.getLong(key, defaultValue)

    override fun putLong(key: String, value: Long): KvStore {
        engine.putLong(key, value)
        dispatchChange(key, value)
        return this
    }

    override fun getFloat(key: String, defaultValue: Float): Float =
        engine.getFloat(key, defaultValue)

    override fun putFloat(key: String, value: Float): KvStore {
        engine.putFloat(key, value)
        dispatchChange(key, value)
        return this
    }

    override fun getDouble(key: String, defaultValue: Double): Double =
        engine.getDouble(key, defaultValue)

    override fun putDouble(key: String, value: Double): KvStore {
        engine.putDouble(key, value)
        dispatchChange(key, value)
        return this
    }

    override fun getBoolean(key: String, defaultValue: Boolean): Boolean =
        engine.getBoolean(key, defaultValue)

    override fun putBoolean(key: String, value: Boolean): KvStore {
        engine.putBoolean(key, value)
        dispatchChange(key, value)
        return this
    }

    override fun getBytes(key: String): ByteArray? =
        engine.getBytes(key)

    override fun putBytes(key: String, value: ByteArray?): KvStore {
        engine.putBytes(key, value)
        dispatchChange(key, value)
        return this
    }

    override fun getStringSet(key: String, defaultValue: Set<String>): Set<String> =
        engine.getStringSet(key, defaultValue)

    override fun putStringSet(key: String, value: Set<String>?): KvStore {
        engine.putStringSet(key, value)
        dispatchChange(key, value)
        return this
    }

    override fun <T> putObject(key: String, value: T?, serializer: KSerializer<T>): KvStore {
        if (value == null) {
            return remove(key)
        }
        val encoded = this.serializer.encodeToString(serializer, value)
        engine.putString(key, encoded)
        dispatchChange(key, value)
        return this
    }

    override fun <T> getObject(key: String, serializer: KSerializer<T>, defaultValue: T?): T? {
        val raw = engine.getStringOrNull(key) ?: return defaultValue
        return runCatching {
            this.serializer.decodeFromString(serializer, raw)
        }.onFailure { error ->
            logger.e(TAG, "Failed to decode object for store=$name, key=$key", error)
        }.getOrDefault(defaultValue)
    }

    override fun <T> putObjectList(
        key: String,
        values: List<T>,
        elementSerializer: KSerializer<T>
    ): KvStore {
        val listSerializer = ListSerializer(elementSerializer)
        val encoded = this.serializer.encodeToString(listSerializer, values)
        engine.putString(key, encoded)
        dispatchChange(key, values)
        return this
    }

    override fun <T> getObjectList(key: String, elementSerializer: KSerializer<T>): List<T> {
        val raw = engine.getStringOrNull(key) ?: return emptyList()
        val listSerializer = ListSerializer(elementSerializer)
        return runCatching {
            this.serializer.decodeFromString(listSerializer, raw)
        }.onFailure { error ->
            logger.e(TAG, "Failed to decode list for store=$name, key=$key", error)
        }.getOrDefault(emptyList())
    }

    override fun contains(key: String): Boolean = engine.contains(key)

    override fun allKeys(): Set<String> = engine.getAll().keys

    override fun getAll(): Map<String, Any?> = engine.getAll()

    override fun remove(key: String): KvStore {
        engine.remove(key)
        dispatchChange(key, null)
        return this
    }

    override fun clear(): KvStore {
        val previousKeys = engine.getAll().keys.toList()
        engine.clear()
        dispatchClear(previousKeys)
        return this
    }

    override fun flush() {
        engine.flush()
    }

    override fun edit(block: KvEditor.() -> Unit): KvStore {
        val batch = BatchEditor()
        batch.block()
        batch.applyTo(engine)
        if (batch.cleared) {
            dispatchClear(batch.previousKeysBeforeClear)
        }
        for ((key, value) in batch.modifiedKeys) {
            dispatchChange(key, value)
        }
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

    private fun dispatchChange(key: String, value: Any?) {
        changeEvents.tryEmit(ChangeEvent(key, value))
        listeners[key]?.forEach { listener ->
            listener.onChanged(name, key, value)
        }
        onExternalNotify?.invoke(name, key, false)
    }

    private fun dispatchClear(previousKeys: List<String>) {
        changeEvents.tryEmit(ChangeEvent(null, null))
        previousKeys.forEach { key ->
            listeners[key]?.forEach { listener ->
                listener.onChanged(name, key, null)
            }
        }
        onExternalNotify?.invoke(name, null, true)
    }

    private class BatchEditor : KvEditor {
        private sealed interface Op {
            data class PutString(val key: String, val value: String?) : Op
            data class PutInt(val key: String, val value: Int) : Op
            data class PutLong(val key: String, val value: Long) : Op
            data class PutFloat(val key: String, val value: Float) : Op
            data class PutDouble(val key: String, val value: Double) : Op
            data class PutBoolean(val key: String, val value: Boolean) : Op
            data class PutBytes(val key: String, val value: ByteArray?) : Op
            data class PutStringSet(val key: String, val value: Set<String>?) : Op
            data class Remove(val key: String) : Op
            data object Clear : Op
        }

        private val ops = mutableListOf<Op>()
        var cleared: Boolean = false
            private set
        var previousKeysBeforeClear: List<String> = emptyList()
            private set
        val modifiedKeys = LinkedHashMap<String, Any?>()

        override fun putString(key: String, value: String?): KvEditor = apply {
            ops += Op.PutString(key, value)
            modifiedKeys[key] = value
        }

        override fun putInt(key: String, value: Int): KvEditor = apply {
            ops += Op.PutInt(key, value)
            modifiedKeys[key] = value
        }

        override fun putLong(key: String, value: Long): KvEditor = apply {
            ops += Op.PutLong(key, value)
            modifiedKeys[key] = value
        }

        override fun putFloat(key: String, value: Float): KvEditor = apply {
            ops += Op.PutFloat(key, value)
            modifiedKeys[key] = value
        }

        override fun putDouble(key: String, value: Double): KvEditor = apply {
            ops += Op.PutDouble(key, value)
            modifiedKeys[key] = value
        }

        override fun putBoolean(key: String, value: Boolean): KvEditor = apply {
            ops += Op.PutBoolean(key, value)
            modifiedKeys[key] = value
        }

        override fun putBytes(key: String, value: ByteArray?): KvEditor = apply {
            ops += Op.PutBytes(key, value)
            modifiedKeys[key] = value
        }

        override fun putStringSet(key: String, value: Set<String>?): KvEditor = apply {
            ops += Op.PutStringSet(key, value)
            modifiedKeys[key] = value
        }

        override fun remove(key: String): KvEditor = apply {
            ops += Op.Remove(key)
            modifiedKeys[key] = null
        }

        override fun clear(): KvEditor = apply {
            ops += Op.Clear
            cleared = true
            modifiedKeys.clear()
        }

        fun applyTo(engine: KvStorageEngine) {
            for (op in ops) {
                when (op) {
                    is Op.PutString -> engine.putString(op.key, op.value)
                    is Op.PutInt -> engine.putInt(op.key, op.value)
                    is Op.PutLong -> engine.putLong(op.key, op.value)
                    is Op.PutFloat -> engine.putFloat(op.key, op.value)
                    is Op.PutDouble -> engine.putDouble(op.key, op.value)
                    is Op.PutBoolean -> engine.putBoolean(op.key, op.value)
                    is Op.PutBytes -> engine.putBytes(op.key, op.value)
                    is Op.PutStringSet -> engine.putStringSet(op.key, op.value)
                    is Op.Remove -> engine.remove(op.key)
                    Op.Clear -> {
                        if (previousKeysBeforeClear.isEmpty()) {
                            previousKeysBeforeClear = engine.getAll().keys.toList()
                        }
                        engine.clear()
                    }
                }
            }
        }
    }

    private companion object {
        const val TAG = "FlexKV.Store"
    }
}
