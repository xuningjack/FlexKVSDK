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
 * 存储运行模式。
 */
enum class KvMode {
    /**
     * 单进程极速模式（默认）：直接运行在底层 [com.jack.flexkv.engine.KvStorageEngine] 之上，零 IPC 损耗。
     */
    SINGLE_PROCESS,

    /**
     * 跨进程安全模式：通过内置非导出 ContentProvider 桥接至主进程统一落盘，
     * 并在多进程间同步变更通知。
     */
    MULTI_PROCESS
}
