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

/**
 * 底层存储引擎工厂 SPI。
 */
fun interface KvEngineFactory {
    /**
     * 为指定存储目录 [storageDir] 与命名空间 [name] 创建底层存储引擎实例。
     */
    fun create(storageDir: File, name: String): KvStorageEngine
}
