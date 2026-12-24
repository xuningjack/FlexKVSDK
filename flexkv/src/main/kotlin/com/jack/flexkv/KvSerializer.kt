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

import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

/**
 * 对象与集合序列化抽象契约，支持业务方按需替换序列化实现。
 */
interface KvSerializer {
    fun <T> encodeToString(serializer: KSerializer<T>, value: T): String
    fun <T> decodeFromString(serializer: KSerializer<T>, raw: String): T
}

/**
 * 默认基于 kotlinx.serialization.json 的高性能类型安全序列化器。
 */
class KotlinxKvSerializer(
    private val json: Json = DefaultJson
) : KvSerializer {

    override fun <T> encodeToString(serializer: KSerializer<T>, value: T): String {
        return json.encodeToString(serializer, value)
    }

    override fun <T> decodeFromString(serializer: KSerializer<T>, raw: String): T {
        return json.decodeFromString(serializer, raw)
    }

    companion object {
        val DefaultJson: Json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            isLenient = true
            coerceInputValues = true
        }
    }
}
