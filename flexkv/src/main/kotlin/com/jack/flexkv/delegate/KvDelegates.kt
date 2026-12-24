/*
 * Copyright (c) 2026 Jack (xuningjack@126.com)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.jack.flexkv.delegate

import com.jack.flexkv.KvStore
import kotlinx.serialization.KSerializer
import kotlinx.serialization.serializer
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/**
 * Kotlin 属性委托扩展，基于 [KvStore] 接口提供声明式键值读写。
 */
fun KvStore.string(
    key: String? = null,
    defaultValue: String = ""
): ReadWriteProperty<Any?, String> = object : ReadWriteProperty<Any?, String> {
    override fun getValue(thisRef: Any?, property: KProperty<*>): String =
        getString(key ?: property.name, defaultValue)

    override fun setValue(thisRef: Any?, property: KProperty<*>, value: String) {
        putString(key ?: property.name, value)
    }
}

fun KvStore.int(
    key: String? = null,
    defaultValue: Int = 0
): ReadWriteProperty<Any?, Int> = object : ReadWriteProperty<Any?, Int> {
    override fun getValue(thisRef: Any?, property: KProperty<*>): Int =
        getInt(key ?: property.name, defaultValue)

    override fun setValue(thisRef: Any?, property: KProperty<*>, value: Int) {
        putInt(key ?: property.name, value)
    }
}

fun KvStore.long(
    key: String? = null,
    defaultValue: Long = 0L
): ReadWriteProperty<Any?, Long> = object : ReadWriteProperty<Any?, Long> {
    override fun getValue(thisRef: Any?, property: KProperty<*>): Long =
        getLong(key ?: property.name, defaultValue)

    override fun setValue(thisRef: Any?, property: KProperty<*>, value: Long) {
        putLong(key ?: property.name, value)
    }
}

fun KvStore.float(
    key: String? = null,
    defaultValue: Float = 0f
): ReadWriteProperty<Any?, Float> = object : ReadWriteProperty<Any?, Float> {
    override fun getValue(thisRef: Any?, property: KProperty<*>): Float =
        getFloat(key ?: property.name, defaultValue)

    override fun setValue(thisRef: Any?, property: KProperty<*>, value: Float) {
        putFloat(key ?: property.name, value)
    }
}

fun KvStore.double(
    key: String? = null,
    defaultValue: Double = 0.0
): ReadWriteProperty<Any?, Double> = object : ReadWriteProperty<Any?, Double> {
    override fun getValue(thisRef: Any?, property: KProperty<*>): Double =
        getDouble(key ?: property.name, defaultValue)

    override fun setValue(thisRef: Any?, property: KProperty<*>, value: Double) {
        putDouble(key ?: property.name, value)
    }
}

fun KvStore.boolean(
    key: String? = null,
    defaultValue: Boolean = false
): ReadWriteProperty<Any?, Boolean> = object : ReadWriteProperty<Any?, Boolean> {
    override fun getValue(thisRef: Any?, property: KProperty<*>): Boolean =
        getBoolean(key ?: property.name, defaultValue)

    override fun setValue(thisRef: Any?, property: KProperty<*>, value: Boolean) {
        putBoolean(key ?: property.name, value)
    }
}

fun KvStore.stringSet(
    key: String? = null,
    defaultValue: Set<String> = emptySet()
): ReadWriteProperty<Any?, Set<String>> = object : ReadWriteProperty<Any?, Set<String>> {
    override fun getValue(thisRef: Any?, property: KProperty<*>): Set<String> =
        getStringSet(key ?: property.name, defaultValue)

    override fun setValue(thisRef: Any?, property: KProperty<*>, value: Set<String>) {
        putStringSet(key ?: property.name, value)
    }
}

fun <T> KvStore.objectValue(
    serializer: KSerializer<T>,
    key: String? = null,
    defaultValue: T? = null
): ReadWriteProperty<Any?, T?> = object : ReadWriteProperty<Any?, T?> {
    override fun getValue(thisRef: Any?, property: KProperty<*>): T? =
        getObject(key ?: property.name, serializer, defaultValue)

    override fun setValue(thisRef: Any?, property: KProperty<*>, value: T?) {
        putObject(key ?: property.name, value, serializer)
    }
}

inline fun <reified T> KvStore.model(
    key: String? = null,
    defaultValue: T? = null
): ReadWriteProperty<Any?, T?> = objectValue(serializer(), key, defaultValue)
