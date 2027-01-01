# SubTrace（订迹 · Android 订阅管理）

订阅管理 App：记录订阅周期、断档与重新订阅、永久/一次性买断、试用期，
计算平均每日成本与「每多过一天摊到每天多少钱」，到期前通知提醒。
离线优先、无账号；仅用户主动在线搜索图标时联网（INTERNET 权限）。
深色模式一等公民；界面为固定品牌视觉（浅蓝紫渐变画布 + 白色悬浮卡片 + 深藏蓝墨色数字），Material You 动态色只作用于表单控件。

[![Latest Release](https://img.shields.io/github/v/release/benyichan/SubTrace?label=%E4%B8%8B%E8%BD%BD)](https://github.com/benyichan/SubTrace/releases/latest)

## 功能

- **订阅管理**：月付/季付/年付/自定义天数/永久/一次性买断，多周期历史与断档标注
- **每日成本**：周期口径 + 摊销口径（买断越用越便宜）+ 含断档日历口径三套账
- **订阅日历**：月历按分类着色标注到期日，月度合计，点选日期看当天明细
- **月度支出柱状图**：近 12 个月历史支出，按分类堆叠着色，点选看明细
- **试用期管理**：周期可标记试用，到期前按 3/1/0 天密集提醒
- **到期提醒**：AlarmManager 窗口闹钟（到期前 N 天与当天 09:00），开机后自动恢复
- **数据安全**：本地 JSON 原子写入 + 自动备份文件；损坏自动恢复并提示
- **备份与导出**：导出 JSON 全量备份 / 恢复备份 / 导出 CSV 明细（系统文件选择器）
- **图标**：655 个真实 App 图标离线内置 + 153 个品牌图形兜底 + 相册自定义 + 在线搜索
- **搜索**：名称、分类、备注、图标中英文别名，关键词高亮

金额只显示纯数字，不带货币符号。

## 下载

到 [Releases](https://github.com/benyichan/SubTrace/releases) 下载最新 APK：

- `SubTrace_v*.apk`（release 签名，R8 瘦身，推荐）
- 也可从夸克网盘「安卓App安装包」获取

## 版本历史

- **v2.5**（当前）：**搜索改为右上角呼出**（列表更紧凑）；日历页增加扣费日标注、当日有效订阅、下一期到期倒计时卡（空月份也有内容）；统计页增加分类占比环形图、订阅月折算排行、未来 12 个月续费分布、月度环比标注；新增**订阅海报**（全部/年度/自定义时间范围，一键保存相册或分享）；新增**自动续费标记**（开启后到期前 1 天提醒续费或取消）
- **v2.4**：周期金额可留空（金额未知不进钱的统计，其他照常，随时补录）
- **v2.3.1**：固定品牌视觉（浅蓝紫渐变画布 / 纯白悬浮卡 / 深藏蓝 dock 底栏）、订阅日历、月度支出柱状图、试用期管理、备份与导出、tab 切换流畅度与搜索框对齐修复、数据原子写入
- **v2.2**：固定签名（可覆盖升级）、通知与图标体系完善
- **v2.0/v2.1**：早期版本（debug 签名，升级到 v2.2+ 需先卸载）

## 本地构建（普通开发机）

环境要求：

- JDK 17+（本仓库在 JDK 21 上构建验证过）
- Android SDK，platform 34（compileSdk/targetSdk 34）；Android Studio
  自带 SDK Manager 里勾选 Android 14 (API 34) 即可
- 其余依赖（AGP 8.5.2、Kotlin 2.0.20、Compose BOM 2024.09.00 等）
  由 Gradle 从 google()/mavenCentral() 自动下载

两种方式任选：

1. Android Studio：直接打开工程根目录，等 Gradle Sync 完成，Run 即可。
   `local.properties` 会由 IDE 自动生成（指向本机 SDK），仓库不带这个文件。
2. 命令行：`./gradlew assembleDebug`，
   产物在 `app/build/outputs/apk/debug/app-debug.apk`。

提示：`gradle.properties` 里的内存参数按一台内存紧张的构建机调过，
本地开发可自行调大（如 `-Xmx2g`）构建更快。

## 签名（重要）

debug 与 release 共用工程内固定密钥库，保证每次构建、以及本地编译
签名一致，可直接覆盖升级：

- 密钥库：`keystore/subtrace.keystore`，alias `subtrace`
- storePassword / keyPassword：`subtrace2026`（已写在 `app/build.gradle.kts`）
- 有效期 10000 天

注意：这是个人自用签名，密码随源码一起分发，只适合自己装机。
若要正式发布（上架商店/公开分发），请自行生成新的密钥库、改掉
`app/build.gradle.kts` 里的 signingConfigs，并妥善保管、不要外泄；
更换签名后需卸载旧版才能安装（数据会清空，先备份）。

## 图标库重新抓取 / 扩容（tools-gen/）

图标在构建时嵌入、运行时离线；只改代码不需要重跑下面脚本。
要新增/更新图标时：

- 真实 App 图标：`tools-gen/fetch-app-icons.py`（Python 3 + Pillow）
  - 服务清单在脚本内 `SERVICES` 与 `tools-gen/extra_services.py` 的
    `EXTRA_SERVICES`，每项为
    `(id, 搜索词, 别名列表, 国家顺序, 接受关键词)`；往清单里加一行即可扩容
  - 运行：`cd tools-gen && python3 fetch-app-icons.py`
  - 脚本经 iTunes Search API（cn 优先、us 兜底，校验开发者防山寨）抓取，
    缩放转码为 256px WebP 写入 `app/src/main/assets/appicons/`，
    并重新生成索引 `icons/AppIcons.kt`；已抓结果缓存于 `icon-cache.json`，
    重跑只抓新增（4 并行 + 延时，注意接口限流，宁可慢一点）
- 品牌图形兜底：`tools-gen/generate-icons.js`（Node）
  - `cd tools-gen && npm install && node generate-icons.js`
  - 从 Simple Icons（最新版 + `old/` 里的 11.14.0 补已移除品牌）生成
    `icons/BrandIcons.kt`；`old/` 需同样 `npm install` 一次

## hasaki 的 VM 构建说明（仅该机需要，普通开发机忽略）

该机 Java 进程 TCP 被策略拦截（other_tcp=Deny），Gradle daemon 通信与
联网下载都不可用。因此 `build.sh` 用单 JVM 直接运行 GradleMain
（参数与 gradle.properties 精确匹配 + instrumentation javaagent，
不 fork daemon），依赖由 `tools-gen/prefetch-deps.py` 预下载到
`~/workspace/tools/local-maven` 本地仓库离线构建；settings.gradle.kts
检测到该本地仓库才启用，普通开发机自动跳过。工具链在
`~/workspace/tools/`（JDK 17 / Android SDK 34 / Gradle 8.14.3）。

版本组合：AGP 8.5.2、Kotlin 2.0.20、Compose BOM 2024.09.00（ui 1.7.0 /
material3 1.3.0）、activity-compose 1.9.2、core-ktx 1.13.1、
lifecycle-runtime-ktx 2.8.4、Gradle 8.14.3、JDK 17+。

- `prefetch-deps.py`：POM 依赖图递归预下载到本地 Maven 仓库；
  构建报缺失坐标时追加到 `extra-deps.txt` 后重跑（仅 VM 离线构建用）

## License

[MIT](LICENSE)
