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

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import com.jack.flexkv.FlexKV
import com.jack.flexkv.KvMode
import com.jack.flexkv.KvStore

/**
 * 内部跨进程通信 ContentProvider（android:exported="false"）。
 *
 * 采用 [ContentProvider.call] + [Bundle] 进行强类型同步 IPC，避免传统 Cursor 拼接与类型丢失问题；
 * 所有数据落盘均统一委托给主进程的 [KvStore]（即当前配置的底层存储引擎）。
 */
internal class KvIpcProvider : ContentProvider() {

    override fun onCreate(): Boolean {
        val ctx = context ?: return false
        FlexKV.ensureInitialized(ctx)
        return true
    }

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val ctx = context ?: return null
        FlexKV.ensureInitialized(ctx)
        val storeName = arg?.takeIf { it.isNotEmpty() } ?: FlexKV.defaultStoreName()
        val store = FlexKV.store(storeName, KvMode.SINGLE_PROCESS)
        val bundle = extras ?: Bundle.EMPTY

        return when (method) {
            METHOD_GET -> handleGet(store, bundle)
            METHOD_PUT -> handlePut(store, bundle)
            METHOD_CONTAINS -> Bundle().apply {
                val key = bundle.getString(EXTRA_KEY) ?: ""
                putBoolean(EXTRA_VALUE, store.contains(key))
            }
            METHOD_REMOVE -> {
                bundle.getString(EXTRA_KEY)?.let { store.remove(it) }
                Bundle.EMPTY
            }
            METHOD_CLEAR -> {
                store.clear()
                Bundle.EMPTY
            }
            METHOD_FLUSH -> {
                store.flush()
                Bundle.EMPTY
            }
            METHOD_GET_ALL -> handleGetAll(store)
            METHOD_ENGINE_NAME -> Bundle().apply {
                putString(EXTRA_VALUE, store.engineName)
            }
            else -> Bundle.EMPTY
        }
    }

    private fun handleGet(store: KvStore, bundle: Bundle): Bundle {
        val key = bundle.getString(EXTRA_KEY) ?: return Bundle.EMPTY
        val type = bundle.getString(EXTRA_TYPE) ?: return Bundle.EMPTY
        return Bundle().apply {
            when (type) {
                TYPE_STRING -> {
                    val def = bundle.getString(EXTRA_DEFAULT) ?: ""
                    putString(EXTRA_VALUE, store.getString(key, def))
                }
                TYPE_STRING_NULLABLE -> {
                    val value = store.getStringOrNull(key)
                    putBoolean(EXTRA_HAS_VALUE, value != null)
                    if (value != null) putString(EXTRA_VALUE, value)
                }
                TYPE_INT -> putInt(EXTRA_VALUE, store.getInt(key, bundle.getInt(EXTRA_DEFAULT, 0)))
                TYPE_LONG -> putLong(EXTRA_VALUE, store.getLong(key, bundle.getLong(EXTRA_DEFAULT, 0L)))
                TYPE_FLOAT -> putFloat(EXTRA_VALUE, store.getFloat(key, bundle.getFloat(EXTRA_DEFAULT, 0f)))
                TYPE_DOUBLE -> putDouble(EXTRA_VALUE, store.getDouble(key, bundle.getDouble(EXTRA_DEFAULT, 0.0)))
                TYPE_BOOLEAN -> putBoolean(EXTRA_VALUE, store.getBoolean(key, bundle.getBoolean(EXTRA_DEFAULT, false)))
                TYPE_BYTES -> {
                    val bytes = store.getBytes(key)
                    putBoolean(EXTRA_HAS_VALUE, bytes != null)
                    if (bytes != null) putByteArray(EXTRA_VALUE, bytes)
                }
                TYPE_STRING_SET -> {
                    val defList = bundle.getStringArrayList(EXTRA_DEFAULT)?.toSet() ?: emptySet()
                    val set = store.getStringSet(key, defList)
                    putStringArrayList(EXTRA_VALUE, ArrayList(set))
                }
            }
        }
    }

    private fun handlePut(store: KvStore, bundle: Bundle): Bundle {
        val key = bundle.getString(EXTRA_KEY) ?: return Bundle.EMPTY
        val type = bundle.getString(EXTRA_TYPE) ?: return Bundle.EMPTY
        when (type) {
            TYPE_STRING -> {
                val value = if (bundle.getBoolean(EXTRA_HAS_VALUE, false)) {
                    bundle.getString(EXTRA_VALUE)
                } else {
                    null
                }
                store.putString(key, value)
            }
            TYPE_INT -> store.putInt(key, bundle.getInt(EXTRA_VALUE))
            TYPE_LONG -> store.putLong(key, bundle.getLong(EXTRA_VALUE))
            TYPE_FLOAT -> store.putFloat(key, bundle.getFloat(EXTRA_VALUE))
            TYPE_DOUBLE -> store.putDouble(key, bundle.getDouble(EXTRA_VALUE))
            TYPE_BOOLEAN -> store.putBoolean(key, bundle.getBoolean(EXTRA_VALUE))
            TYPE_BYTES -> {
                val bytes = if (bundle.getBoolean(EXTRA_HAS_VALUE, false)) {
                    bundle.getByteArray(EXTRA_VALUE)
                } else {
                    null
                }
                store.putBytes(key, bytes)
            }
            TYPE_STRING_SET -> {
                val set = if (bundle.getBoolean(EXTRA_HAS_VALUE, false)) {
                    bundle.getStringArrayList(EXTRA_VALUE)?.toSet()
                } else {
                    null
                }
                store.putStringSet(key, set)
            }
        }
        return Bundle.EMPTY
    }

    private fun handleGetAll(store: KvStore): Bundle {
        val all = store.getAll()
        return Bundle().apply {
            val keys = ArrayList<String>(all.size)
            for ((k, v) in all) {
                keys.add(k)
                when (v) {
                    is String -> putString("v:$k", v)
                    is Int -> putInt("v:$k", v)
                    is Long -> putLong("v:$k", v)
                    is Float -> putFloat("v:$k", v)
                    is Double -> putDouble("v:$k", v)
                    is Boolean -> putBoolean("v:$k", v)
                    is ByteArray -> putByteArray("v:$k", v)
                    is Set<*> -> putStringArrayList("v:$k", ArrayList(v.filterIsInstance<String>()))
                }
            }
            putStringArrayList(EXTRA_ALL_KEYS, keys)
        }
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = 0

    companion object {
        const val METHOD_GET = "kv_get"
        const val METHOD_PUT = "kv_put"
        const val METHOD_CONTAINS = "kv_contains"
        const val METHOD_REMOVE = "kv_remove"
        const val METHOD_CLEAR = "kv_clear"
        const val METHOD_FLUSH = "kv_flush"
        const val METHOD_GET_ALL = "kv_get_all"
        const val METHOD_ENGINE_NAME = "kv_engine_name"

        const val EXTRA_KEY = "key"
        const val EXTRA_TYPE = "type"
        const val EXTRA_VALUE = "value"
        const val EXTRA_DEFAULT = "default"
        const val EXTRA_HAS_VALUE = "has_value"
        const val EXTRA_ALL_KEYS = "all_keys"

        const val TYPE_STRING = "string"
        const val TYPE_STRING_NULLABLE = "string_nullable"
        const val TYPE_INT = "int"
        const val TYPE_LONG = "long"
        const val TYPE_FLOAT = "float"
        const val TYPE_DOUBLE = "double"
        const val TYPE_BOOLEAN = "boolean"
        const val TYPE_BYTES = "bytes"
        const val TYPE_STRING_SET = "string_set"

        const val PARAM_KEY = "key"
        const val PARAM_CLEARED = "cleared"

        fun authority(context: Context): String = "${context.packageName}.flexkv.provider"

        fun baseUri(context: Context): Uri = Uri.Builder()
            .scheme("content")
            .authority(authority(context))
            .build()

        fun storeUri(context: Context, storeName: String): Uri = Uri.Builder()
            .scheme("content")
            .authority(authority(context))
            .appendPath(storeName)
            .build()

        fun notifyUri(context: Context, storeName: String, key: String?, cleared: Boolean): Uri {
            val builder = Uri.Builder()
                .scheme("content")
                .authority(authority(context))
                .appendPath(storeName)
            if (cleared) {
                builder.appendQueryParameter(PARAM_CLEARED, "true")
            } else if (key != null) {
                builder.appendQueryParameter(PARAM_KEY, key)
            }
            return builder.build()
        }
    }
}
