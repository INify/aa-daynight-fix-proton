# AA Day/Night Fix

An LSPosed / Vector (Xposed) module that fixes Android Auto's **inverted day/night mode** on the Proton e.MAS 5 head unit.

> This project, including this README, was written with an AI (Claude), based on my own logs and in-car testing.

[中文说明在下方](#中文说明)

## The problem

On a Proton e.MAS 5 Premium with Android Auto, the map is **dark during the day and light at night**.

With the phone's *Day/night mode for maps* set to *Automatic*, Android Auto follows the night signal sent by the car. On this head unit that signal comes from the head unit's own display theme, and it is inverted:

| Head unit theme | Signal sent to Android Auto |
|---|---|
| Day | night = **true** |
| Night | night = **false** |

Headlight switches have no effect on it. The head unit also identifies itself to Android Auto as **"Proton X50 2025"** (head unit model X50, software `SWE22HR0807H0AEJ.00785`), not as an e.MAS 5.

## What the module does

Android Auto receives the car's day/night value as a sensor event of type 9 (1 = night, 0 = day). Before Android Auto reads that event, the module swaps 0 and 1. Nothing else is changed: speed, gear, GPS and other sensor data are untouched. The car connection's encryption is not touched either; the value is changed inside the Android Auto app after it has been received.

If the expected class or method is not found (for example after an Android Auto update), the module logs `not hooking` and changes nothing.

## Tested on

| | |
|---|---|
| Car | Proton e.MAS 5 Premium (head unit SW `SWE22HR0807H0AEJ.00785`) |
| Android Auto | 18.1.664444-release |
| Framework | Vector v2.2 (Zygisk, KernelSU) — legacy Xposed API |
| Phone | Android 17 (Xiaomi) |

**It is tied to this Android Auto version.** Android Auto's internal names are obfuscated and can change in any update. Other Proton models with the same head unit software may have the same bug, but that hasn't been tested.

## Install

Requires a rooted phone with LSPosed or Vector.

1. Download the APK from [Releases](../../releases).
2. Install it **without incremental install**, otherwise Vector can't find the APK:
   ```bash
   adb install --no-incremental aa-daynight-fix.apk
   ```
3. In LSPosed/Vector, enable **AA Day/Night Fix**. Its scope should be **Android Auto** (`com.google.android.projection.gearhead`).
4. Force-stop Android Auto and reconnect to the car.
5. Leave the head unit theme on **Auto**.

Check it's working:
```bash
adb logcat -s AADayNightFix
# hooked jau.b in com.google.android.projection.gearhead:car
# car night=true -> inverted to night=false
```

**Turn it off** once Proton fixes the head unit, otherwise the theme will be inverted again.

### No root?

In the Android Auto settings on your phone, set **Day/night mode for maps** to **Day**. The map stays light and ignores the car.

## Build

Needs JDK 17+ and the Android SDK (`build-tools;36.0.0`, `platforms;android-35`). No Gradle.

```bash
SDK=/path/to/android-sdk ./build.sh
```

`stubs/` contains minimal compile-only stand-ins for the Xposed API. They are not packaged; the framework provides the real classes at runtime. `build.sh` creates a local signing key in `keystore/` on first build (not committed).

## Updating for a new Android Auto version

Find the class that handles the car's night sensor. It is the one that logs `isNightModeEnabled DAY_NIGHT_MODE_VAL_CAR` and has a method taking `com.google.android.gms.car.CarSensorEvent`. Update `LISTENER_CLASS`, `LISTENER_METHOD`, `FIELD_TYPE` and `FIELD_BYTES` in [`Hook.java`](src/com/local/aadaynight/Hook.java).

## Disclaimer

Not affiliated with Proton, ACO Tech or Google. Use at your own risk. Don't set up or debug this while driving.

## License

[MIT](LICENSE)

---

## 中文说明

这是一个 LSPosed / Vector（Xposed）模块，用来修复 Proton e.MAS 5 车机上 Android Auto **日夜模式颠倒**的问题。

> 本项目（包括本说明）由 AI（Claude）协助编写，内容依据我自己的日志和实车测试。

### 问题

Proton e.MAS 5 Premium 用 Android Auto 时，**白天地图是黑的，晚上是亮的**。

手机上的 *Day/night mode for maps* 设为"自动"时，Android Auto 跟随车机发来的夜间信号。这台车机的信号来自车机自己的显示主题，而且是反的：车机主题设为**白天**时发"夜间"，设为**夜间**时发"白天"。大灯开关对它没有影响。车机还把自己报成 **"Proton X50 2025"**（车机型号 X50，软件版本 `SWE22HR0807H0AEJ.00785`），而不是 e.MAS 5。

### 模块做了什么

Android Auto 收到的车机日夜值是类型 9 的传感器事件（1 = 夜间，0 = 白天）。模块在 Android Auto 读取之前把 0 和 1 对调，其他数据都不改，也不碰车机连接的加密。如果找不到预期的类或方法（比如 Android Auto 更新后），模块只记日志 `not hooking`，不做任何改动。

### 已测试环境

Proton e.MAS 5 Premium（车机软件 `SWE22HR0807H0AEJ.00785`）、Android Auto 18.1.664444、Vector v2.2、Android 17。**只适用于这个 Android Auto 版本**，更新后可能失效。

### 安装

需要已 root 并装有 LSPosed 或 Vector 的手机。

1. 从 [Releases](../../releases) 下载 APK。
2. 用 `adb install --no-incremental aa-daynight-fix.apk` 安装（**不能用增量安装**，否则 Vector 找不到 APK）。
3. 在 LSPosed/Vector 里启用 **AA Day/Night Fix**，作用域选 **Android Auto**。
4. 强制停止 Android Auto，重新连车。
5. 车机主题放在"**自动**"。

Proton 修好车机后，**记得关掉模块**，否则又会反过来。

**没有 root？** 在手机的 Android Auto 设置里把 **Day/night mode for maps** 设为 **Day（白天）**，地图会一直保持亮色。

### 免责声明

与 Proton、ACO Tech、Google 无关。使用风险自负。请勿在驾驶时设置或调试。
