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
 * 键值变更监听器（适用于非协程调用场景）。
 */
fun interface KvChangeListener {
    /**
     * 当指定 [key] 的值发生变化或被删除（[newValue] 为 null）时触发回调。
     */
    fun onChanged(storeName: String, key: String, newValue: Any?)
}
