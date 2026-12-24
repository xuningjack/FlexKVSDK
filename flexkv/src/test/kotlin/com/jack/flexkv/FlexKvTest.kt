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

import com.jack.flexkv.delegate.boolean
import com.jack.flexkv.delegate.int
import com.jack.flexkv.delegate.model
import com.jack.flexkv.delegate.string
import com.jack.flexkv.engine.InMemoryEngineFactory
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.Serializable
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class FlexKvTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var storageDir: File

    @Serializable
    data class TestUser(
        val id: Long,
        val name: String,
        val vip: Boolean = false
    )

    @Before
    fun setUp() {
        storageDir = tempFolder.newFolder("flexkv_test_store")
        FlexKV.initWithDirectory(storageDir)
    }

    @After
    fun tearDown() {
        FlexKV.shutdown()
    }

    @Test
    fun primitiveTypes_readWriteRemoveClear_workWithDefaultFastKvEngine() {
        val store = FlexKV.defaultStore()
        assertEquals("FastKV", store.engineName)

        val rawBytes = byteArrayOf(1, 2, 3, 42)
        val tags = setOf("kotlin", "android16", "flexkv")

        store
            .putString("str", "Jack")
            .putInt("int", 2026)
            .putLong("long", 9876543210L)
            .putFloat("float", 3.14f)
            .putDouble("double", 2.718281828)
            .putBoolean("bool", true)
            .putBytes("bytes", rawBytes)
            .putStringSet("tags", tags)

        assertTrue(store.contains("str"))
        assertEquals("Jack", store.getString("str"))
        assertEquals("Jack", store.getStringOrNull("str"))
        assertEquals(2026, store.getInt("int"))
        assertEquals(9876543210L, store.getLong("long"))
        assertEquals(3.14f, store.getFloat("float"), 0.0001f)
        assertEquals(2.718281828, store.getDouble("double"), 0.000001)
        assertTrue(store.getBoolean("bool"))
        assertArrayEquals(rawBytes, store.getBytes("bytes"))
        assertEquals(tags, store.getStringSet("tags"))

        store.remove("str")
        assertFalse(store.contains("str"))
        assertNull(store.getStringOrNull("str"))
        assertEquals("fallback", store.getString("str", "fallback"))

        store.clear()
        assertTrue(store.allKeys().isEmpty())
    }

    @Test
    fun fastKvPersistence_reopenFromDisk_retainsData() {
        val store = FlexKV.store("persist_case")
        store.putString("token", "abc-123")
            .putInt("version", 36)
            .flush()

        // 模拟进程重启：关闭已有引擎并从相同磁盘目录重新初始化
        FlexKV.shutdown()
        FlexKV.initWithDirectory(storageDir)

        val reopened = FlexKV.store("persist_case")
        assertEquals("abc-123", reopened.getString("token"))
        assertEquals(36, reopened.getInt("version"))
    }

    @Test
    fun batchEditAndListener_notifyChangedKeys() {
        val store = FlexKV.store("batch_case")
        val events = mutableListOf<Pair<String, Any?>>()
        val listener = KvChangeListener { _, key, value ->
            events += key to value
        }

        store.registerListener("k1", listener)
        store.registerListener("k2", listener)

        store.edit {
            putString("k1", "v1")
            putInt("k2", 99)
        }

        assertEquals(listOf("k1" to "v1", "k2" to 99), events)
        store.unregisterListener("k1", listener)
        store.putString("k1", "v2")
        assertEquals(2, events.size)
    }

    @Test
    fun objectAndObjectList_atomicSerializationWorks() {
        val store = FlexKV.store("model_case")
        val user = TestUser(id = 7L, name = "Jack", vip = true)
        val users = listOf(
            user,
            TestUser(id = 8L, name = "Alice", vip = false)
        )

        store.putModel("current_user", user)
        store.putModelList("user_list", users)

        assertEquals(user, store.getModel<TestUser>("current_user"))
        assertEquals(users, store.getModelList<TestUser>("user_list"))

        // 覆盖为更短列表，验证无旧残留元素
        val shrunk = listOf(TestUser(id = 9L, name = "Bob"))
        store.putModelList("user_list", shrunk)
        assertEquals(shrunk, store.getModelList<TestUser>("user_list"))

        // 写入 null 删除对象
        store.putModel<TestUser>("current_user", null)
        assertNull(store.getModel<TestUser>("current_user"))
    }

    @Test
    fun kotlinPropertyDelegates_readAndWriteThroughInterface() {
        val store = FlexKV.store("delegate_case")
        var nick by store.string("nick", "Guest")
        var count by store.int("count", 1)
        var enabled by store.boolean("enabled", false)
        var profile by store.model<TestUser>("profile")

        assertEquals("Guest", nick)
        assertEquals(1, count)
        assertFalse(enabled)
        assertNull(profile)

        nick = "Jack"
        count = 10
        enabled = true
        profile = TestUser(1L, "Jack", true)

        assertEquals("Jack", store.getString("nick"))
        assertEquals(10, store.getInt("count"))
        assertTrue(store.getBoolean("enabled"))
        assertEquals(TestUser(1L, "Jack", true), store.getModel<TestUser>("profile"))
    }

    @Test
    fun flowObservation_emitsInitialAndDistinctUpdates() = runTest {
        val store = FlexKV.store("flow_case")
        store.putInt("counter", 1)

        val collected = async {
            store.observeInt("counter", 0).take(3).toList()
        }

        // 让收集协程先接收初值 1 并挂起等待后续变更
        testScheduler.runCurrent()

        // 相同值会被 distinctUntilChanged 过滤
        store.putInt("counter", 1)
        testScheduler.runCurrent()

        store.putInt("counter", 2)
        testScheduler.runCurrent()

        store.putInt("counter", 3)
        testScheduler.runCurrent()

        assertEquals(listOf(1, 2, 3), collected.await())
    }

    @Test
    fun pluggableEngineSwap_businessCodeZeroChanges() {
        // 业务方函数仅接收 KvStore 接口，完全不知道底层是 FastKV 还是其它引擎
        fun runBusinessLogic(store: KvStore): String {
            store.putString("env", "prod")
            store.putInt("retries", 3)
            return "${store.getString("env")}:${store.getInt("retries")}"
        }

        // 1. 默认 FastKV 引擎
        val fastKvStore = FlexKV.store("swap_demo")
        assertEquals("FastKV", fastKvStore.engineName)
        assertEquals("prod:3", runBusinessLogic(fastKvStore))

        // 2. 仅修改 KvConfig 中的 engineFactory 1 行配置，切换为新引擎，业务代码 0 改动
        FlexKV.initWithDirectory(
            storageDir = storageDir,
            config = KvConfig(engineFactory = InMemoryEngineFactory())
        )
        val swappedStore = FlexKV.store("swap_demo")
        assertEquals("InMemory", swappedStore.engineName)
        assertEquals("prod:3", runBusinessLogic(swappedStore))
    }

    @Test
    fun multiThreadConcurrentReadWrite_isThreadSafe() {
        val store = FlexKV.store("concurrent_case")
        val threadCount = 8
        val opsPerThread = 100
        val pool = Executors.newFixedThreadPool(threadCount)
        val latch = CountDownLatch(threadCount)

        for (t in 0 until threadCount) {
            pool.execute {
                try {
                    for (i in 0 until opsPerThread) {
                        val key = "t${t}_k$i"
                        store.putInt(key, i)
                        assertEquals(i, store.getInt(key, -1))
                    }
                } finally {
                    latch.countDown()
                }
            }
        }

        assertTrue(latch.await(15, TimeUnit.SECONDS))
        pool.shutdown()
        assertEquals(threadCount * opsPerThread, store.allKeys().size)
    }
}
