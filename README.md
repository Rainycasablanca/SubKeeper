# 订阅管家 SubKeeper

一款原生 iOS 订阅管理 App，帮你记录所有自动续费的服务，提前提醒扣费，并看清每个月的订阅支出。

## 功能

- **总览**：每月 / 每年订阅支出、本月待付金额、未来 30 天即将扣费、试用到期提醒、支出构成和花费最高的订阅。
- **订阅列表**：按类别筛选、搜索、排序；左滑可暂停或删除；详情页显示下次扣费、每月折合、累计已付、订阅时长和接下来 5 次扣费。
- **添加订阅**：内置常见服务模板（Netflix、爱奇艺、ChatGPT、iCloud+ 等），每个模板带对应标识，也可以自定义任何定期支出。
- **信用卡年费**：收录 245 张收年费的信用卡，添加页按发卡行分组（国内按银行，如招商银行、工商银行各一组）：国内的招行、工行、建行、中行、中信、浦发、平安、民生、兴业、华夏、广发、农行、邮储、北京银行、宁波银行，以及美国 Chase、American Express、Citi、Bank of America、Wells Fargo、HSBC、Capital One、Barclays、Bilt、U.S. Bank、Truist 在售的全部年费卡（个人卡和商务卡，含航司、酒店联名卡），以及 Schwab / Morgan Stanley 白金卡和已停止申请、仍有人持有的老卡（Ritz-Carlton、Plum、EveryDay Preferred、Classic Green 等）。列表和添加页显示发卡行公布的真实卡面。国内卡的卡面和年费取自各银行官网（平安银行官网年费页、民生银行官网收费名录、浦发银行信用卡业务收费项目表、华夏银行产品与服务价目名录等）。年费是 2026 年 12 月核对的参考金额，达标减免或首年免年费的可以改成实际扣费。
- **通讯话费**：国内的中国移动、中国电信、中国联通，以及美国的 T-Mobile、AT&T、Verizon、Visible、Mint Mobile、US Mobile、Google Fi、Tello、Red Pocket，月费为主流单线套餐的参考价，可按自己的套餐修改。
- **保险**：美国车险 / 房屋险（State Farm、GEICO、Progressive、Allstate、USAA、Liberty Mutual、Farmers、Nationwide、Travelers、American Family、Lemonade）和医疗险（UnitedHealthcare、Aetna、Cigna、Kaiser Permanente、Oscar），保费为粗略的全美平均参考值。
- **账单周期**：每天 / 每周 / 每月 / 每年，支持“每 2 周”“每季度”等自定义间隔；支持免费试用。
- **付款日历**：按月查看每天的扣费，彩色圆点对应各订阅。
- **统计**：按类别的环形图、近 6 个月实际扣费柱状图、按币种汇总、订阅花费排行。
- **主题色**：设置里可以选 8 种预设颜色或任意自定义颜色，按钮、总览卡片、日历和图表统一跟随；默认是和 App 图标一致的湖水青。
- **语言**：简体中文和 English，可在设置里切换，也可跟随系统。
- **币种**：每笔订阅单独选择人民币、美元、英镑或欧元。例如一笔每月 30 元，另一笔 ChatGPT 每月 20 美元。合计金额按欧洲央行每个工作日公布的参考汇率折算。
- **扣费提醒**：本地通知，可设置提前几天和提醒时间。
- **数据**：基于 SwiftData 保存在本机，可导出 CSV。

## 运行

需要 Xcode 16 或更新版本（最低支持 iOS 17）。

```bash
open SubKeeper.xcodeproj
```

工程由 [XcodeGen](https://github.com/yonaskolb/XcodeGen) 根据 `project.yml` 生成。修改 `project.yml` 或增删文件后运行：

```bash
xcodegen generate
```

命令行构建和测试：

```bash
xcodebuild -project SubKeeper.xcodeproj -scheme SubKeeper \
  -destination 'platform=iOS Simulator,name=iPhone 18 Pro' test
```

启动时传入 `-seedSampleData YES` 会载入示例数据；Debug 构建下 `-initialTab stats` 可以直接打开指定标签页（`dashboard`、`subscriptions`、`calendar`、`stats`、`settings`）；正式版每次启动都进入总览。

## 安卓版

`android/` 是用 Kotlin + Jetpack Compose 写的安卓版（最低支持 Android 8.0），功能和 iOS 版一致。界面的液态玻璃效果是自己写的（`ui/glass/`，没有用第三方库）：实时采样玻璃后面的画面，做模糊、边缘折射和高光。Android 13 及以上是完整效果，Android 12 只有模糊，更早的系统显示为半透明底色。服务模板、卡面和品牌图标不另存一份：构建时直接从 `SubKeeper/Models/ServiceTemplate.swift` 和 `SubKeeper/Assets.xcassets` 读取，版本号取自 `project.yml`，所以 iOS 这边加了卡，安卓重新打包就会带上。

```bash
cd android
./gradlew assembleRelease          # 输出 app/build/outputs/apk/release/app-release.apk
./gradlew testDebugUnitTest        # 单元测试
./gradlew recordRoborazziDebug     # 在电脑上渲染各页面截图（app/build/outputs/roborazzi）
```

正式包需要签名：把签名文件放在 `android/release.jks`，并在 `android/keystore.properties` 写好 `storeFile`、`storePassword`、`keyAlias`、`keyPassword`（这两个文件不进 git）。GitHub Actions 的 `Build APK` 工作流从仓库密钥 `ANDROID_KEYSTORE_BASE64` 和 `ANDROID_KEYSTORE_PASSWORD` 读取签名，打好的 APK 会附到对应版本的 Release 上。所有版本必须用同一个签名，否则手机无法覆盖安装更新。

## 项目结构

```
SubKeeper/
  App/            App 入口和标签页
  Models/         订阅数据模型、账单周期计算、服务模板、示例数据
  Features/       总览、订阅列表与详情、添加/编辑、日历、统计、设置
  DesignSystem/   主题色、图标卡片等通用组件
  Services/       本地通知、CSV 导出
  Utilities/      格式化、颜色、设置项
SubKeeperTests/   账单周期和汇率计算的单元测试
android/          安卓版（Kotlin + Compose）
```
