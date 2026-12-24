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

/**
 * 批量变更编辑契约，配合 [KvStore.edit] 实现一次性多键更新与统一通知。
 */
interface KvEditor {
    fun putString(key: String, value: String?): KvEditor
    fun putInt(key: String, value: Int): KvEditor
    fun putLong(key: String, value: Long): KvEditor
    fun putFloat(key: String, value: Float): KvEditor
    fun putDouble(key: String, value: Double): KvEditor
    fun putBoolean(key: String, value: Boolean): KvEditor
    fun putBytes(key: String, value: ByteArray?): KvEditor
    fun putStringSet(key: String, value: Set<String>?): KvEditor
    fun remove(key: String): KvEditor
    fun clear(): KvEditor
}
