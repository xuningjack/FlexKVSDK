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

import android.os.Bundle
import android.widget.Button
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jack.flexkv.FlexKV
import com.jack.flexkv.KvMode
import com.jack.flexkv.KvStore
import com.jack.flexkv.delegate.int
import com.jack.flexkv.delegate.string
import com.jack.flexkv.getModel
import com.jack.flexkv.getModelList
import com.jack.flexkv.putModel
import com.jack.flexkv.putModelList
import kotlinx.coroutines.launch
import kotlin.system.measureNanoTime

/**
 * 业务层声明式配置封装示例：仅依赖 [KvStore] 接口。
 */
private class DemoPrefs(val store: KvStore) {
    var userName: String by store.string(KEY_USER_NAME, "Jack")
    var clickCount: Int by store.int(KEY_CLICK_COUNT, 0)

    companion object {
        const val KEY_USER_NAME = "user_name"
        const val KEY_CLICK_COUNT = "click_count"
        const val KEY_PROFILE = "user_profile"
        const val KEY_TEAM_LIST = "team_list"
    }
}

/**
 * FlexKVSDK 示例页面：100% 仅面向 com.jack.flexkv 接口层编程，完全无感知底层存储引擎。
 */
class MainActivity : AppCompatActivity() {

    private val prefs: DemoPrefs by lazy { DemoPrefs(FlexKV.defaultStore()) }
    private val ipcStore: KvStore by lazy { FlexKV.store("ipc_demo", KvMode.MULTI_PROCESS) }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val root = findViewById<ScrollView>(R.id.rootContainer)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        val tvFlowCounter = findViewById<TextView>(R.id.tvFlowCounter)
        val tvStatus = findViewById<TextView>(R.id.tvStatus)

        if (!prefs.store.contains(DemoPrefs.KEY_USER_NAME)) {
            prefs.userName = "Jack"
        }
        tvStatus.text = buildSummary("应用已通过 Jetpack App Startup 自动初始化")

        // Kotlin Flow 响应式监听 click_count 实时变化
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                prefs.store.observeInt(DemoPrefs.KEY_CLICK_COUNT, 0).collect { count ->
                    tvFlowCounter.text = "Flow 实时监听计数：$count（用户：${prefs.userName}）"
                }
            }
        }

        // 属性委托递增
        findViewById<Button>(R.id.btnIncrement).setOnClickListener {
            prefs.clickCount += 1
            tvStatus.text = buildSummary("属性委托更新 clickCount = ${prefs.clickCount}")
        }

        // 强类型对象与对象列表原子存取
        findViewById<Button>(R.id.btnSaveModels).setOnClickListener {
            val profile = UserProfile(id = 1001L, name = prefs.userName, role = "Architect")
            val team = listOf(
                profile,
                UserProfile(id = 1002L, name = "Android16", role = "CoreEngine")
            )
            prefs.store.putModel(DemoPrefs.KEY_PROFILE, profile)
            prefs.store.putModelList(DemoPrefs.KEY_TEAM_LIST, team)

            val loadedProfile = prefs.store.getModel<UserProfile>(DemoPrefs.KEY_PROFILE)
            val loadedTeam = prefs.store.getModelList<UserProfile>(DemoPrefs.KEY_TEAM_LIST)
            tvStatus.text = buildSummary(
                "单对象读取：$loadedProfile\n列表读取（共 ${loadedTeam.size} 项）：$loadedTeam"
            )
        }

        // 跨进程 IPC 模式读写演示
        findViewById<Button>(R.id.btnIpcTest).setOnClickListener {
            val timestamp = System.currentTimeMillis()
            ipcStore.putLong("ipc_ts", timestamp)
            val readBack = ipcStore.getLong("ipc_ts", -1L)
            tvStatus.text = buildSummary(
                "IPC 引擎：${ipcStore.engineName}\n跨进程写入并回读时间戳：$readBack"
            )
        }

        // 1000 次连续读写微基准测速
        findViewById<Button>(R.id.btnBenchmark).setOnClickListener {
            val benchStore = FlexKV.store("benchmark_demo")
            val writeNs = measureNanoTime {
                for (i in 0 until 1000) {
                    benchStore.putString("k_$i", "value_$i")
                }
            }
            var hitCount = 0
            val readNs = measureNanoTime {
                for (i in 0 until 1000) {
                    if (benchStore.getString("k_$i").isNotEmpty()) hitCount++
                }
            }
            benchStore.clear()
            val writeMs = writeNs / 1_000_000.0
            val readMs = readNs / 1_000_000.0
            tvStatus.text = buildSummary(
                "1000 次连续写入耗时：${"%.2f".format(writeMs)} ms\n" +
                    "1000 次连续读取耗时：${"%.2f".format(readMs)} ms（命中 $hitCount/1000）"
            )
        }

        // 清空演示数据
        findViewById<Button>(R.id.btnClear).setOnClickListener {
            prefs.store.clear()
            ipcStore.clear()
            tvStatus.text = buildSummary("已清空默认分片与 IPC 分片数据")
        }
    }

    private fun buildSummary(detail: String): String {
        return "当前引擎：${prefs.store.engineName}\n" +
            "存储分片：${prefs.store.name}\n\n" +
            detail
    }
}
