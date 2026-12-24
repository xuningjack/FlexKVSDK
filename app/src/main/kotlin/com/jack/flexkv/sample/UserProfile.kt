/*
 * Copyright (c) 2026 Jack (xuningjack@126.com)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.jack.flexkv.sample

import kotlinx.serialization.Serializable

/**
 * 示例业务数据模型，演示 FlexKVSDK 强类型对象与列表原子存取能力。
 */
@Serializable
data class UserProfile(
    val id: Long,
    val name: String,
    val role: String,
    val verified: Boolean = true
)
