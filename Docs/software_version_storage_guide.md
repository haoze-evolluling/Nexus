# Nexus 项目版本号存储与修改指南

本指南记录了 **Nexus** 项目中版本号的存储位置、字段作用及版本更新时的修改规范。

---

## 一、版本号存储文件清单

Nexus 采用“**Android 移动客户端 + Windows 桌面端 (Rust + Tauri 2) + 统一构建输出**”的架构。修改软件版本时，需要同步更新以下文件中的版本信息：

| 模块 / 平台 | 相对路径 | 涉及字段 | 说明 |
| :--- | :--- | :--- | :--- |
| **Android 客户端** | `android/app/build.gradle.kts` | `appVersionName`<br>（推导 `versionCode`） | 安卓端版本号唯一真源，只需修改 `appVersionName` |
| **Windows 桌面宿主** | `desktop/src-tauri/tauri.conf.json` | `version` | Tauri 应用版本，注入 Windows exe 属性与 NSIS 安装包 |
| **桌面 Rust 后端** | `desktop/src-tauri/Cargo.toml` | `package.version` | Rust crate 版本（构建后 `Cargo.lock` 自动同步） |
| **桌面构建工具** | `desktop/package.json` | `version` | Tauri CLI 工具链版本标识 |
| **桌面构建锁文件** | `desktop/package-lock.json` | `version` (根包及项目) | npm 依赖锁定文件，与 `package.json` 保持同步 |
| **项目主说明文档** | `README.md` | 构建产物命名示例 | 记录打包输出的 APK 文件名规范 |

---

## 二、各文件详细配置与修改方法

### 1. Android 客户端：`android/app/build.gradle.kts`

* **相对路径**：`android/app/build.gradle.kts`
* **配置区块**：
  ```kotlin
  // 版本号唯一真源：只需修改 appVersionName
  val appVersionName = "1.2.0"
  val appVersionCode = appVersionName
      .substringBefore('-')
      .split('.')
      .map { it.toIntOrNull() ?: 0 }
      .let { parts ->
          parts.getOrElse(0) { 0 } * 10000 +
              parts.getOrElse(1) { 0 } * 100 +
              parts.getOrElse(2) { 0 }
      }

  android {
      ...
      defaultConfig {
          applicationId = "com.haoze.nexus"
          minSdk = 28
          targetSdk = 37
          versionCode = appVersionCode
          versionName = appVersionName

          testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
      }
      ...
  }
  ```
* **字段说明与规范**：
  * **`appVersionName`**：安卓端版本号的**唯一真源**。关于页面（通过 `BuildConfig.VERSION_NAME`）以及 APK 文件名均从该字段派生，修改版本时只改这一处即可。
  * **`versionCode`**：由 `appVersionName` 按 `major * 10000 + minor * 100 + patch` 自动推导，例如 `1.2.0` 对应 `10200`、`1.2.1` 对应 `10201`。**请勿手动修改**，保证其随版本声明单调递增，避免覆盖安装被系统拦截。

---

### 2. Windows 桌面宿主：`desktop/src-tauri/tauri.conf.json` 与 `Cargo.toml`

* **相对路径**：
  * `desktop/src-tauri/tauri.conf.json`
  * `desktop/src-tauri/Cargo.toml`
* **配置区块** (`tauri.conf.json`)：
  ```json
  {
    "productName": "Nexus",
    "version": "1.2.0",
    "identifier": "com.haoze.nexus.desktop",
    ...
  }
  ```
* **配置区块** (`Cargo.toml`)：
  ```toml
  [package]
  name = "nexus-desktop"
  version = "1.2.0"
  ```
* **字段说明与规范**：
  * **`tauri.conf.json` 的 `version`**：桌面端产品版本，Tauri 构建 Windows 单文件与 NSIS 安装包时据此填充 PE 属性与安装包名。
  * **`Cargo.toml` 的 `package.version`**：Rust crate 版本。修改后首次 `cargo build` 会自动更新 `src-tauri/Cargo.lock` 中本包的版本记录。

---

### 3. 桌面构建工具：`desktop/package.json` 与 `package-lock.json`

* **相对路径**：
  * `desktop/package.json`
  * `desktop/package-lock.json`
* **配置区块** (`desktop/package.json`)：
  ```json
  {
    "name": "nexus-desktop",
    "private": true,
    "version": "1.2.0",
    "type": "module",
    ...
  }
  ```
* **修改说明**：
  * 在 `desktop` 目录执行 `npm version 1.2.0 --no-git-tag-version` 可同时同步 `package.json` 与 `package-lock.json`。
  * 随后同步修改 `src-tauri/tauri.conf.json` 与 `src-tauri/Cargo.toml`。

---

### 4. 项目主文档：`README.md`

* **相对路径**：`README.md`
* **涉及内容**：在“构建产物说明”章节中，记录了带有版本号的安装包命名规则：
  ```markdown
  Once completed, all artifacts will be copied automatically to the `output/` directory:
  - `Nexus-debug-v1.1.0.apk` (and `Nexus-debug.apk`): Android package signed with release keystore.
  - `Nexus.exe`: Standalone portable Windows executable (copied from `nexus-desktop.exe`).
  - `Nexus_<version>_x64-setup.exe`: Windows desktop NSIS setup installer.
  ```
* **修改说明**：同步将构建输出中的 `Nexus-debug-v<版本号>.apk` 修改为当前新版本号。

---

## 三、版本号修改后的验证与打包

修改完成后，可通过以下步骤验证构建与版本产物：

1. **一键全平台构建**：
   在项目根目录下运行：
   ```powershell
   .\build_all.bat --no-pause
   ```
2. **检查输出目录**：
   检查根目录下的 `output/` 文件夹，确认生成的文件名包含新版本号：
   * `output/Nexus-debug-v1.1.0.apk`
   * `output/Nexus.exe`
   * `output/Nexus_<版本号>_x64-setup.exe`
