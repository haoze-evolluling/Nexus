# Nexus 项目版本号存储与修改指南

本指南记录了 **Nexus** 项目中版本号的存储位置、字段作用及版本更新时的修改规范。

---

## 一、版本号存储文件清单

Nexus 采用“**Android 移动客户端 + Windows 桌面端 (Rust + Tauri 2) + 统一构建输出**”的架构。两个平台各有一个唯一真源，其余文件均由真源派生，不需要手动同步：

| 模块 / 平台 | 相对路径 | 涉及字段 | 说明 |
| :--- | :--- | :--- | :--- |
| **Android 客户端** | `android/app/build.gradle.kts` | `appVersionName`<br>（推导 `versionCode`） | 安卓端唯一真源，只需修改 `appVersionName` |
| **Windows 桌面端** | `desktop/package.json` | `version` | 桌面端唯一真源，其余桌面文件自动派生 |
| Tauri 配置 | `desktop/src-tauri/tauri.conf.json` | `version` | 固定为 `../package.json`，不写具体版本号 |
| 桌面 Rust 后端 | `desktop/src-tauri/Cargo.toml` | `package.version` | 构建前由 `scripts/sync-version.mjs` 自动同步 |
| Inno Setup 脚本 | `desktop/installer/nexus.iss` | `AppVersion` / `AppVersion4` | 构建脚本从 `package.json` 读取并注入，默认值仅为占位 |
| 桌面构建锁文件 | `desktop/package-lock.json` | `version` | npm 生成并随 `package.json` 更新，不是版本真源 |

---

## 二、各文件详细配置与修改方法

### 1. Android 客户端：`android/app/build.gradle.kts`

* **相对路径**：`android/app/build.gradle.kts`
* **配置区块**：
  ```kotlin
  // 版本号唯一真源：只需修改 appVersionName
  val appVersionName = "1.3.2"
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
  * **`versionCode`**：由 `appVersionName` 按 `major * 10000 + minor * 100 + patch` 自动推导，例如 `1.3.2` 对应 `10302`。**请勿手动修改**，保证其随版本声明单调递增，避免覆盖安装被系统拦截。

---

### 2. Windows 桌面端：`desktop/package.json`

* **相对路径**：`desktop/package.json`
* **配置区块**：
  ```json
  {
    "name": "nexus-desktop",
    "private": true,
    "version": "1.3.2",
    "type": "module",
    ...
  }
  ```
* **字段说明与规范**：
  * **`package.json` 的 `version`**：桌面端版本号的**唯一真源**。修改桌面端版本时只改这一处。
  * 在 `desktop` 目录执行 `npm version 1.3.2 --no-git-tag-version` 可同时更新 `package.json` 与 `package-lock.json`。

---

### 3. 桌面端派生文件（无需手动修改）

#### `desktop/src-tauri/tauri.conf.json`

```json
{
  "productName": "Nexus",
  "version": "../package.json",
  ...
}
```

* Tauri 支持将 `version` 指向包含 `version` 字段的 JSON 文件，因此这里固定引用 `package.json`，不再保存具体版本号。
* Tauri 构建 Windows 单文件时通过该引用取得版本，并注入 PE 属性。

#### `desktop/src-tauri/Cargo.toml`

* `Cargo.toml` 无法引用其他文件，因此由 `desktop/scripts/sync-version.mjs` 在构建前自动把 `[package]` 的 `version` 同步为 `package.json` 的版本。
* 该脚本已挂到 Tauri 的 `beforeDevCommand` / `beforeBuildCommand`，执行 `npm run tauri dev` 或 `npm run package` 时会自动运行。
* 如只使用裸 `cargo build`，可先在 `desktop` 目录执行：
  ```powershell
  npm run sync-version
  ```
* `Cargo.lock` 中本包的版本记录由 Cargo 在构建时自动更新。

#### `desktop/installer/nexus.iss`

* `desktop/scripts/build-installer.mjs` 从 `package.json` 读取版本，通过 `/DAppVersion`、`/DAppVersion4` 注入安装包名、欢迎语与文件属性。
* `.iss` 中的 `0.0.0` 只是手动运行 ISCC 时的占位值，正式构建不会使用。

#### `desktop/package-lock.json`

* 由 npm 生成；`npm install` 或 `npm version` 会同步根包版本，不需要手动编辑。

---

### 4. 项目主文档：`README.md`

README 中的产物命名使用 `Nexus-<version>_x64-setup.exe`、`Nexus-<type>-v<versionName>.apk` 等占位符，升级版本时无需修改。

---

## 三、版本号修改后的验证与打包

修改完成后，可通过以下步骤验证构建与版本产物：

1. **Android 客户端**：
   在 `android/` 目录下运行：
   ```powershell
   .\build_apk.bat
   ```
   检查 `app/build/outputs/apk/versioned/<debug|release>/Nexus-<type>-v<版本号>.apk`。
2. **Windows 桌面端**：
   在 `desktop/` 目录下运行：
   ```powershell
   .\build.bat
   ```
   检查 `release/Nexus.exe`（便携版）与 `release/Nexus_<版本号>_x64-setup.exe`（Inno Setup 安装包）。
3. **一次构建两端**：
   在仓库根目录运行：
   ```powershell
   .\build-release.bat
   ```
   同时生成桌面安装包与安卓 release APK，并在结束时打印产物路径。
