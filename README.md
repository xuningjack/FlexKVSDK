# FlexKVSDK

**FlexKVSDK** 是一款面向现代 Android（API 24–36+）的 **100% 纯 Kotlin 可插拔高性能键值存储 SDK**。

它吸收了 **Google**（Jetpack App Startup 自动初始化、Coroutines `Flow` 响应式订阅）、**Meta**（细粒度按 Key 内存分发、消除主线程 `QueuedWork` ANR）与 **字节跳动 / FastKV**（纯 JVM `mmap` 增量二进制编码 + 双写 CRC 防损）的最佳工程实践，并通过严格的 **端口-适配器（Ports & Adapters / SPI）分层架构** 将底层存储引擎彻底隐藏在内部——当前默认使用 **FastKV 3.0.1**，未来切换更优引擎时仅需修改 1 行工厂配置，**业务层零代码改动**。

---

## 1. 新架构全景

```mermaid
flowchart TD
    Biz["业务接入层 (:app / 任意业务模块)<br/>仅依赖 com.jack.flexkv.* 接口层（编译期物理不可见 FastKV）"]

    subgraph API["对外接口契约与门面层 (com.jack.flexkv)"]
        Sdk["FlexKV 全局门面<br/>Jetpack App Startup 免手动初始化 / Direct Boot 兼容"]
        Store["KvStore 核心接口<br/>基础类型 / 批量 edit DSL / 模型与列表 / Flow 监听"]
        Delegate["KvDelegates 属性委托<br/>by store.string / int / boolean / model"]
        Ser["KvSerializer 序列化契约<br/>默认 kotlinx.serialization.json"]
    end

    subgraph SPI["存储引擎抽象 SPI 层 (com.jack.flexkv.engine)"]
        Engine["KvStorageEngine 接口"]
        Factory["KvEngineFactory 工厂接口"]
    end

    subgraph Impl["内部实现层 (internal 严格隔离)"]
        FastKv["FastKvStorageEngine (默认)<br/>纯 JVM mmap + 双写防损 + 零 .so"]
        Ipc["IpcStorageStore + KvIpcProvider<br/>ContentProvider.call Bundle 强类型跨进程"]
        Mem["InMemoryStorageEngine<br/>单元测试 / 沙盒 / 引擎替换验证"]
    end

    Biz --> Sdk
    Biz --> Store
    Biz --> Delegate
    Sdk --> Store
    Store --> Ser
    Store --> Factory
    Factory --> Engine
    Engine -.-> FastKv
    Engine -.-> Mem
    Store -.->|"KvMode.MULTI_PROCESS"| Ipc
    Ipc -->|"主进程统一落盘"| FastKv
```

### 核心解耦边界（为什么业务层 100% 无感知）
1. **Gradle 依赖边界**：`:flexkv` 模块对 `io.github.billywei01:fastkv:3.0.1` 采用 `implementation` 引入（而非 `api`），上游业务模块（如 `:app`）在编译期根本无法 import `io.fastkv.*`。
2. **Kotlin 可见性边界**：`FastKvStorageEngine` 与 `FastKvEngineFactory` 均声明为 `internal`，对外仅暴露 `KvStore`、`KvStorageEngine`、`KvEngineFactory` 与 `FlexKV`。
3. **未来替换成本**：若未来出现更优存储方案，只需实现 `KvStorageEngine` 与 `KvEngineFactory`，并将 `KvConfig.defaultEngineFactory()` 的返回值替换为新工厂（**1 行代码**），单进程与跨进程底层落盘同时生效，业务层 **0 改动**。

---

## 2. 存储引擎架构横向对比

| 维度 | 原生 SharedPreferences | 腾讯 MMKV (`2.5.0`) | Jetpack DataStore (`1.2+`) | **FlexKVSDK（SPI + FastKV `3.0.1` 默认）** |
| :--- | :--- | :--- | :--- | :--- |
| **底层机制** | 全量 XML 读写 + `QueuedWork` | C++ `mmap` + Protobuf 追加写 | 协程 `Flow` + 原子事务文件 | **纯 JVM `mmap` 偏移增量更新 + 双写 CRC 防损** |
| **写入性能** | 极慢（`onStop` 主线程阻塞易 ANR） | 极快 | 中等（事务替换写盘开销大） | **极快（直接按偏移定位更新，无 JNI 桥接开销）** |
| **读取性能** | 首次加载全量阻塞 | 快（每次读取有 JNI 跨语言损耗） | 快（需协程异步读取） | **极快（全内存 Map 直读 `<1ms` + `Flow` 响应式）** |
| **Android 15/16 16KB 页兼容** | 无 `.so` | 含 `libmmkv.so`，强依赖 16KB 页对齐与 ABI 过滤 | 纯 Kotlin/JVM，天然兼容 | **纯 JVM 零 `.so`，100% 天然兼容 16KB 页与全 CPU 架构** |
| **包体积增量** | 0 KB | 约 500 KB–1.5 MB（多 ABI `.so`） | 约 200 KB+ | **< 40 KB（极简轻量）** |
| **跨进程能力** | `MODE_MULTI_PROCESS` 已废弃 | 支持 | `MultiProcessDataStoreFactory` | **内置非导出 `KvIpcProvider` + `Bundle` 强类型 IPC** |
| **引擎可替换性** | 紧耦合系统类 | 紧耦合 MMKV API | 紧耦合 DataStore API | **SPI 接口彻底解耦，1 行配置无感切换** |

---

## 3. 主流 Android 设备兼容性矩阵

| 参数 / 特性 | 配置与适配说明 |
| :--- | :--- |
| **`compileSdk` / `targetSdk`** | **API 36（Android 16）**，完全满足 Google Play 最新目标 API 要求 |
| **`minSdk`** | **API 24（Android 7.0）**，覆盖全球 **>99.5%** 活跃主流原生 Android 设备 |
| **Android 15/16 16 KB Page Size** | 纯 JVM 零 `.so` 原生库，100% 免疫 4 KB/16 KB 页对齐安装与运行崩溃 |
| **Android 15/16 Edge-to-Edge** | 示例应用内置 `enableEdgeToEdge()` 与 `WindowInsetsCompat` 安全区适配 |
| **Android 12+ 组件安全规范** | `KvIpcProvider` 显式声明 `android:exported="false"`，示例 `MainActivity` 显式声明 `android:exported="true"` |
| **Android 7.0+ Direct Boot** | `KvConfig(useDeviceProtectedStorage = true)` 或锁屏未解锁阶段自动切换至 `createDeviceProtectedStorageContext()` |

---

## 4. 快速接入指南

### 4.1 零代码自动初始化
`FlexKVSDK` 内置 Jetpack App Startup (`FlexKvInitializer`)，宿主 App 引入 `:flexkv` 后无需在 `Application.onCreate()` 手动初始化即可直接读写。

如需自定义配置（如开启调试日志、开启 Direct Boot 或替换底层引擎）：

```kotlin
FlexKV.init(
    context = applicationContext,
    config = KvConfig(
        defaultStoreName = "app_default",
        useDeviceProtectedStorage = false,
        enableDebugLog = BuildConfig.DEBUG
    )
)
```

### 4.2 基础类型读写与批量 `edit` DSL
```kotlin
val store = FlexKV.defaultStore() // 或 FlexKV.store("user_settings")

store.putString("username", "Jack")
    .putInt("launch_count", 1)
    .putBoolean("dark_mode", true)

val name = store.getString("username", "Guest")

store.edit {
    putLong("last_login", System.currentTimeMillis())
    putStringSet("tags", setOf("kotlin", "android16"))
    remove("deprecated_key")
}
```

### 4.3 Kotlin 属性委托
```kotlin
class UserPrefs(store: KvStore) {
    var userName: String by store.string("user_name", "Guest")
    var clickCount: Int by store.int("click_count", 0)
    var profile: UserProfile? by store.model("user_profile")
}
```

### 4.4 强类型对象与列表原子存取（`kotlinx.serialization`）
```kotlin
@Serializable
data class UserProfile(val id: Long, val name: String, val role: String)

store.putModel("profile", UserProfile(1001L, "Jack", "Architect"))
val profile: UserProfile? = store.getModel("profile")

store.putModelList("team", listOf(UserProfile(1L, "Jack", "Architect")))
val team: List<UserProfile> = store.getModelList("team")
```

### 4.5 Kotlin Coroutines `Flow` 响应式订阅
```kotlin
lifecycleScope.launch {
    repeatOnLifecycle(Lifecycle.State.STARTED) {
        store.observeInt("click_count", 0).collect { count ->
            // 首次订阅发射当前值，后续仅在变化时去重发射
            tvCounter.text = "Count: $count"
        }
    }
}
```

### 4.6 跨进程安全共享（`KvMode.MULTI_PROCESS`）
```kotlin
val ipcStore = FlexKV.store("shared_config", mode = KvMode.MULTI_PROCESS)
ipcStore.putString("session_state", "active")
val state = ipcStore.getString("session_state")
```

### 4.7 旧版原生 `SharedPreferences` 一键无损迁移
```kotlin
val migratedCount = FlexKV.migrateFromSharedPreferences(
    legacySpName = "old_app_preferences",
    targetStoreName = "app_default",
    deleteOldOnSuccess = false
)
```

### 4.8 未来如何零业务感知替换底层存储引擎
只需实现 `KvStorageEngine` + `KvEngineFactory`，并在初始化配置中注入（或直接更新 `KvConfig.defaultEngineFactory()` 的 1 行默认返回）：

```kotlin
val customFactory = KvEngineFactory { storageDir, name ->
    MyNextGenStorageEngine(storageDir, name)
}

FlexKV.init(
    context = applicationContext,
    config = KvConfig(engineFactory = customFactory)
)
```

---

## 5. 模块结构与构建验证

```text
FlexKVSDK/
├── gradle/libs.versions.toml          # 统一依赖版本目录（AGP 9.5.3 / Kotlin 2.2.10 / FastKV 3.0.1）
├── flexkv/                            # FlexKVSDK 核心库模块 (namespace: com.jack.flexkv)
│   └── src/main/kotlin/com/jack/flexkv/
│       ├── FlexKV.kt                  # 全局门面（自动初始化 / 分片管理 / 旧数据迁移）
│       ├── KvConfig.kt                # 全局配置与默认引擎工厂切换入口
│       ├── KvStore.kt                 # 对外唯一存储接口契约 + 模型/列表扩展
│       ├── KvEditor.kt                # 批量编辑 DSL 契约
│       ├── KvSerializer.kt            # 可插拔序列化契约（默认 kotlinx.serialization）
│       ├── delegate/KvDelegates.kt    # Kotlin 属性委托
│       ├── engine/                    # 引擎 SPI 契约 & 内存引擎 & internal FastKV 实现
│       ├── ipc/                       # 非导出 KvIpcProvider & 跨进程 IpcStorageStore
│       ├── init/FlexKvInitializer.kt  # Jetpack App Startup 自动初始化器
│       └── migration/LegacySpMigrator.kt
├── app/                               # 示例应用模块 (applicationId: com.jack.flexkv.sample)
├── LICENSE                            # Apache License 2.0
└── README.md                          # 架构与使用文档
```

### 编译、测试与打包命令
```bash
# 运行单元测试 + Lint 检查 + 构建 Debug 与 Release APK
./gradlew clean test lintDebug assembleDebug assembleRelease
```

---

## 6. 版权与开源协议

Copyright (c) 2026 Jack (`xuningjack@126.com`)

本项目基于 [Apache License 2.0](LICENSE) 协议开源。底层默认引擎 `FastKV` 基于 MIT License，AndroidX / Kotlin 官方组件基于 Apache License 2.0，所有第三方依赖均合法合规。
