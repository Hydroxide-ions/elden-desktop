# Elden Desktop

给家里老人用的极简安卓桌面。开机就在，按 Home 永远回到这里，一次误触也不会「逃」出去。

> 为 OPPO A3x（Android 15 / ColorOS 15）写成，其他 Android 11+ 手机理论上可用，未逐一验证。

<p align="center">
  <img src="screenshots/01-home.png" width="24%" alt="首页">
  <img src="screenshots/02-contacts.png" width="24%" alt="联系人">
  <img src="screenshots/03-dialer.png" width="24%" alt="拨号">
  <img src="screenshots/05-incoming.png" width="24%" alt="来电">
</p>
<p align="center">
  <img src="screenshots/04-detail.png" width="24%" alt="联系人详情">
  <img src="screenshots/06-incall.png" width="24%" alt="通话中">
  <img src="screenshots/07-settings.png" width="24%" alt="设置">
  <img src="screenshots/08-apps.png" width="24%" alt="应用列表">
</p>

## 这是什么

老人用智能手机，问题往往不是「不会点」，而是：图标太多找不到、字体太小看不清、一不小心滑到别的地方就回不来、话费余额看不见。

Elden Desktop 把整台手机收成一个屏：

- **一屏到底**：时间、日期、天气、电量、话费 + 底部四个格子（设置 / 应用列表 / 中国移动 / 联系人）
- **大字**：所有文字按屏幕宽度整体缩放，320dp 的老机型也不会溢出
- **回得来**：三层兜底（默认桌面 / Device Owner 持久化 / 顶部红色「返回页面」胶囊）
- **念给你听**：点哪儿念哪儿，拨号按键逐位播报，22:30–06:00 自动静音
- **话费自动查**：每次挂断电话后自动给 10086 发 `ye`，把余额显示在首页，并把回执短信的通知清掉

## 功能

| 模块 | 说明 |
| --- | --- |
| 首页 | 大时钟、日期、天气（固定城市，可改 `Weather.java`）、电量与充电状态、话费余额 |
| 联系人 | 右划进入；只显示家属勾选过的人；末尾固定一张「＋ 添加联系人」卡片；长按卡片可拖动排序 |
| 详情页 | 大头像 + 名字 + 号码 + 绿色「打电话」大按钮 |
| 拨号盘 | 十宫格大按键（1–9 + 0），号码超 11 位自动缩字号，最多 20 位 |
| 通话 | 来电红/绿大按钮；通话中「免提 / 挂断」；挂断后直接回桌面 |
| 语音 | 点击即播报；夜间静音；通话中「正在呼叫 XXX」「电话已挂断」 |
| 应用列表 | 3 列大图标，列出手机里所有可启动应用 |
| 设置 | 联系人选择、悬浮胶囊开关、壁纸（含 7 套主题与每日随机）、动画档位、默认电话应用、锁桌面、静音/电源键挂断、话费查询、通知屏蔽 |
| 守护 | 前台服务 + 看门狗（离开桌面 0.9 秒拉回）+ 开机自启 + 顶部红色胶囊 |

## 主题与壁纸

内置 7 套主题壁纸（iOS 15 / 16 / 18 / 26 / 27 / 彩虹 1 / 彩虹 2），有明暗两套的会跟着深浅模式切换；也可以从相册选图（深色模式自动调暗）。「每日随机壁纸」打开后每天凌晨 4 点换一张。

所有面板都是**半透明白**（卡片 40% 左右、拨号面板 58% 左右），壁纸原样显示、不压暗，所以换壁纸时整机质感会跟着变。

## 兼容性

- Android 11（API 30）及以上
- 已在 OPPO A3x（Android 15 / ColorOS 15，720×1604，360dpi）实机跑过
- 默认桌面、默认电话应用、设备所有者、通知使用权这些能力各家 ROM 行为不同，非 ColorOS 请自行验证

## 安装

### 方式一：直接装 APK（推荐给家人用）

从 [Releases](../../releases) 下载 `EldenDesktop.apk`，传到手机安装。首次打开后按提示授权。

### 方式二：用脚本装（推荐给会一点电脑的人）

```bash
adb devices                     # 确认手机已连接
./install.sh                    # 安装 + 授权 + 设为默认桌面 + 设为默认电话应用
./install.sh --kiosk            # 可选：额外设为 Device Owner（锁定更彻底，谨慎）
```

### 手机端还需要手动开两个权限

- **通知使用权**：设置 → 通知与状态栏 → 设备与应用通知 → Elden Desktop → 允许（用于清掉 10086 的回执通知）
- **允许受限设置**：设置 → 应用管理 → Elden Desktop → 右上角「⋮」→ 允许受限设置（ColorOS 13+ 对侧载应用的限制）

ColorOS 用户额外注意：开发者选项里的**「权限监控」要关掉**，否则 adb 安装和授权会被拦。

## 构建

不需要 Gradle，直接用 SDK 里的 `aapt2 / javac / d8 / apksigner`：

```bash
export ANDROID_HOME=$HOME/Library/Android/sdk   # 或你的 SDK 路径
./build.sh                                      # 输出 EldenDesktop.apk
```

首次构建会自动生成 `debug.keystore`（别名 `elden`，密码 `elden123`）。要发正式版请换成自己的签名。

需要：JDK 17、Android SDK Build-Tools 36、Platform 36。

### 用 Android Studio 看代码

本项目不带 Gradle，Android Studio 只用来**看/改 Java 源码**（不点 Gradle Sync，也不用它的 Build）：

1. `File → Open`，选 `EldenDesktop` 文件夹（不要用 `New Project`）。
2. `Project Structure → Project → SDK` 选 JDK 17；`Modules → Dependencies` 加一个 `JARs or directories`：`$ANDROID_HOME/platforms/android-36/android.jar`。
3. 右键 `src` 和 `ide-gen` → `Mark Directory as → Sources Root`。`build.sh` 每次构建会把生成的 `R.java` 复制进 `ide-gen/`，这样编辑器里 `R.string.*` 之类也能解析。
4. 右上角运行配置里有 `Build APK`（等于 `./build.sh`）和 `Install to phone`（等于 `./install.sh`）。

`ide-gen/`、`build/`、`screenshots/` 可以在 `Project` 面板里 `Exclude` 掉减少干扰。

## 目录结构

```
EldenDesktop/
├── AndroidManifest.xml
├── build.sh                  构建脚本（纯 aapt2/javac/d8/apksigner）
├── install.sh                真机安装与授权
├── res/                      资源（壁纸、图标、颜色、主题）
├── screenshots/              截图（8 张）
└── src/com/elden/desktop/
    ├── HomeActivity          首页 + 联系人页 + 拨号盘
    ├── ContactDetailActivity 联系人详情
    ├── ContactPickerActivity 选择显示的联系人
    ├── AppListActivity       应用列表
    ├── CallActivity          来电 / 通话界面
    ├── EldenInCallService    InCallService（接听、挂断、免提、电源键挂断）
    ├── GuardService          前台守护 + 顶部「返回页面」胶囊
    ├── HiddenSettingsActivity 家属设置
    ├── Kiosk                 Device Owner / 锁任务
    ├── Theme / Glass / Walls / Anim  主题、半透明面板、壁纸、动画
    ├── Say                   TTS 播报（引擎自动回退 + 夜间静音）
    ├── Bill / BalanceQuery / SmsReceiver / BillNotifService  话费查询与通知清理
    ├── CallWatch             通话静音检测（不录音）
    ├── Contacts / Contact / Weather / Prefs / Ui / App
    └── AdminReceiver / BootReceiver
```

## 隐私

这个应用**没有服务器、没有统计、没有广告**，所有数据都存在本机 `SharedPreferences` 里。

用到的权限和用途：

| 权限 | 用途 |
| --- | --- |
| 读取联系人 | 只读，用来显示家属勾选的那几个人 |
| 发送短信 | 仅向 `10086` 发送 `ye` 查询余额 |
| 接收短信 | 仅解析 `10086` 的回执 |
| 通知使用权 | 仅清除 `10086` 的回执通知 |
| 网络 | 仅请求天气接口（`t.weather.itboy.net`，天气默认陕西汉中汉台） |
| 录音 | 通话中只做音量检测判断「这边有没有声音」，**不写任何录音文件** |
| 悬浮窗 | 显示顶部红色「返回页面」胶囊 |
| 设备所有者（可选） | 守住默认桌面、禁止卸载 |

## 已知限制

- **Device Owner 一旦设置，卸载前必须恢复出厂**（本包未加 `testOnly`）。不确定就别开
- 长按电源键关机、进 Recovery 恢复出厂，应用拦不住（Android 限制）
- 系统设置这类界面会主动隐藏第三方悬浮窗，所以那几屏看不到红色胶囊；按 Home 就回来了
- ColorOS 的「简易模式」会抢默认桌面，别开
- 普通应用**录不到对方的通话声音**（Android 10+ 限制），所以「静音自动挂断」只能靠麦克风判断这边有没有人说话；部分 ROM（如 ColorOS 15）通话中会把第三方录音静音，该功能可能失效
- 部分电话是从系统 `ACTION_CALL` 走的，拨出瞬间可能闪一下运营商拨号页再回到本应用的通话界面

## 更新日志

见 [CHANGELOG.md](CHANGELOG.md)。

## 许可

[MIT](LICENSE)
