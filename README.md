# 课隙 · 北邮空教室（ClassGap BUPT）

> 在西土城和沙河，把课间留给下一间好教室。

「课隙」是一个可直接安装在 Android 手机上的原生空教室查询应用：使用北邮教务账号登录，查看**当天**西土城校区与沙河校区的空教室，按节次、楼栋、座位数和教室号筛选，并收藏常用教室。

- **应用名称**：课隙
- **包名**：`com.classgap.bupt`
- **版本**：1.1.0（versionCode 2）
- **系统要求**：Android 8.0 及以上（minSdk 26），targetSdk 35
- **技术栈**：Kotlin + Jetpack Compose + Material 3 + Android Keystore，原生 Android 工程，无 WebView、无第三方 SDK
- **可安装包**：`dist/ClassGap-BUPT-v1.1.0.apk`（约 8.60 MB，debug 签名，可直接侧载）

## 1.1.0 更新：查询耗时从 10–25 秒降到 1 秒级

1.0.0 使用的 `todayClassrooms` 接口由服务端一次性计算整个校区，实测每次固定耗时 8–15 秒。1.1.0 改用移动教务前端「空闲教室」页面实际调用的快速接口 `GET /bjyddx/student/getIdleClassroom`，并做了以下改造：

| 改造 | 效果（2026-12-25 实测） |
| --- | --- |
| 改用 `student/getIdleClassroom` 逐节接口（`jslx=05`，多媒体教室） | 单节响应 TTFB 约 140–600 ms，一条 30–45 KB |
| 14 个节次并发请求，信号量限制最多 6 路并发 | 西土城 14 节合计 **674 ms**，沙河 **583 ms** |
| 去掉每次请求后的 `disconnect()`，复用 TLS 连接 | 第二轮请求直接复用连接池 |
| 单节非鉴权失败自动重试一次；token 失效重登后重试整批 | 网络抖动更稳 |
| 当前校区成功后，后台静默预取另一校区 | 切校区直接命中缓存，无等待 |
| 切换到刚加载/预取且 60 秒内的校区不再重复请求 | 减少无谓网络往返 |
| 加载文案改为「并行查询 14 个节次，通常 1–2 秒完成」 | 与实际体感一致 |

实测汇总：

- 真实接口集成测试（JVM + 桌面网络）：登录 353 ms；西土城 14 节并发 674 ms，含登录总耗时 **1.03 s**；沙河 14 节并发 583 ms，含登录总耗时 **0.94 s**。
- Android 15 模拟器：点击登录后约 **1.2 秒**截图，页面已显示西土城第 1 节 70 间空教室且标记「实时 / 刚刚更新」；点击刷新后 **0.9 秒**内完成；切到沙河约 **0.8 秒**内显示 84 间（命中后台预取）。
- 对照：旧接口同一时刻西土城 8.4 s、沙河 13.8 s，双校区串行约 23–25 s。

## 立即安装

### 方法一：手机直接安装

把 `dist/ClassGap-BUPT-v1.1.0.apk` 传到安卓手机，点击文件并允许「安装未知来源应用」即可。已安装 1.0.0 的设备可直接覆盖安装（versionCode 2）。

### 方法二：ADB 安装

```powershell
adb install -r dist\ClassGap-BUPT-v1.1.0.apk
```

首次打开会进入登录页，输入学号与密码即可。应用只访问北邮官方学生移动教务 `https://jwglweixin.bupt.edu.cn`。

## 界面预览

截图为 Android 15（Pixel 6 模拟器，1080×2400）上的实际运行画面，使用测试账号登录后截取；账号在界面中已脱敏，截图中不包含密码。

| 登录页 | 西土城 · 今日空教室 |
| --- | --- |
| ![登录页](docs/screenshots/01-login.png) | ![西土城空教室](docs/screenshots/02-west-overview.png) |

| 教室卡片与 14 段空闲条 | 教室节次详情 |
| --- | --- |
| ![教室卡片](docs/screenshots/03-west-room-cards.png) | ![节次详情](docs/screenshots/04-room-detail.png) |

| 个人页与隐私说明 | 沙河 · 按楼栋筛选 |
| --- | --- |
| ![个人页](docs/screenshots/05-profile.png) | ![沙河楼栋筛选](docs/screenshots/06-shahe-building-filter.png) |

## 与参考网站的异同

功能参考 [where-to-study.cn](https://where-to-study.cn/) 的「空教室」查询：支持西土城 / 沙河双校区、按节次与楼栋筛选、双列教室卡片、空闲节次可视化。

「课隙」的独立设计：

- **主题不同**：电光蓝 × 暖纸白 × 阳光黄，视觉语言是「课表卡片 + 雷达圈」；参考网站是墨绿 / 深色主题。所有图标、标识（蓝底白色教室板 + 黄色圆点）均为自绘，没有使用参考站素材。
- **移动端优先**：一屏内完成选节次、看楼栋数量、筛选与浏览；顶部固定显示当前 / 下一节空教室数量。
- **14 段空闲条**：每间教室底部用 14 段色条展示全天节次；点开卡片可看 14 节详细状态。
- **更细的筛选**：楼栋、座位数（≥60 / ≥100 / ≥150）、教室号搜索、只看收藏；收藏的教室优先排序。
- **更快的数据链路**：使用官方前端同款快速空闲教室接口并 14 节并发，实测 1 秒级返回；参考站及公开实现通常调用较慢的 `todayClassrooms`。
- **隐私默认收紧**：无广告、无统计、无第三方服务器；仅在勾选「记住账号和密码」时，使用 Android Keystore 内的 AES-256-GCM 密钥加密保存凭据。

范围说明：聚焦「当天实时空教室查询」，不包含周课表、个人课表导入或教室借用功能。

## 功能清单

- **登录**
  - 学号 / 密码输入、密码显示切换、键盘下一步与完成提交
  - 表单校验与清晰错误提示（账号密码错误、超时、网络不可达、接口异常）
  - 勾选「记住账号和密码」后本机加密保存；冷启动自动登录
  - 未勾选则退出或关闭应用后需重新输入
- **空教室查询**
  - 双校区：西土城校区（`campusId=01`）、沙河校区（`campusId=04`）
  - 仅查询当天；跨天后自动丢弃旧缓存并重新获取
  - 14 节次多选：所选节次**全部空闲**的教室才会出现
  - 快捷选择：此刻 / 全天空闲 / 不限时段；首次打开按当前时间自动选中「正在上课」或「下一节」
  - 楼栋筛选并显示各楼栋命中数量（忽略当前楼栋选择，保留其他筛选条件）
  - 座位数下限、教室号 / 楼栋名搜索、只看收藏、一键重置筛选
  - 收藏持久化，收藏教室在当前校区内优先展示
  - 双列教室卡片、14 段空闲条、详情 BottomSheet（14 节状态图例）
  - 顶部大数字：当前节（课间显示下一节）可用教室数；节次结束后显示今日有空教室总数
- **刷新与缓存**
  - 每个校区独立缓存当天结果；缓存不包含账号、密码或 token
  - 右上角刷新按钮；回到前台时，数据超过 60 秒会自动刷新
  - 当前校区加载完成后在后台预取另一校区；切到 60 秒内已加载/预取的校区直接使用缓存，不转圈
  - 每 30 秒更新一次时钟、节次状态与相对时间文案
  - token 过期时自动重新登录一次；仍失败才回到登录页
- **个人页**
  - 脱敏展示已登录学号、连接状态
  - 当前校区收藏数、今日空教室总数
  - 数据来源与隐私说明、当前是否保存密码
  - 清除空教室缓存、退出登录（二次确认）、清除全部本地数据（二次确认）
- **错误处理**
  - 已有缓存时刷新失败：保留缓存并显示提示条，不清空当前可用结果
  - 无缓存且失败：展示错误卡片与重试按钮
  - 后台预取失败静默忽略，用户切换校区时再走正常加载与报错

## 数据来源说明（必读）

### 为什么使用 `jwglweixin.bupt.edu.cn`

北京邮电大学教务系统有两个入口：

| 入口 | 地址 | 说明 |
| --- | --- | --- |
| 桌面教务 | `https://jwgl.bupt.edu.cn/` | 强智科技登录页，登录参数有前端混淆；教室借用模块主要面向教职工 |
| 官方学生移动教务 | `https://jwglweixin.bupt.edu.cn/bjyddx` | 同一套学号密码，免验证码；学生端「空教室」数据 |

「课隙」直接访问官方学生移动教务 `jwglweixin.bupt.edu.cn`，不伪造「已直连桌面教务」，也不抓取或模拟浏览器页面。

### 使用的接口

1. 登录

   - `POST https://jwglweixin.bupt.edu.cn/bjyddx/login`
   - `Content-Type: application/x-www-form-urlencoded; charset=UTF-8`
   - 表单：`userNo=<学号>&pwd=<密码>`
   - 请求头带 `Origin`、`Referer: https://jwglweixin.bupt.edu.cn/sjd/#/login`
   - 成功响应：`{"code":"1","Msg":"登录成功！","data":{"token":"..."}}`

2. 快速空闲教室（按节次）

   - `GET https://jwglweixin.bupt.edu.cn/bjyddx/student/getIdleClassroom`
   - 查询参数：`date=YYYY-MM-DD&nodeId=01..14&buildingId=&campusId=01|04&jslx=05`
   - 请求头带 `token`、`Referer: https://jwglweixin.bupt.edu.cn/sjd/`
   - 该接口是移动教务 `/sjd/` 前端「空闲教室」页面实际调用的接口；`nodeId` 为两位节次编号，`jslx=05` 为「多媒体教室」。
   - 成功响应：`{"code":"1","Msg":"success","data":[{"teachingBuildingName":"校本部-主楼","classroomList":[{"classroomname":"主-501-503","seatnumber":"54","time":"2026-12-25","idletime":"01小节", ...}]}]}`
   - 单节没有空闲教室时返回 `code:"0"` 且 `Msg` 含「未查询到空闲教室~」，按该节为空集合处理。
   - 14 个节次由应用并发请求（最多 6 路并发，单节失败重试一次），合并为每间教室的 14 节空闲矩阵。

3. 响应解析与筛选规则

   - **展示教室名取 `classroomname`**（如 `主-501-503`、`2-336`、`教学实验综合楼-N208`、`智慧教学楼-105`），`classroomnumber` 只是数据库编号，不展示；容量取 `seatnumber`。
   - **楼栋归一化**
     - 西土城仅保留官方「今日空闲教室」同款主要教学楼：`教2`、`教3`、`教4`、`主楼`（`未来学习大楼` 归入 `主楼`）；不包含教1、在线教学楼、图书馆、体育场等。
     - 沙河仅保留：`教学实验综合楼N`、`教学实验综合楼S`、`智慧教学楼`；`教学实验综合楼-N208` 拆为楼栋 `教学实验综合楼N` + 教室号 `208`。
   - **教室筛选**：剔除名称含「研究生 / 预科 / 报告厅 / 虚拟 / 会议室 / 多功能」的专用场地；教室号必须为 3–4 位数字（或 `501-503` 这种连通教室号）。
   - **去重与合并**：同一教室在同一节次可能因数据库重复记录出现多次，按 `楼栋-教室号` 去重；同一教室在多节出现时合并 `availableSlots`；容量取首个有效正值。
   - 接口返回的 `idletime` 是单节名称，不用于还原多节区间。
   - 解析失败或 `code:"1"` 却缺少 `data` 数组时抛出 `ClassroomParseException`，不会把异常响应当成「0 间空教室」。

### 与原官方「今日空闲教室」名单的关系

快速接口返回的教室集合是原 `todayClassrooms` 名单的**实用超集**。2026-12-25 同日同刻对比（已固化为单元测试夹具）：

| 校区 | 原 `todayClassrooms` 名单 | 快速接口逐节对比 | 快速接口筛选后展示 | 增加的真实多媒体教室 |
| --- | --- | --- | --- | --- |
| 西土城 `01` | 61 间 | 61 / 61 全部存在，逐节空闲状态 0 不一致 | 82 间（教2 10、教3 34、教4 14、主楼 24） | 21 间，几乎全为全天空闲教室 |
| 沙河 `04` | 106 间 | 106 / 106 全部存在，逐节空闲状态 0 不一致 | 109 间（教学实验综合楼N 39、S 36、智慧教学楼 34） | 3 间（如 N-404、N-519、N-523），均为真实多媒体教室 |

也就是说：原官方页面会列出的每一间教室，在「课隙」里都能找到且 14 节空闲状态完全一致；多出的少量教室都是主教学楼内真实可用的多媒体教室，并非误入的报告厅、实验室或研究生专用教室。第 1 节口径下，西土城显示 70 间、沙河 84 间（顶部大数字随当前时间对应的节次变化）。

### 节次时间

| 节次 | 时间 | 节次 | 时间 |
| --- | --- | --- | --- |
| 第 1 节 | 08:00–08:45 | 第 8 节 | 14:45–15:30 |
| 第 2 节 | 08:50–09:35 | 第 9 节 | 15:40–16:25 |
| 第 3 节 | 09:50–10:35 | 第 10 节 | 16:35–17:20 |
| 第 4 节 | 10:40–11:25 | 第 11 节 | 17:25–18:10 |
| 第 5 节 | 11:30–12:15 | 第 12 节 | 18:30–19:15 |
| 第 6 节 | 13:00–13:45 | 第 13 节 | 19:20–20:05 |
| 第 7 节 | 13:50–14:35 | 第 14 节 | 20:10–20:55 |

时间判断全部使用 `Asia/Shanghai`，与手机当前时区设置无关。

### 接口限制

- 快速接口单节通常 140–600 ms；14 节并发 + 登录实测约 0.7–1.1 秒，但仍受校园网 / 移动网络质量影响，弱网下会更慢。
- 教务接口属于校方系统，未来可能调整字段、路径或增加风控；如接口变更，只需适配 `BuptApiClient` 与 `ClassroomParser`，界面层不需改动。
- 空教室数据仅供参考，临时调课、教室借用、临时封楼等请以现场及教务系统为准。

## 隐私与安全

- **仅一个权限**：`android.permission.INTERNET`。没有存储、定位、通讯录、相机等权限。
- **只连官方域名**：`https://jwglweixin.bupt.edu.cn`；`usesCleartextTraffic=false`，禁止明文 HTTP。
- **凭据保存**
  - 未勾选「记住账号和密码」：账号只在内存中用于本次登录，退出或关闭应用后不保留密码；登录成功后清空内存中的表单密码。
  - 勾选「记住账号和密码」：在 Android Keystore 中生成不可导出的 AES-256-GCM 密钥（别名 `classgap_credentials_aes_key`），加密后以 `v1:<iv>:<ciphertext>` 写入应用私有 SharedPreferences（`classgap_secure_auth`）；没有明文密码落盘。
  - 登录接口返回的 `token` **只保存在内存**，不写入 SharedPreferences 或缓存文件。
  - 退出登录、登录失效、密码错误时都会清除已保存的加密凭据。
- **本地数据**
  - 收藏、上次校区、当日空教室缓存保存在应用私有 SharedPreferences（`classgap_local`）；缓存只有楼栋、教室号、容量与空闲节次。
  - `allowBackup=false`、`fullBackupContent=false`，不参与系统云备份。
  - 提供「清除空教室缓存」「退出登录」「清除全部本地数据」三个入口，后两者需要弹窗确认。
- **不收集数据**：没有广告 SDK、统计 SDK、崩溃上报或第三方服务器；应用不会打印密码、token 或完整响应。
- **测试账号**：开发时使用的测试账号没有被写入源码、资源、测试夹具、README 或 APK；真实接口冒烟测试只从环境变量读取凭据。

## 工程结构

```text
.
├─ app/
│  ├─ build.gradle.kts
│  ├─ proguard-rules.pro
│  └─ src/
│     ├─ main/
│     │  ├─ AndroidManifest.xml
│     │  ├─ java/com/classgap/bupt/
│     │  │  ├─ MainActivity.kt          # 单 Activity + 边到边 + 应用入口 ClassGapApp
│     │  │  ├─ ClassGapViewModel.kt     # 状态机、登录/刷新、14 节并发、后台预取、自动重登
│     │  │  ├─ data/
│     │  │  │  ├─ Models.kt             # Campus / 节次 / Room / BeijingTime
│     │  │  │  ├─ BuptApiClient.kt      # 官方移动教务 HTTPS 客户端（快速接口、连接复用）
│     │  │  │  ├─ ClassroomParser.kt    # 快速接口解析、筛选、楼栋归一化、自然排序
│     │  │  │  ├─ RoomRules.kt          # 筛选、排序、楼栋计数、节次文案
│     │  │  │  └─ Storage.kt            # Keystore 加密凭据 + 本地缓存/收藏
│     │  │  └─ ui/
│     │  │     ├─ Theme.kt              # 电光蓝 × 暖纸白 × 阳光黄
│     │  │     ├─ Components.kt         # BrandMark / HeaderRadar / 底部栏
│     │  │     ├─ LoginScreen.kt        # 恢复中与登录页
│     │  │     ├─ HomeScreen.kt         # 空教室主页、筛选、卡片、详情 BottomSheet
│     │  │     └─ ProfileScreen.kt      # 个人页、隐私说明、清数据与确认弹窗
│     │  └─ res/                        # 字符串、颜色、主题、自适应图标
│     └─ test/
│        ├─ java/com/classgap/bupt/
│        │  ├─ ClassroomParserTest.kt   # 新旧真实夹具解析、官方名单一致性 + 合成边界用例
│        │  ├─ RoomRulesTest.kt         # 筛选排序 + 节次/时间规则
│        │  └─ BuptApiIntegrationTest.kt# 可选真实接口快速链路测试（环境变量）
│        └─ resources/fixtures/         # 新接口 14 节响应、官方对照响应（均已脱敏）
├─ docs/
│  ├─ 测试与验收记录.md
│  └─ screenshots/                      # 模拟器实拍截图
├─ dist/
│  ├─ ClassGap-BUPT-v1.1.0.apk          # 可安装 APK
│  └─ ClassGap-BUPT-v1.1.0-source.zip   # 源码、文档与 APK 打包
├─ gradle/wrapper/
├─ build.gradle.kts
├─ settings.gradle.kts
├─ gradle.properties
├─ gradlew / gradlew.bat
└─ README.md
```

## 本地构建

### 环境

- JDK 17 及以上（本次使用 JDK 21.0.10 验证）
- Android SDK：`platforms;android-35`、`build-tools;35.0.0`、`platform-tools`
- Gradle Wrapper 8.9（随工程提供）
- Android Gradle Plugin 8.7.3，Kotlin 2.0.21，Compose BOM 2024.12.01

设置 SDK 路径（不要提交 `local.properties`）：

```powershell
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME
```

### 构建调试 APK

```powershell
.\gradlew.bat --no-daemon --console=plain assembleDebug
```

输出：`app/build/outputs/apk/debug/app-debug.apk`

> 本工程 `gradle/wrapper/gradle-wrapper.properties` 的 `distributionUrl` 指向腾讯云镜像 `https://mirrors.cloud.tencent.com/gradle/gradle-8.9-bin.zip`，因为本机访问 `services.gradle.org` 无法下载；如你的网络可以访问官方地址，可改回 `https://services.gradle.org/distributions/gradle-8.9-bin.zip`。其余依赖来自 `google()` 与 `mavenCentral()`，本次构建可正常下载。

### 签名说明

`dist/ClassGap-BUPT-v1.1.0.apk` 使用 Android 默认 debug 证书签名（APK Signature Scheme v2），可直接安装到个人手机，适合作为自用 / 验收包。若要上架应用商店或长期分发，请自行生成 release 签名并配置 `signingConfigs`，不要把 keystore 和密码提交到仓库。`app/build.gradle.kts` 已包含 release 构建的 R8 混淆配置，但未内置生产密钥。

## 测试

### 自动化测试

```powershell
# 离线单元测试（真实接口用例会自动跳过）
.\gradlew.bat --no-daemon --console=plain testDebugUnitTest

# 连同真实接口冒烟测试一起运行（PowerShell 示例，凭据只通过环境变量传入）
$env:BUPT_TEST_USER = '你的学号'
$env:BUPT_TEST_PASS = '你的密码'
.\gradlew.bat --no-daemon --console=plain testDebugUnitTest
Remove-Item Env:BUPT_TEST_PASS
```

1.1.0 交付前验证结果：**24 / 24 通过**（解析 13、筛选与时间规则 10、真实接口 1）。真实接口用例实测登录 353 ms；西土城 82 间、14 节并发 674 ms、含登录 1.03 s；沙河 109 间、14 节并发 583 ms、含登录 0.94 s。详细记录见 [`docs/测试与验收记录.md`](docs/测试与验收记录.md)。

### 模拟器实机验证

在 Android 15（API 35，Pixel 6，x86_64，1080×2400，WHPX 加速）模拟器上完成：

1. 安装并启动 1.1.0，检查登录页布局与 edge-to-edge 表现。
2. 输入测试账号提交登录，约 1.2 秒后截图：西土城已显示第 1 节 70 间、楼栋计数（教2 10 / 教3 29 / 教4 12 / 主楼 19）、「实时」「刚刚更新」，无旧版 10–25 秒等待。
3. 点击刷新，0.9 秒内完成并显示「刚刚更新」。
4. 切换到沙河，约 0.8 秒内显示 84 间（命中后台预取，无加载卡）。
5. 选择楼栋「教学实验综合楼N」：30 间，卡片教室号 103 / 104 / 105 / 108 与容量、14 段空闲条正常。
6. 打开「教2-201」详情 BottomSheet，确认 180 座、12 / 14 节空闲与 14 节矩阵。
7. 打开「我的」，确认版本号 v1.1.0、脱敏学号 `2025 **** 06`、西土城今日空教室 82 间。
8. `adb shell am force-stop` 后冷启动，自动登录并展示缓存/实时数据。
9. `logcat` 未发现 `FATAL EXCEPTION`。

### APK 校验

- 文件：`dist/ClassGap-BUPT-v1.1.0.apk`
- 大小：9,019,535 字节（约 8.60 MiB）
- SHA-256：`F4E324AE4B2F7257D422964CD3D173DB292127C22FA8E7D5CA291419F7EFEF3C`
- `aapt2 dump badging`：`package: name='com.classgap.bupt' versionCode='2' versionName='1.1.0'`，`minSdkVersion:'26'`，`targetSdkVersion:'35'`，应用名「课隙」
- `apksigner verify`：通过，APK Signature Scheme v2，证书 `CN=Android Debug`

## 已知限制与免责声明

- **非官方工具**：本项目是学生自用的非官方客户端，与北京邮电大学官方无关；因接口调整、账号风控或校园网策略变化导致的问题，需要按实际情况适配。
- **只查当天**：不支持选择其他日期，也没有周视图 / 个人课表排除功能。
- **名单口径**：快速接口筛选后的教室集合比原官方「今日空闲教室」名单略多（西土城 +21、沙河 +3，均为真实多媒体教室且多数全天空闲）；原官方名单中的教室 100% 包含且逐节状态一致。
- **接口耗时**：正常情况下单校区含登录约 0.7–1.1 秒；弱网、教务系统繁忙时会变慢，应用仍保留 10 秒连接 / 15 秒读取超时与单节重试一次。
- **debug 签名**：仅适合个人安装；生产分发请重新签名。
- **数据准确性**：空教室列表来自教务系统实时返回，临时调课、借用、临时封楼等以现场为准。

## 调研参考

接口路径、响应字段与楼栋命名规则调研阶段参考了以下 MIT 开源项目（仅用于核对协议与解析规则，应用代码为独立编写）：

- `Nemoyuzx/where_to_study`（where-to-study.cn 的开源实现）
- `Nemoyuzx/WTS-bupt-unOfficial-mcp`（北邮空教室 MCP 工具）

Gradle Wrapper 使用标准 Gradle 8.9 脚本与 `gradle-wrapper.jar`。