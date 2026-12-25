# 订阅管家 SubKeeper

一款原生 iOS 订阅管理 App，帮你记录所有自动续费的服务，提前提醒扣费，并看清每个月的订阅支出。

## 功能

- **总览**：本月还要付多少、接下来是哪几笔，每一笔像商品一样陈列出来；下面是未来（或过去）12 个月的支出，手指滑过柱子可以逐月查看。
- **日历**：每个服务的图标直接落在扣费那天，付过的变灰；点某一天看当天明细，左右拖动翻月，跟着手指走。
- **订阅**：真正的信用卡插在卡包里，用真实卡面；App 订阅是带图标的清单，按类别分组并显示占比和每月合计；可搜索、排序，长按可暂停或删除。
- **详情**：图标或卡片从点击的位置飞进来，跟着手机和手指倾斜、反光，点一下会在空中再翻一圈；从左边缘滑动返回时，它会一直跟着手指。下面是折合每月每年、累计已付、接下来几次扣费。
- **动效**：开屏时图标从账单里散开再各自归位，切换页面时同一个图标会飞到新位置，添加成功从灵动岛弹出，新信用卡会先悬在卡包上方再插进去。系统开了“减弱动态效果”时会自动改成简单的淡入淡出。
- **底栏**：可以点，也可以按住左右拖；再点一次当前页就回到顶部。
- **添加订阅**：内置常见服务模板（Netflix、爱奇艺、ChatGPT、iCloud+ 等），每个模板带对应标识，也可以自定义任何定期支出；手动输入 Netflix 这类名字时，会自动带出官方图标。
- **信用卡年费**：收录 365 张收年费的信用卡，添加页按发卡行分组（国内按银行，如招商银行、工商银行各一组）：国内的招行、工行、建行、中行、交行、中信、浦发、平安、民生、兴业、华夏、广发、农行、邮储、北京银行、上海银行、宁波银行，以及美国 Chase、American Express、Citi、Bank of America、Wells Fargo、HSBC、Capital One、Barclays、Bilt、U.S. Bank、Truist 在售的全部年费卡（个人卡和商务卡，含航司、酒店联名卡），以及 Schwab / Morgan Stanley 白金卡和已停止申请、仍有人持有的老卡（Ritz-Carlton、Plum、EveryDay Preferred、Classic Green 等）。列表和添加页显示发卡行公布的真实卡面。国内卡的卡面和年费取自各银行官网（招商银行收费标准与各卡介绍页、交通银行和上海银行官网的卡片目录、平安银行官网年费页、民生银行官网收费名录、浦发银行信用卡业务收费项目表、华夏银行产品与服务价目名录等）。年费是 2026 年 12 月核对的参考金额，达标减免或首年免年费的可以改成实际扣费。
- **通讯话费**：国内的中国移动、中国电信、中国联通，以及美国的 T-Mobile、AT&T、Verizon、Visible、Mint Mobile、US Mobile、Google Fi、Tello、Red Pocket，月费为主流单线套餐的参考价，可按自己的套餐修改。
- **保险**：美国车险 / 房屋险（State Farm、GEICO、Progressive、Allstate、USAA、Liberty Mutual、Farmers、Nationwide、Travelers、American Family、Lemonade）和医疗险（UnitedHealthcare、Aetna、Cigna、Kaiser Permanente、Oscar），保费为粗略的全美平均参考值。
- **账单周期**：每天 / 每周 / 每月 / 每年，支持“每 2 周”“每季度”等自定义间隔；支持免费试用。
- **主题色**：设置里可以选预设颜色或任意自定义颜色，按钮、图表和选中的项目统一跟随；默认是系统蓝。
- **语言**：简体中文和 English，可在设置里切换，也可跟随系统。
- **币种**：每笔订阅单独选择人民币、美元、英镑或欧元。例如一笔每月 30 元，另一笔 ChatGPT 每月 20 美元。合计金额按欧洲央行每个工作日公布的参考汇率折算。
- **扣费提醒**：本地通知，可设置提前几天和提醒时间。
- **数据**：基于 SwiftData 保存在本机，可导出 CSV。

## 运行

需要 Xcode 16 或更新版本（最低支持 iOS 17）。用 Xcode 26 编译时，iOS 26 上会用系统的 Liquid Glass，其余情况显示为磨砂玻璃。

```bash
open SubKeeper.xcodeproj
```

工程由 [XcodeGen](https://github.com/yonaskolb/XcodeGen) 根据 `project.yml` 生成。修改 `project.yml` 或增删文件后运行：

```bash
xcodegen generate
```

一条命令导出未签名的 IPA（生成在项目根目录）：

```bash
./build-ipa.sh
```

命令行跑测试：

```bash
xcodebuild -project SubKeeper.xcodeproj -scheme SubKeeper \
  -destination 'platform=iOS Simulator,name=iPhone 18 Pro' test
```

启动时传入 `-seedSampleData YES` 会清空现有数据并载入示例；Debug 构建下 `-mode calendar` 可以直接打开指定页面（`overview`、`calendar`、`subscriptions`），`-skipSplash YES` 跳过开屏；正式版每次启动都进入总览。

## 安卓版

`android/` 是用 Kotlin + Jetpack Compose 写的安卓版（最低支持 Android 8.0），界面、动效和功能都和 iOS 版一致：三个页面、卡包、会跟着手机倾斜反光的卡片、开屏归位、从加号里长出来的添加页。从屏幕边缘滑动返回时，图标会一直跟着手指（Android 15 及以上）。

它的液态玻璃是自己写的（`ui/glass/`，没有用第三方库）：实时采样玻璃后面的画面，做模糊、调色、边缘弯折和高光，浓淡、阴影和圆角都按这个 App 在 iOS 26 上的截图量出来。按住标签栏，选中的标签会抬起成一颗放大镜片，跟着手指走；菜单从按钮里长出来，再缩回去。Android 13 及以上是完整效果，Android 12 没有边缘弯折，更早的系统是不透明的底板。边缘弯折和镜片动作的算法出自 [unzoid/liquid-glass](https://github.com/unzoid/liquid-glass)（MIT）。数字和英文用开源字体 Inter，中文用手机自带字体。这两份许可都在 `android/licenses/`。

服务模板、卡面和品牌图标不另存一份：构建时直接从 `SubKeeper/Models/ServiceTemplate.swift` 和 `SubKeeper/Assets.xcassets` 读取，版本号取自 `project.yml`，所以 iOS 这边加了卡，安卓重新打包就会带上。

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
  App/            App 入口
  Models/         订阅数据模型、账单周期计算、服务模板、示例数据
  Features/       总览/日历/订阅三个页面、详情、添加/编辑、设置
  DesignSystem/   颜色、动效参数、图标卡面、会倾斜反光的物件、灵动岛提示
  Services/       本地通知、CSV 导出
  Utilities/      格式化、颜色、设置项
SubKeeperTests/   账单周期、汇率和页面数据的单元测试
android/          安卓版（Kotlin + Compose）
```
