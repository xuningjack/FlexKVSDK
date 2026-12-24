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

import com.jack.flexkv.engine.KvEngineFactory
import com.jack.flexkv.engine.fastkv.FastKvEngineFactory
import java.io.File

/**
 * FlexKVSDK 全局初始化配置。
 *
 * @property defaultStoreName 默认存储分片名称。
 * @property storageDir 自定义底层文件目录；为 null 时默认写入应用私有目录 `files/flexkv_store`。
 * @property useDeviceProtectedStorage 为 true 时使用 Android 7.0+ Direct Boot 设备保护存储区，
 *                                     确保开机未解锁阶段的后台组件也可安全读写。
 * @property engineFactory 可插拔存储引擎工厂，默认使用内部 FastKV 实现；
 *                         未来替换为更优引擎时仅需替换此处默认工厂，业务层零改动。
 * @property serializer 对象与集合序列化器，默认基于 kotlinx.serialization.json。
 * @property logger 日志输出实现。
 * @property enableDebugLog 是否开启调试日志。
 */
data class KvConfig(
    val defaultStoreName: String = DEFAULT_STORE_NAME,
    val storageDir: File? = null,
    val useDeviceProtectedStorage: Boolean = false,
    val engineFactory: KvEngineFactory = defaultEngineFactory(),
    val serializer: KvSerializer = KotlinxKvSerializer(),
    val logger: KvLogger? = null,
    val enableDebugLog: Boolean = false
) {
    companion object {
        const val DEFAULT_STORE_NAME: String = "flexkv_default"

        /**
         * 底层默认存储引擎唯一切换入口。
         */
        fun defaultEngineFactory(): KvEngineFactory = FastKvEngineFactory()
    }
}
