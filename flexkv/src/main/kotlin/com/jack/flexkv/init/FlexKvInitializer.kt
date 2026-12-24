/*
 * Copyright (c) 2026 Jack (xuningjack@126.com)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */
package com.jack.flexkv.init

import android.content.Context
import androidx.startup.Initializer
import com.jack.flexkv.FlexKV

/**
 * Jetpack App Startup 自动初始化器：宿主 App 无需在 Application.onCreate 手动初始化即可开箱使用 FlexKVSDK。
 */
class FlexKvInitializer : Initializer<Unit> {

    override fun create(context: Context) {
        FlexKV.ensureInitialized(context)
    }

    override fun dependencies(): List<Class<out Initializer<*>>> = emptyList()
}
