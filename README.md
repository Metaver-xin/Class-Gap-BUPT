# 课隙 · 北邮空教室（ClassGap BUPT）

> 在西土城和沙河，把课间留给下一间好教室。

「课隙」是一个可直接安装在 Android 手机上的原生校园助手：使用北邮教务账号登录，查询西土城与沙河校区的空教室，按教室查看完整课表（含非本人课程的具体课名、教师、周次与班级），并接入北邮教学云查看课程、作业、教师课件、提交作业与查询教务最终成绩；个人课表已并入教学云「课表」标签，无需登录教学云也能查看。

1.4.0 在 1.3.0 的基础上继续做**交互改版**：**原有电光蓝 × 暖纸白 × 阳光黄主题、头部雷达圈、圆角卡片与空教室/教室课程等基础功能保持不变**；①「个人课表」从底部独立项并入「教学云」，顶部形成「课程 / 作业 / 课表 / 成绩」四个标签，底部导航精简为四项；②底部栏改为纵向图标 + 文字、选中项带圆角药丸底色；③课程详情中的「课程作业」与「教师课件」从上下堆叠改为**两个互斥选项**，点哪个只显示哪个，选项栏固定在标题与课程信息下方，切换时各自从内容顶部开始。

- **应用名称**：课隙
- **包名**：`com.classgap.bupt`
- **版本**：1.4.0（versionCode 5）
- **系统要求**：Android 8.0 及以上（minSdk 26），targetSdk 35
- **技术栈**：Kotlin + Jetpack Compose + Material 3 + Android Keystore + Android WebView（仅用于教学云 CAS 登录与课件在线预览）+ 系统 `HttpURLConnection` / `org.json`，无第三方 SDK
- **可安装包**：`dist/ClassGap-BUPT-v1.4.0.apk`（debug 签名，可直接侧载；已安装 1.2.0 / 1.3.0 的设备可覆盖升级）

## 1.4.0 更新：个人课表并入教学云 + 底部栏优化 + 课程详情双选项

| 改动 | 说明 |
| --- | --- |
| 个人课表并入「教学云」 | 底部不再保留独立「个人课表」；教学云顶部四个标签为「课程 / 作业（带待办数字角标）/ 课表 / 成绩」。点「课表」直接显示完整个人课表（周切换、回到本周、课表网格、点击课块看课程/教室详情） |
| 课表无需登录教学云 | 教学云未登录时，顶部标签与「课表」仍可正常使用（个人课表走北邮教务账号）；课程、作业、成绩仍提示登录教学云 |
| 入口与刷新联动 | 教室课程页「查看个人课表 ›」改为直接切入「教学云 → 课表」；课表标签下头部副标题显示「个人课表 · 来自北邮教务系统」，头部刷新按钮改为刷新课表；切走再切回保留已选教学周 |
| 底部栏精简为四项 | 「空教室 / 教室课程 / 教学云 / 我的」等宽排列；每项改为纵向图标 + 标签（20dp 图标 + 3dp 间距 + 10.5sp 文字），选中项使用圆角 20dp 的药丸背景、电光蓝前景与浅蓝描边；教学云保留珊瑚红数字角标 |
| 课程详情双选项 | 标题栏和课程信息卡下方固定「课程作业」与「教师课件」两个选项：左侧显示作业数量与待完成数，右侧显示课件文件总数；选中项为电光蓝底白字，未选中为白底；**只渲染当前选中项的内容**，不再同时展示两栏 |
| 选项内容与状态 | 选「课程作业」显示全宽作业卡片（状态、截止时间、查看详情），点击进入作业详情、提交与批改查看保持不变；选「教师课件」显示按章节分组的全宽课件卡片与「预览」，课件预览与浏览器打开保持不变；两选项均保留加载中、空状态与失败重试 |
| 独立滚动与回到顶部 | 两个选项各自维护滚动位置，切换选项时从该选项内容顶部开始；选项栏固定在列表上方，向下滚动课件或作业时仍可随时切换 |

### 1.3.0 已有能力（v1.4.0 保留）

| 能力 | 说明 |
| --- | --- |
| 教室完整课表 | 点开任意教室，显示当天 14 节的**全校真实排课**：课程名、教师、周次、班级；不再只区分「本人 / 他人占用」 |
| 教学周过滤 | 按教室详情所选日期计算教学周与星期，只展示该周实际开设的课程；无法定位教学周时展示整学期并给出提示 |
| 教学云登录与课程 | 应用内 WebView 完成北邮统一身份认证（CAS），不截取或保存教学云密码；展示当前学期 14 门课程（教师、学院、课程性质、课程编号），支持搜索 |
| 课程作业与提交 | 作业列表与状态（待提交 / 已提交 / 已批改 / 已驳回）、截止时间；详情展示要求、满分、开始时间、班级、教师附件、我的提交与成绩评语；可提交时在 App 内填写文字 + 附件正式提交 |
| 教师课件与预览 | 按教学章节分组展示 PPT / PDF / DOCX 等课件与大小；支持应用内在线预览与浏览器打开 / 下载 |
| 作业未完成提醒 | 教学云页与「我的」页均可设置提醒开关；刷新到待完成作业时发送系统通知，点击通知直达教学云 |
| 成绩查询 | 从网页版教务读取最终成绩：加权绩点、加权平均分、所修门数、所修总学分、按学期筛选与课程成绩列表 |
| 系统返回 | 返回键逐级关闭课件预览 / 登录弹窗 / 作业详情 / 课程详情 / 教室详情，不会直接退出应用 |

### 界面主题与基础功能保持不变

- 主题色板保持 `电光蓝 #165DFF / 深蓝 #0B3BC4 / 暖纸白 #F5F2EA / 阳光黄 #FFC83D / 珊瑚 #FF6B4A / 薄荷绿 #16A36A`，头部雷达圈、蓝底白板标识、圆角卡片与选中项蓝色药丸语言未变。
- 空教室主页、教室课程页、教室详情 BottomSheet、个人课表网格与课程详情交互未改动；仅将个人课表挂载到教学云「课表」标签并为底部栏换用新的四项纵向布局。
- 缓存、刷新、自动重登、后台预取、Keystore 加密记住账号与密码、退出与清数据二次确认、1.1.0 起的秒级空教室查询链路全部保留。

## 立即安装

### 方法一：手机直接安装

把 `dist/ClassGap-BUPT-v1.4.0.apk` 传到安卓手机，点击文件并允许「安装未知来源应用」即可。已安装 1.2.0 / 1.3.0 的设备可直接覆盖安装（versionCode 5）。

### 方法二：ADB 安装

```powershell
adb install -r dist\ClassGap-BUPT-v1.4.0.apk
```

首次打开进入登录页，使用学号与密码登录移动教务即可使用空教室、教室课程，以及教学云内的个人课表。进入「教学云」的「课程 / 作业 / 成绩」标签后按页面提示在应用内 WebView 完成北邮统一身份认证（CAS），登录后即可查看课程、作业、课件、提交作业与查询成绩。

## 界面预览

截图为 Android 15（Pixel 6 模拟器，1080×2400）上的实际运行画面，使用测试账号登录后截取；页面中的学号已脱敏（`2025 **** 06`），统一身份认证登录页截图为空白表单，不包含密码。

### 1.4.0 改版页面实拍

| 新版四项底部栏（首页） | 教学云 · 四个顶部标签（课程 / 作业 / 课表 / 成绩） |
| --- | --- |
| ![新版底部栏](docs/screenshots/v14-home-bottom-bar.png) | ![教学云四标签](docs/screenshots/v14-cloud-tabs.png) |

| 教学云 · 嵌入的个人课表（第 17 周） | 教学云 · 成绩查询 |
| --- | --- |
| ![教学云课表](docs/screenshots/v14-timetable-embedded.png) | ![成绩查询](docs/screenshots/v14-grades.png) |

| 课程详情 · 选中「课程作业」只显示作业 | 课程详情 · 选中「教师课件」只显示课件 |
| --- | --- |
| ![课程作业选项](docs/screenshots/v14-course-detail-assignments.png) | ![教师课件选项](docs/screenshots/v14-course-detail-courseware.png) |

| 课程详情 · 空数据课程的双选项空状态 | 从「教师课件」打开 PPT 在线预览 |
| --- | --- |
| ![课程详情空状态](docs/screenshots/v14-course-detail-empty.png) | ![课件预览](docs/screenshots/v14-courseware-preview.png) |

### 1.3.0 已有页面（1.4.0 保留）

> 下面截图拍摄于 v1.3.0，其中底部五项导航（含独立「个人课表」）为旧版布局；v1.4.0 已调整为四项，个人课表并入教学云「课表」标签，页面内的功能与卡片风格保持不变。

| 教学云 · 课程列表 | 教学云 · 课程详情（作业 + 课件） |
| --- | --- |
| ![教学云课程列表](docs/screenshots/v13-cloud-loaded.png) | ![教学云课程详情](docs/screenshots/v13-cloud-course-detail.png) |

| 教师上传的课件列表（按章节） | 课件在线预览（PPT 实际渲染） |
| --- | --- |
| ![教师课件列表](docs/screenshots/v13-cloud-course-resources.png) | ![课件预览](docs/screenshots/v13-cloud-courseware-preview.png) |

| 作业与提醒（待完成 2 项） | 作业详情 + 应用内提交表单 |
| --- | --- |
| ![作业与提醒](docs/screenshots/v13-cloud-assignments.png) | ![作业详情与提交](docs/screenshots/v13-cloud-submit-form.png) |

| 已批改作业详情（100/100 + 附件） | 作业图片附件预览 |
| --- | --- |
| ![已批改详情](docs/screenshots/v13-cloud-graded-detail.png) | ![图片附件预览](docs/screenshots/v13-cloud-image-preview.png) |

| 教务最终成绩查询 | 教室完整课表（非本人课程具体信息） |
| --- | --- |
| ![成绩查询](docs/screenshots/v13-cloud-grades.png) | ![教室完整课表](docs/screenshots/v13-room-full-timetable.png) |

| 教学云统一身份认证登录（WebView） |
| --- |
| ![教学云登录](docs/screenshots/v13-login-cas.png) |

### 1.2.0 起已有页面（保持不变）

| 登录页 | 西土城 · 今日空教室 |
| --- | --- |
| ![登录页](docs/screenshots/01-login.png) | ![西土城空教室](docs/screenshots/02-west-overview.png) |

| 教室卡片与 14 段空闲条 | 教室节次详情 |
| --- | --- |
| ![教室卡片](docs/screenshots/03-west-room-cards.png) | ![节次详情](docs/screenshots/04-room-detail.png) |

| 沙河 · 按楼栋筛选 | 教室课程（沙河 · 12/26 今天） |
| --- | --- |
| ![沙河楼栋筛选](docs/screenshots/06-shahe-building-filter.png) | ![教室课程](docs/screenshots/07-classroom-courses.png) |

| 个人课表（第 18 周） | 课表课程详情 |
| --- | --- |
| ![个人课表](docs/screenshots/09-timetable.png) | ![课程详情](docs/screenshots/08-course-detail.png) |

| 从课表跳转到教室当天安排 |
| --- |
| ![教室课程详情](docs/screenshots/10-room-course-detail.png) |

## 与参考网站的异同

功能参考 [where-to-study.cn](https://where-to-study.cn/) 的空教室查询思路：支持西土城 / 沙河双校区、按节次与楼栋筛选、双列教室卡片、空闲节次可视化。「课隙」的独立设计：

- **主题不同**：电光蓝 × 暖纸白 × 阳光黄，视觉语言是「课表卡片 + 雷达圈」；参考网站是墨绿 / 深色主题。所有图标、标识（蓝底白色教室板 + 黄色圆点）均为自绘，没有使用参考站素材。
- **移动端优先**：一屏内完成选节次、看楼栋数量、筛选与浏览；顶部固定显示当前 / 下一节空教室数量。
- **14 段空闲条**：每间教室底部用 14 段色条展示全天节次；点开卡片可看 14 节详细状态。
- **更细的筛选**：楼栋、座位数（≥60 / ≥100 / ≥150）、教室号搜索、只看收藏；收藏的教室优先排序。
- **更快的数据链路**：使用官方前端同款快速空闲教室接口并 14 节并发，实测 1 秒级返回；参考站及公开实现通常调用较慢的 `todayClassrooms`。
- **教室完整课表**：1.3.0 起不再停留在「有课 / 空闲」，而是把每间教室当天的真实课程（课名、教师、周次、班级）展示出来，并可按教学周过滤。
- **教学云闭环**：课程、作业、教师课件预览、未完成提醒与 App 内提交作业连成完整闭环，并补充教务最终成绩查询。
- **隐私默认收紧**：无广告、无统计、无第三方服务器；仅在勾选「记住账号和密码」时使用 Android Keystore 内的 AES-256-GCM 密钥加密保存凭据；教学云只保存加密后的会话 Cookie，不保存教学云密码。

## 功能清单

- **登录（保留）**
  - 学号 / 密码输入、密码显示切换、键盘下一步与完成提交
  - 表单校验与清晰错误提示（账号密码错误、超时、网络不可达、接口异常）
  - 勾选「记住账号和密码」后本机加密保存；冷启动自动登录；未勾选则退出后需重新输入
- **底部栏（1.4.0 改版）**
  - 四项等宽：空教室 / 教室课程 / 教学云 / 我的；删除原独立「个人课表」项
  - 纵向图标（20dp）+ 3dp 间距 + 文字（10.5sp）；选中项为圆角 20dp 药丸底色 + 电光蓝前景 + 浅蓝描边
  - 「教学云」项保留待办作业数字角标；再次点击当前已选中的「教学云」会回到课程/作业列表
- **空教室查询（保留原功能）**
  - 双校区：西土城校区（`campusId=01`）、沙河校区（`campusId=04`）
  - 主页保持「今日实时」；跨天自动丢弃旧缓存并重新获取
  - 14 节次多选：所选节次**全部空闲**的教室才会出现
  - 快捷选择：此刻 / 全天空闲 / 不限时段；首次打开按当前时间自动选中「正在上课」或「下一节」
  - 楼栋筛选并显示各楼栋命中数量、座位数下限、教室号 / 楼栋名搜索、只看收藏、一键重置筛选
  - 收藏持久化并优先展示；双列教室卡片、14 段空闲条、详情 BottomSheet
  - 详情内「查看教室课程安排」直达该教室当天的 14 节课程安排
  - 顶部大数字：当前节（课间显示下一节）可用教室数；节次结束后显示今日有空教室总数
- **教室课程（1.2.0 新增，1.3.0 增强）**
  - 校区切换（西土城 / 沙河）、周日期条（周一到周日 7 天）、左右切周、「今天」快速回到今日
  - 任意选中日期调用 `getIdleClassroom` 获取该校区 14 节空闲矩阵，反向推导每间教室的占用节次
  - 搜索教室号、楼栋筛选及数量、双列教室卡片、14 段占用条、收藏按钮
  - 点开 BottomSheet：空闲 / 有课 / 本人课程统计与 14 节时间轴
  - **1.3.0 教室完整课表**：按教室所属楼栋从网页版教务抓取整栋楼学期课表，按所选日期的教学周与星期过滤，逐节显示课程名、教师、周次、班级；本人课程带「本人」标记；教学周无法确定时显示整学期课程并提示
  - 已适配楼栋：西土城 教2 / 教3 / 教4 / 主楼（未来学习大楼）、沙河 教学实验综合楼 N/S、智慧教学楼；沙河「综合教学楼 N/S」暂未适配，会在详情内提示
  - 整栋课表按楼栋缓存 10 分钟；打开教室详情时按需加载，不阻塞空闲列表
  - 教室详情底部「查看个人课表 ›」直接跳到教学云的「课表」标签（1.4.0）
- **个人课表（1.2.0 新增，1.4.0 并入教学云「课表」标签）**
  - 入口：底部「教学云」→ 顶部「课表」标签；不再占用底部独立导航项，且查看课表本身不依赖教学云登录
  - 首次进入自动拉取节次模式 `kbjcmsid`、教学周列表与当前周课表；默认展示当前周；切走再切回保留已选周
  - 周切换卡片（‹ ›、回到本周、1–22 周横向 chip）、课表摘要、7 天表头（今天高亮）与 14 节 × 7 天课块网格；同一课程连续节次合并为跨格色块（沿用 `TimetableScreen` 嵌入模式）
  - 本周课程列表；点击课块或列表项打开课程详情；课程详情内「查看该教室当天安排」跳到教室课程页并自动打开对应教室
- **教学云（1.3.0 新增，1.4.0 改版）**
  - 登录：应用内 WebView 打开北邮统一身份认证 CAS 页面；登录成功后自动回到教学云；WebView 仅加载 `auth.bupt.edu.cn` / `ucloud.bupt.edu.cn` 等官方地址；会话过期时清除教学云会话并要求重新登录
  - 顶部用户卡片：姓名、学院与专业、当前学期、课程门数；右上角刷新（10 分钟内缓存，可手动刷新）
  - 顶部四标签（1.4.0）：课程 / 作业（带待办数字角标）/ 课表 / 成绩；教学云未登录时仍显示标签栏，课表可直接使用，其余标签展示登录提示与功能说明
  - 课程中心：课程卡片（课程名、教师、学院、课程性质）、搜索、待办角标（如「2 项待办」）
  - 课程详情（1.4.0 改版）：课程信息卡；下方固定「课程作业 / 教师课件」两个互斥选项，**选择哪个就只展示哪个**；作业选项显示数量与待完成数，内容为全宽作业列表（状态、截止时间、查看详情）；课件选项显示文件总数，内容为按章节分组的全宽文件列表（文件名、扩展名、大小、预览）；选项栏在列表滚动时保持可见，切换选项从顶部开始显示，并保留加载中 / 空状态 / 失败重试
  - 作业与提醒：顶部提醒开关卡片与「去设置」入口；全部 / 待完成 / 已提交筛选；作业卡片显示课程、标题、截止时间、状态
  - 作业详情：作业要求全文、截止时间、满分、开始时间与班级、教师附件（查看）、我的提交（文字 + 附件查看）、成绩与评语；可提交时展示文字输入框与附件选择
  - 应用内提交作业：`＋ 添加附件` 拉起系统文件选择器（最多 10 个，单个 ≤ 30MB，单次合计 ≤ 100MB）；先上传附件再调用教学云提交接口；提交前给出「提交即向教学云正式提交」的提示；提交成功后刷新详情与待办
  - 课件预览：全屏弹窗内嵌 WebView；PPT / PPTX / PDF / Office 文档走教学云在线预览，图片用内嵌 `<img>` 页面渲染；加载失败显示重试与「在浏览器打开」；右上角与底部提供「浏览器打开 / 下载」
  - 作业未完成提醒：开关状态持久化；Android 13+ 首次开启请求通知权限；刷新发现待完成作业时发送系统通知（同待办签名 6 小时内不重复打扰）；点击通知打开教学云「作业与提醒」
  - 成绩查询：加权绩点、加权平均分、所修门数、所修总学分；按学期筛选 chip（如 2025-2026-2 / 2025-2026-1）；课程成绩列表（学分、绩点、考核方式、课程性质、学时、成绩）；支持手动刷新
- **刷新与缓存（保留并扩展）**
  - 每个校区独立缓存当天结果；缓存不包含账号、密码或 token
  - 右上角刷新按钮；回到前台时，数据超过 60 秒自动刷新
  - 当前校区加载完成后在后台预取另一校区；切到 60 秒内已加载/预取的校区直接使用缓存
  - 每 30 秒更新一次时钟、节次状态与相对时间文案
  - token 过期时自动重新登录一次并重试当前请求；仍失败才回到登录页
  - 「清除本地缓存」同时清理空教室、教室课程、课表与教学云内存/磁盘缓存；退出登录或登录失效同样重置
- **个人页**
  - 脱敏展示已登录学号、连接状态、当前校区收藏数与今日空教室总数
  - 「教学云与提醒」卡片：作业未完成提醒开关、北邮教学云账号登录状态（脱敏）
  - 数据来源与隐私说明；清除本地缓存、退出登录（二次确认）、清除全部本地数据（二次确认）
- **错误处理**
  - 已有缓存时刷新失败：保留缓存并显示提示条
  - 无缓存且失败：展示错误卡片与重试按钮；后台预取失败静默忽略
  - 课表某周加载失败：保留当前周并提示可重试
  - 教学云接口失败：保留已加载内容并提示；登录过期回到教学云登录弹窗；课件预览失败提供重试与浏览器打开

## 查询速度

### 空教室与课表：延续 1.1.0 的秒级链路

1.0.0 使用的 `todayClassrooms` 接口由服务端一次性计算整个校区，实测每次固定耗时 8–15 秒。1.1.0 改用移动教务前端「空闲教室」页面实际调用的快速接口，1.2.0 / 1.3.0 完整保留该链路：

| 改造 | 效果（2026-12-26 实测，见测试记录） |
| --- | --- |
| `GET /bjyddx/student/getIdleClassroom` 逐节接口（`jslx=05`，多媒体教室） | 单节响应 TTFB 约 100–600 ms，一条 30–45 KB |
| 14 个节次并发请求，信号量限制最多 6 路并发 | 西土城 14 节 **1.21 s**，沙河 **0.34 s** |
| 去掉每次请求后的 `disconnect()`，复用 TLS 连接 | 第二轮请求直接复用连接池 |
| 单节非鉴权失败自动重试一次；token 失效重登后重试整批 | 网络抖动更稳 |
| 当前校区成功后，后台静默预取另一校区 | 切校区直接命中缓存，无等待 |
| 切换到刚加载/预取且 60 秒内的校区不再重复请求 | 减少无谓网络往返 |
| 课表接口 `curriculum` 单次返回整周，节次模式与教学周只取一次 | 当前周课表请求 **149 ms** |
| 教室课程页切日期：命中已加载的「校区 + 日期」不重查 | 多日有课数据也维持 1 秒级 |

实测汇总（2026-12-26 本地 JVM + 真实接口）：

- 登录 **658 ms**；西土城 14 节并发 **1.21 s**、含登录 **1.87 s**（74 间）；沙河 14 节并发 **0.34 s**、含登录 **1.00 s**（108 间）。
- 课表初始化：节次模式 + 教学周 + 当前周课表合计 **149 ms**，当前周（第 17 周）12 门课。
- Android 15 模拟器：冷启动自动登录后空教室主页已显示「刚刚更新」；底部切到「教室课程」、教学云「课表」在 1–3 秒内渲染完成。
- 1.4.0 课表嵌入教学云后复用同一套课表加载与内存缓存（节次模式 + 教学周 + 当前周课表合计约 149 ms）；首次切入课表无需额外网络请求之外的重复初始化。
- 对照：旧接口同一时刻西土城 8.4 s、沙河 13.8 s，双校区串行约 23–25 s。

### 1.3.0 新增能力的耗时与加载策略

| 能力 | 策略与实测 |
| --- | --- |
| 教室完整课表 | 进入教室详情后才按楼栋拉取整栋课表（一次请求覆盖整栋楼全学期），之后按教室过滤；内存按楼栋缓存 10 分钟。不拖慢空教室主页与教室卡片首屏 |
| 教学云主页 | 登录会话恢复后顺序请求用户信息 → 当前学期 → 课程列表 → 作业汇总（并行拉取各课程作业后汇总）；模拟器实测切到教学云 tab 后 3 秒内完成加载并显示 14 门课程与待办角标 |
| 课程详情 | 课程作业与教师课件按课程按需加载；资源树必须在 POST 请求下获取；同一课程结果缓存 10 分钟；1.4.0 中两个选项只在客户端切换显示，选中即渲染，无额外网络请求 |
| 成绩查询 | 新进程首次进入「成绩」tab 实测约 **2.7 秒**完成（含 uiautomator 轮询开销），之后命中内存缓存；可随时点「刷新」重新拉取 |
| 课件预览 | 点击「预览」后先请求 `preview-url`，再在 WebView 中加载；PPT 实测约 5 秒内渲染出幻灯片；失败时显示重试/浏览器打开，不会卡死在空白页 |

## 数据来源说明（必读）

本应用只访问北邮官方域名，按功能分别使用三套官方入口，均为 HTTPS：

| 入口 | 地址 | 用途 |
| --- | --- | --- |
| 官方学生移动教务 | `https://jwglweixin.bupt.edu.cn/bjyddx` | 空教室、教室占用矩阵、个人课表 |
| 网页版教务（强智科技） | `https://jwgl.bupt.edu.cn/` | 教室完整课表（全校排课）、教务最终成绩 |
| 北邮教学云 | `https://ucloud.bupt.edu.cn/`、`https://apiucloud.bupt.edu.cn`、`https://auth.bupt.edu.cn` | CAS 登录、课程、作业、课件、附件上传与提交、成绩入口 |

### 1. 学生移动教务（空教室 / 个人课表）

1. **登录**：`POST https://jwglweixin.bupt.edu.cn/bjyddx/login`，表单 `userNo`、`pwd`，响应 `data.token`。
2. **快速空闲教室**：`GET /bjyddx/student/getIdleClassroom?date=YYYY-MM-DD&nodeId=01..14&buildingId=&campusId=01|04&jslx=05`；14 节并发（最多 6 路），合并为每间教室的 14 节矩阵。
3. **节次模式 / 教学周 / 个人课表**：`POST /bjyddx/Get_sjkbms`、`POST /bjyddx/teachingWeek`、`POST /bjyddx/student/curriculum?week=&kbjcmsid=`；`student/curriculum` 仅返回登录账号本人课程。
4. **筛选规则**：展示名取 `classroomname`，容量取 `seatnumber`；西土城只保留 教2 / 教3 / 教4 / 主楼（未来学习大楼），沙河保留 教学实验综合楼 N/S、智慧教学楼；剔除研究生 / 预科 / 报告厅 / 虚拟 / 会议室 / 多功能等专用场地；按 `楼栋-教室号` 去重。

### 2. 网页版教务（教室完整课表 / 成绩）

- **登录流程**：`GET /` → `POST /Logon.do?method=logon&flag=sess` 获取 `scode#sxh` 混淆参数 → `POST /Logon.do?method=logon` 提交 `userAccount / userPassword / encoded` → 跟随 302 获取会话；成功后复用到课表与成绩请求。
- **教室完整课表**：
  - 入口 `GET /jsxsd/kbcx/kbxx_classroom`（可选学期 `xnxqh`、节次模式 `kbjcmsid` 默认 `9475847A3F3033D1E05377B5030AA94D`）；
  - 查询 `POST /jsxsd/kbcx/kbxx_classroom_ifr`，表单含 `xnxqh / kbjcmsid / skyx / xqid / jzwid / skjsid / skjs / zc1 / zc2 / skxq1 / skxq2 / jc1 / jc2`，按楼栋 id 抓取整栋楼学期课表；
  - 楼栋 id：西土城 教2=`20`、教3=`21`、教4=`22`、主楼（未来学习大楼）=`59D5CE4D8DB44E5F8AAE1F61D70E679A`；沙河 教学实验综合楼=`3`、智慧教学楼=`A5E94D8FAA174D27B73839EB4EE1A551`。
  - 解析：读取 `table#kbtable` 的星期列与 14 节行，识别 `kbcontent1` 课程块中的课程名、教师、周次、班级；教师拆分对常见课程名（如「信息论与编码」）做了保护，避免把课名尾部误判为教师。
  - 真实样本回归：教三 30 间 / 1978 条、教四 16 / 714、主楼 37 / 1814、教学实验综合楼 86 / 3809、智慧教学楼 34 / 1888；教师拆分覆盖 1775/1978（教三）、3587/3809（教综）、1669/1888（智慧楼）。
- **教务最终成绩**：
  - `GET /jsxsd/kscj/cjcx_query` 获取表单页与学期列表；
  - `POST /jsxsd/kscj/cjcx_list` 表单 `kksj='' / kcxz='' / kcmc='' / xsfs='max'`；
  - 解析课程成绩、学分、绩点、考核方式、课程性质、学时、成绩，并按教务口径计算加权绩点、加权平均分、所修门数、所修总学分；
  - 真实样本回归：37 门课程、所修总学分 69.3、加权绩点 3.5679、加权平均分 87.0758，学期 `2025-2026-2`（18 门）与 `2025-2026-1`（19 门）。

### 3. 北邮教学云（课程 / 作业 / 课件 / 提交 / 提醒）

- **登录**：在应用内 WebView 加载 `https://auth.bupt.edu.cn/authserver/login?service=https://ucloud.bupt.edu.cn`（移动端会呈现 `loginIframe` 的 `/authserver/cas/login-mobile.html`）；用户自行输入学号密码完成登录，应用不读取表单内容；登录成功后从 WebView Cookie 中提取 `iClass-token`、`iClass-identity` 等会话字段，加密保存到本机；教学云密码不保存。
- **请求头**：`Authorization: Basic <教学云公开前端常量>`、`Tenant-Id: 000000`、`Blade-Auth: <iClass-token>`、`identity: <iClass-identity>`。
  - **不发送 `Cookie` 请求头**：实测 Android 端将 URL 解码后的 `iClass-user-info` / `iClass-real-name`（含中文）写入 `Cookie` 请求头会导致教学云网关返回 HTTP 500；只保留 `Blade-Auth` / `identity` 后接口恢复正常。
- **接口清单**：
  - 用户与学期：`GET /ykt-basics/info`、`GET /ykt-site/base-term/current`
  - 课程：`GET /ykt-site/site/list/student/current?current=1&size=100`、`GET /ykt-site/site/detail?id=`
  - 作业：`POST /ykt-site/work/student/list`（`siteId / userId / keyword / current / size / studentAssignmentStatus / status / sortColumn / sortType`）、`GET /ykt-site/work/detail?assignmentId=`、`GET /ykt-site/work/submit-view?assignmentId=`、`POST /ykt-site/work/submit`
  - 课件资源：`POST /ykt-site/site-resource/tree/student?siteId=&userId=`（必须 POST，GET 返回 405）、`GET /blade-source/resource/preview-url?resourceId=`、`GET /blade-source/resource/list/byId?resourceIds=`
  - 附件上传：`POST /blade-source/resource/upload/biz`（multipart：`file`、`userId`、`bizType=3`），返回的 `data` 即 `resourceId`
- **作业状态口径**：`status`：1 未开始 / 2 进行中 / 3 已截止；`assignmentStatus`：99 未提交 / 0 已提交 / 1 已批改 / 2 已驳回。可提交条件：进行中且未提交/驳回；已截止但允许逾期补交（`isOvertimeCommit=0`）同样允许提交。提交载荷包含 `attachmentIds`、去尾部空白的 `assignmentContent`、`assignmentId`、`assignmentType`、`userId`、`groupId`、`commitId`。
- **附件限制**：App 侧最多 10 个、单文件 ≥ 30MB 直接拦截、单次提交附件合计 ≤ 100MB（教学云网页端另按类型限制，如文档 100MB、PPT 300MB、视频 200MB 等）。
- **课件预览**：`preview-url` 返回 `previewUrl`（带下载签名的 `fileucloud.bupt.edu.cn` 链接）与 `onlinePreview`（`https://ucloud.bupt.edu.cn/office/...`）；PPT/PPTX/DOC/DOCX/XLS/XLSX/PDF 走在线预览并拼接编码后的 `previewUrl`；PNG/JPG 等图片用内嵌 `<img>` 的本地 HTML 在 WebView 中显示（图片直链带 `Content-Disposition: attachment`，WebView 直接导航只会触发下载而不会显示）。
- **成绩**：教学云「成绩」tab 实际读取的是网页版教务的最终成绩（来源标注 `jwgl.bupt.edu.cn`），而非教学云过程成绩（过程成绩接口当前返回为空，未接入）。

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

## 隐私与安全

- **权限**：`INTERNET` 与 `POST_NOTIFICATIONS`（Android 13+ 作业未完成提醒所需，首次开启提醒时动态申请，可拒绝并随时在系统设置中关闭）；无存储、定位、通讯录、相机等权限；文件附件通过系统文件选择器（SAF）选择，应用不申请外部存储权限。
- **只连官方域名**：`jwglweixin.bupt.edu.cn`、`jwgl.bupt.edu.cn`、`auth.bupt.edu.cn`、`ucloud.bupt.edu.cn`、`apiucloud.bupt.edu.cn`、`fileucloud.bupt.edu.cn`；`usesCleartextTraffic=false`，禁止明文 HTTP；WebView 仅用于教学云 CAS 登录与课件预览，禁用文件访问。
- **凭据保存**
  - 未勾选「记住账号和密码」：账号只在内存中用于本次登录，退出或关闭应用后不保留密码；登录成功后清空内存中的表单密码。
  - 勾选「记住账号和密码」：在 Android Keystore 中生成不可导出的 AES-256-GCM 密钥（别名 `classgap_credentials_aes_key`），加密后以 `v1:<iv>:<ciphertext>` 写入应用私有 SharedPreferences（`classgap_secure_auth`）；没有明文密码落盘。
  - 登录接口返回的 `token` **只保存在内存**，不写入 SharedPreferences 或缓存文件。
  - 教学云会话 Cookie（`iClass-token` 等）单独使用 Keystore 密钥加密保存，可随时在「教学云」中退出清除；**不保存教学云密码**，统一身份认证在 WebView 内由用户自行输入完成。
  - 退出登录、登录失效、密码错误时都会清除已保存的加密凭据。
- **本地数据**
  - 收藏、上次校区、当日空教室缓存、提醒开关保存在应用私有 SharedPreferences（`classgap_local`）；缓存只有楼栋、教室号、容量与空闲节次。
  - 个人课表、教室完整课表、课程/作业/课件/成绩仅保存在本次进程内存（教学云会话除外），退出登录、清除缓存或跨天 ticker 会重置。
  - `allowBackup=false`、`fullBackupContent=false`，不参与系统云备份。
  - 提供「清除本地缓存」「退出登录」「清除全部本地数据」三个入口，后两者需要弹窗确认。
- **不收集数据**：没有广告 SDK、统计 SDK、崩溃上报或第三方服务器；应用不会打印密码、token 或完整响应。
- **作业提交安全**：提交前明确提示会向教学云正式提交并改变作业状态；验收阶段没有对真实账号执行最终提交，仅验证到选择附件、表单就绪与提交按钮可用。
- **测试账号**：开发与验收使用的测试账号没有被写入源码、资源、测试夹具、README、日志或 APK；真实接口冒烟测试只从环境变量读取凭据。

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
│     │  │  ├─ MainActivity.kt               # 单 Activity + 边到边 + 四项导航分发 + BackHandler
│     │  │  ├─ ClassGapViewModel.kt          # 状态机、登录/缓存、14 节并发、预取、课表、教室课表、教学云、成绩
│     │  │  ├─ CloudUiState.kt               # 教学云 UI 状态（课程/作业/课表/成绩/预览/提醒）
│     │  │  ├─ data/
│     │  │  │  ├─ Models.kt                  # Campus / 节次 / Room / BeijingTime
│     │  │  │  ├─ BuptApiClient.kt           # 移动教务 HTTPS 客户端（登录、空闲教室、节次模式、教学周、课表）
│     │  │  │  ├─ ClassroomParser.kt         # 快速接口解析、筛选、楼栋归一化、自然排序
│     │  │  │  ├─ CurriculumModels.kt        # 教学周日期、课程、课表模型与匹配结果
│     │  │  │  ├─ CurriculumParser.kt        # 个人课表解析、周次归一化、教室占用匹配
│     │  │  │  ├─ RoomNames.kt               # 教室名归一化、简称、课表教室匹配 key
│     │  │  │  ├─ RoomRules.kt               # 筛选、排序、楼栋计数、节次文案
│     │  │  │  ├─ JwglWebClient.kt           # 网页版教务客户端（登录、教室完整课表、最终成绩）
│     │  │  │  ├─ RoomTimetableParser.kt     # 整栋课表 HTML 解析、教师/周次/班级拆分、楼栋映射与筛选
│     │  │  │  ├─ UCloudModels.kt            # 教学云模型、作业状态规则、预览地址转换
│     │  │  │  ├─ UCloudClient.kt            # 教学云 API 客户端（课程/作业/资源/上传/提交/预览）
│     │  │  │  ├─ AssignmentNotifier.kt      # 作业未完成提醒通知渠道与通知发送
│     │  │  │  └─ Storage.kt                 # Keystore 加密凭据/云会话 + 本地缓存/收藏/提醒偏好
│     │  │  └─ ui/
│     │  │     ├─ Theme.kt                   # 电光蓝 × 暖纸白 × 阳光黄
│     │  │     ├─ Components.kt              # BrandMark / HeaderRadar / 四项纵向底部栏（教学云角标）
│     │  │     ├─ LoginScreen.kt             # 恢复中与登录页
│     │  │     ├─ HomeScreen.kt              # 空教室主页、筛选、卡片、详情 BottomSheet
│     │  │     ├─ RoomCoursesScreen.kt       # 教室课程页、日期条、教室 14 节课程详情（含完整课表）
│     │  │     ├─ TimetableScreen.kt         # 个人课表网格、周切换、课程详情（支持 embedded 嵌入教学云）
│     │  │     ├─ CloudScreen.kt             # 教学云主页：课程 / 作业与提醒 / 嵌入课表 / 成绩
│     │  │     ├─ CloudLoginDialog.kt        # 教学云 CAS WebView 登录弹窗
│     │  │     ├─ CloudCourseDetailScreen.kt # 课程详情：课程作业 / 教师课件 二选一选项
│     │  │     ├─ CloudAssignmentDetailScreen.kt # 作业详情、批改结果、提交表单与附件
│     │  │     ├─ CloudPreviewDialog.kt      # 课件/附件预览弹窗（WebView + 失败兜底）
│     │  │     └─ ProfileScreen.kt           # 个人页、教学云与提醒、隐私说明、清数据与确认弹窗
│     │  └─ res/                             # 字符串、颜色、主题、自适应图标、通知小图标
│     └─ test/
│        ├─ java/com/classgap/bupt/
│        │  ├─ ClassroomParserTest.kt        # 新旧真实夹具解析、官方名单一致性 + 合成边界用例
│        │  ├─ RoomRulesTest.kt              # 筛选排序 + 节次/时间规则
│        │  ├─ CurriculumParserTest.kt       # 周次归一化、嵌套兜底、节次解析、课程匹配
│        │  ├─ RoomNamesTest.kt              # 教室名归一化与教室匹配 key
│        │  ├─ JwglWebClientTest.kt          # 网页版教务登录参数/课表表单/成绩表单构造
│        │  ├─ RoomTimetableParserTest.kt    # 整栋课表解析、教师拆分保护、周次过滤、楼栋映射
│        │  ├─ UCloudModelsTest.kt           # 作业可提交规则、预览 URL 转换、HTML 文本清洗
│        │  └─ BuptApiIntegrationTest.kt     # 可选真实接口快速链路 + 课表切周测试（环境变量）
│        └─ resources/fixtures/              # 新接口 14 节响应、官方对照响应（均已脱敏）
├─ docs/
│  ├─ 测试与验收记录.md
│  └─ screenshots/                           # 模拟器实拍截图
├─ dist/
│  ├─ ClassGap-BUPT-v1.4.0.apk               # 当前可安装 APK（1.4.0 / versionCode 5）
│  ├─ ClassGap-BUPT-v1.4.0-source.zip        # 源码、文档与 APK 打包
│  ├─ ClassGap-BUPT-v1.3.0.apk               # 上一版本，保留备查
│  ├─ ClassGap-BUPT-v1.3.0-source.zip
│  ├─ ClassGap-BUPT-v1.2.0.apk
│  └─ ClassGap-BUPT-v1.2.0-source.zip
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
.\gradlew.bat --no-daemon --console=plain testDebugUnitTest assembleDebug
```

输出：`app/build/outputs/apk/debug/app-debug.apk`

> 本工程 `gradle/wrapper/gradle-wrapper.properties` 的 `distributionUrl` 指向腾讯云镜像 `https://mirrors.cloud.tencent.com/gradle/gradle-8.9-bin.zip`，因为本机访问 `services.gradle.org` 无法下载；如你的网络可以访问官方地址，可改回 `https://services.gradle.org/distributions/gradle-8.9-bin.zip`。其余依赖来自 `google()` 与 `mavenCentral()`。

### 签名说明

`dist/ClassGap-BUPT-v1.4.0.apk` 使用 Android 默认 debug 证书签名（APK Signature Scheme v2），可直接安装到个人手机，适合作为自用 / 验收包。若要上架应用商店或长期分发，请自行生成 release 签名并配置 `signingConfigs`，不要把 keystore 和密码提交到仓库。`app/build.gradle.kts` 已包含 release 构建的 R8 混淆配置，但未内置生产密钥。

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

1.4.0 交付前验证结果（测试集与 1.3.0 相同）：共 **47 项**，**45 项通过、0 failed、2 项跳过**（`BuptApiIntegrationTest` 2 项需环境变量，离线自动跳过）：

| 测试类 | 数量 | 结果 |
| --- | --- | --- |
| `ClassroomParserTest` | 13 | 通过 |
| `RoomRulesTest` | 10 | 通过 |
| `CurriculumParserTest` | 6 | 通过 |
| `RoomNamesTest` | 4 | 通过 |
| `JwglWebClientTest` | 3 | 通过 |
| `RoomTimetableParserTest` | 6 | 通过 |
| `UCloudModelsTest` | 3 | 通过 |
| `BuptApiIntegrationTest` | 2 | 跳过（需真实接口环境变量） |

1.2.0 真实接口用例实测（2026-12-26，不含凭据/token）：

```text
[live] login 658ms
[live] campus=01 rooms=74 fetch14=1208ms total=1866ms
[live] campus=04 rooms=108 fetch14=339ms total=997ms
[live] curriculum mode=9475847A3F3033D1E05377B5030AA94D weeks=1..22 currentWeek=17 courses=12 149ms
[live] curriculum week=18 courses=13 days=2026-12-28..2027-01-03
```

详细记录见 [`docs/测试与验收记录.md`](docs/测试与验收记录.md)。

### 模拟器实机验证（最终 v1.4.0 build 覆盖安装后）

在 Android 15（API 35，Pixel 6，x86_64，1080×2400，WHPX 加速）模拟器 `classgap_pixel` 上完成；逐项截图见 `docs/screenshots/v14-*.png`，完整步骤与结果见 [`docs/测试与验收记录.md`](docs/测试与验收记录.md)：

1. 新版底部栏：覆盖安装并冷启动后，首页显示四项等宽导航「空教室 / 教室课程 / 教学云 / 我的」，纵向图标 + 标签，选中项为浅蓝药丸；教学云带待办数字角标。`v14-home-bottom-bar.png`
2. 教学云顶部标签：登录后顶部为「课程 / 作业 2 / 课表 / 成绩」四项；默认「课程」显示 2026 秋季 14 门课程、待完成 2 项。`v14-cloud-tabs.png`
3. 个人课表并入教学云：点「课表」直接显示第 17 周（12 门课 · 28 节）课表网格与周切换条；切到其他底部 tab 再回教学云仍停在课表标签；未登录教学云时课表标签依旧可用（`CloudTab.TIMETABLE` 分支不依赖会话）。`v14-timetable-embedded.png`
4. 教室课程联动：教室详情底部「查看个人课表 ›」跳到「教学云 → 课表」，触发课表加载。
5. 课程详情双选项（`大学物理B（下）· 李志曈`）：默认选中「课程作业」（10 项），只显示全宽作业列表；点「教师课件」（共 41 个文件）后只显示按章节分组的课件，作业区不再同时出现；选项栏固定在顶部，滚动课件后仍可见。`v14-course-detail-assignments.png`、`v14-course-detail-courseware.png`
6. 滚动位置与返回：在「教师课件」向下滚动后切回「课程作业」，作业列表从顶部开始显示；进入「作业10」详情再按返回，回到课程详情且仍保持「课程作业」选项；课件预览（电场强度通量 高斯定理.ppt）关闭后仍保持「教师课件」选项与顶部位置；再次返回回到教学云课程列表。`v14-courseware-preview.png`
7. 空数据课程：`大学物理B（下）· 王鲁橹` 的选项副标题显示「暂无作业 / 共 0 个文件」，选「课程作业」显示空状态卡片，选「教师课件」显示未上传课件提示。`v14-course-detail-empty.png`
8. 成绩标签：点「成绩」正常加载教务最终成绩（加权绩点 3.57、加权平均分 87.1、37 门、69.3 学分，修读学期筛选正常），未再出现异常跳转课程详情或返回退出桌面。`v14-grades.png`
9. `logcat -b crash`：`com.classgap.bupt` 相关 `FATAL EXCEPTION` 命中 0 条（日志中唯一一条 `FATAL EXCEPTION: UiAutomation` 属于模拟器系统 UiAutomation 进程，不是本应用）。

### APK 校验

- 文件：`dist/ClassGap-BUPT-v1.4.0.apk`
- 大小：9,520,588 字节（约 9.08 MiB）
- SHA-256：`E755322E433F9C3F19E35EFC5D29A6683F435BDD41BC86E07872BFFBE2BB0EFF`
- `aapt2 dump badging`：`package: name='com.classgap.bupt' versionCode='5' versionName='1.4.0'`，`minSdkVersion:'26'`，`targetSdkVersion:'35'`，应用名「课隙」
- 权限：`android.permission.INTERNET`、`android.permission.POST_NOTIFICATIONS`（以及 AndroidX 自动合并的 `com.classgap.bupt.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`）
- `apksigner verify`：通过，APK Signature Scheme v2，证书 `CN=Android Debug`（证书 SHA-256 `7b09c17d4304ffcd412edc8ef252f6ab63b359f32fdce5b6805dccb6d0b903be`）

## 已知限制与免责声明

- **非官方工具**：本项目是学生自用的非官方客户端，与北京邮电大学官方无关；因接口调整、账号风控或校园网策略变化导致的问题，需要按实际情况适配。
- **教室完整课表范围**：已适配西土城 教2 / 教3 / 教4 / 主楼（未来学习大楼）、沙河 教学实验综合楼 N/S、智慧教学楼；沙河「综合教学楼 N/S」暂未确认对应楼栋 id，打开详情时会提示暂不支持，仍可查看空闲/有课占用。临时调课、借用、封楼等以现场与教务系统为准。
- **教室课表解析**：课程名与教师的拆分基于网页版教务的课程块文本规则，极少数不含常见分隔符或格式特殊的课程块可能把教师并入课名或拆错；教师拆分已覆盖绝大多数样本（教三 89.7%、教综 94.2%、智慧楼 88.4%）。
- **作业未完成提醒的范围**：提醒在应用打开并刷新教学云数据时检查待完成作业并发送系统通知（同一待办签名 6 小时内不重复）；应用被完全杀死时没有后台定时轮询或服务器推送，需要打开应用或刷新教学云后才会触发。
- **教学云会话有效期**：目前依赖 WebView 登录得到的 `iClass-token`；未实现 refresh token 自动续期，会话过期时会清除教学云会话并要求重新登录。重新登录只需在应用内 WebView 完成统一身份认证。
- **课件预览格式差异**：PPT / PPTX 课件与图片附件在应用内 WebView 实测可正常渲染；`新教材5.3习题更新最新版.docx` 在模拟器上教学云在线转换服务返回 0 页，预览页显示空白（查看器工具条 `1 / 0`），此时可点右上角「浏览器打开」或底部「下载 / 打开」用系统浏览器查看。预览失败/空白不是应用崩溃，不会影响其他功能。
- **课程详情选项切换范围**：1.4.0 中「课程作业」与「教师课件」一次只显示一个，点击另一个选项才切换；每个选项仅保存当前打开课程期间的滚动状态，退出课程详情再进入时默认回到「课程作业」并从顶部开始。课件加载状态与作业数据沿用 10 分钟课程缓存。
- **作业提交**：提交会真实改变教学云作业状态；验收时只验证了表单、附件选择与按钮可用，没有对真实账号点击最终提交。提交接口若返回业务错误，应用会保留已填内容并提示原因；大文件上传受校园网速度影响。
- **成绩口径**：成绩来自网页版教务最终成绩，更新频率取决于教务系统；教学云过程成绩未接入。加权绩点/平均分按教务返回的学分与绩点计算，与学校其他口径可能存在细微差别。
- **名单口径**：快速接口筛选后的教室集合比原官方「今日空闲教室」名单略多（西土城 +21、沙河 +3，均为真实多媒体教室且多数全天空闲）；原官方名单中的教室 100% 包含且逐节状态一致。
- **接口耗时**：空教室单校区含登录约 0.7–1.9 秒；教学云与成绩受校园网 / 教学云服务器响应影响，实测教学云主页 3 秒内、成绩约 2.7 秒，弱网下会更慢。
- **内存缓存**：课表、教室完整课表、课程、作业、课件与成绩仅保存在进程内存，杀掉 App 后重新获取；已登录时自动重拉。
- **debug 签名**：仅适合个人安装；生产分发请重新签名。
- **数据准确性**：空教室、课程、作业、成绩与提醒数据均来自北邮官方系统实时返回，仅供个人学习参考，临时变更以现场及官方系统为准。

## 调研参考

接口路径、响应字段与楼栋命名规则调研阶段参考了以下 MIT 开源项目（仅用于核对协议与解析规则，应用代码为独立编写）：

- `Nemoyuzx/where_to_study`（where-to-study.cn 的开源实现）
- `Nemoyuzx/WTS-bupt-unOfficial-mcp`（北邮空教室 MCP 工具）

Gradle Wrapper 使用标准 Gradle 8.9 脚本与 `gradle-wrapper.jar`。