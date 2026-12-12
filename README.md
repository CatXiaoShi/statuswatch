<div align="center">

<img src="docs/icon.png" width="120" alt="洛水流汐" />

# 洛水流汐 · Watch

**面向 Android 的本地系统监控工具**

在获得 Root / Shizuku 权限后，实时读取内核与厂商暴露的 `sysfs` / `debugfs` 节点，
展示 CPU、GPU、NPU、内存、存储、温度与功耗状态；没有授权时也可以用普通模式查看基础数据。

![Platform](https://img.shields.io/badge/Android-9%2B-3DDC84?style=flat-square&logo=android&logoColor=white)
![minSdk](https://img.shields.io/badge/minSdk-28-FF6F00?style=flat-square)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)
![License](https://img.shields.io/badge/License-Apache--2.0-blue?style=flat-square)

简体中文 · [**English**](README.en.md)

[功能特性](#功能特性) · [界面预览](#界面预览) · [快速开始](#快速开始) · [数据来源](#数据来源) · [构建](#构建) · [常见问题](#常见问题) · [免责声明](#免责声明)

</div>

---

> [!IMPORTANT]
> 本应用优先使用 **Root**，其次 **Shizuku**，两者都没有时可以进入 **普通模式**（部分数据不可用）。
> 首次启动会进入授权拦截页，请在 Root 管理器授权后点击「重试」，或选择「使用普通模式」。
> 建议在备用机或对数据无重要依赖的设备上使用。

## 界面预览

<p align="center">
  <img src="docs/screenshot-v1.2.0.jpg" width="260" alt="洛水流汐主界面（列表模式）" />
  <img src="docs/screenshot-v1.2.0-tools.jpg" width="260" alt="工具页与温度曲线" />
  <img src="docs/screenshot-v1.2.0-settings.jpg" width="260" alt="设置页" />
</p>
<p align="center">
  <img src="docs/screenshot-v1.2.0-dark.jpg" width="260" alt="深色模式" />
</p>

## 功能特性

### CPU

- 总体负载 + 平滑趋势曲线
- 逐核负载与当前 / 最高频率
- cpufreq 频率簇、调速器与频率区间
- 在线核心、Load Average（1 / 5 / 15 分钟）
- 运行中 / 阻塞线程数
- SoC 温度（自动跳过读数为 0 的无效传感器）

### GPU

- 负载与趋势、当前 / 最高 / 最低运行频率
- 调速器（如 `msm-adreno-tz`）、GPU 温度与型号
- 多平台探测：高通 kgsl → MTK `gpufreqv2` → Mali / 三星 / PowerVR

### NPU

- HMX（张量核心）利用率与趋势
- HVX / Q6 / 核心时钟 / 休眠计数
- HMX 电源状态、NPU 温度、参数说明（可展开）

### 内存

- 物理内存与 Swap 进度
- ZRAM 压缩统计（算法 / 原始 / 压缩后 / 物理占用 / 压缩率）
- SWAP IO 读写量、拓展内存回写块
- 内存容量、类型（DDR5 等）、颗粒型号与制造商，来源 `/proc/devinfo/ddr`；设备未提供时显示「型号未暴露」

### 存储

- 实时读写速度（MB/s）与双色趋势图
- IOPS、I/O 繁忙度、队列深度
- 容量与占用、文件系统类型（f2fs / ext4）
- UFS 寿命估计、健康状态（正常 / 警告 / 紧急）
- 本次开机写入 / 读取、存储温度
- 点击卡片查看详细页（型号、制造商、健康、读写总量）

### 功耗

- 实时功耗（**充电为正、放电为负**）
- 充电 / 放电 / 已充满状态识别
- 手动校准：电流单位（自动 / µA / mA）、反转方向、0.5x - 2.0x 校准系数

### 权限模式

- **Root 模式**：`su` 只提权一次，采样复用常驻 root shell，可读全部 `/proc`、`debugfs` 与 `sysfs`
- **Shizuku 模式**：以 shell 身份采样，可读大部分 `/proc`、`sysfs`、`dumpsys` 与厂商节点，无需 Root
- **普通模式**：不需要任何授权，只能读取应用可见的数据（CPU、内存、热区温度等）
- 界面顶部实时标注当前模式，设置页列出各模式实际读到的能力（可用 / 不可用）
- 设置页提供「采样自检」，一条命令看清当前模式能执行哪些操作

### 显示与个性化

- 显示方式：**列表**（大卡片）与**磁贴**（网格）一键切换
- 横屏 / 平板自动切换多列布局，列表模式双列、磁贴模式三列
- 深色模式：跟随系统 / 浅色 / 深色
- 取色：莫奈取色（Android 12+）或自定义种子色（预设色板 + 色相 / 饱和度滑条）
- 个性化底图：选择相册图片作为背景，支持四档模糊与暗化程度，卡片自动半透明
- 曲线动画：新采样点平滑滑入、多序列插值过渡，不再跳变

### 悬浮窗

- 系统级桌面悬浮窗，可显示 CPU / GPU / NPU 占用、各类温度、内存、存储读写、功耗、网速
- 显示项可自由勾选，不透明度可调
- 拖动移动位置并记住坐标；点击回到应用；长按立即隐藏

### 工具页

- **温度曲线**：把 CPU / GPU / NPU / 存储 / 电池 / 主板中「可能是真实温度」的读数合并到一张图，可逐条开关
- **温控参数**：只读读取系统的 ThermalService 状态、HAL 温度、内核热区与触发阈值、降温设备档位、限频策略、厂商温控节点，二级页面分组展示

### 设置页

- 采样间隔、显示方式、深色模式、界面风格（MIUIX / MD3）、语言（中文 / English）、
  权限与模式、自定义 su、悬浮窗、个性化、功耗校准、关于与免责声明集中在一页

### 其他

- 采样间隔可调：`0.1s / 0.2s / 0.5s / 1.0s / 2.0s / 5.0s`
- 常驻 Root Shell：`su` 只提权一次，后续采样复用同一 shell，减少进程创建与发热
- 顶栏「关于」查看版本信息与免责声明
- 厂商中英对照（如 MICRON → 美光、SK HYNIX → SK 海力士）
- MIUIX / HyperOS 风格界面，支持浅色与深色
- 采样在**前台服务**中运行，小窗、分屏、切后台都不会中断

## 快速开始

### 系统要求

| 项目 | 要求 |
|---|---|
| 系统版本 | Android 9（API 28）及以上 |
| 权限 | Root（Magisk / KernelSU / SukiSU 等）或 Shizuku；都没有时可用普通模式 |
| 悬浮窗 | 需要「显示在其他应用上层」权限 |
| 平台 | 主要面向高通骁龙设备（NPU / GPU 依赖高通节点） |

### 安装

1. 从 [Releases](../../releases) 下载最新的 APK（如 `statuswatch-v1.2.4.apk`）；
2. 安装并打开；
3. 在 Root 管理器中给「洛水流汐」授权；
4. 回到应用点击「重试」，即可进入主界面。

> [!WARNING]
> **1.2.4 起更换了签名证书**，无法覆盖安装到 1.2.3 及更早的版本上。升级时请先卸载旧版再安装，
> 卸载会清掉应用内的设置（采样间隔、主题、悬浮窗选项等）。装好后到 Shizuku 里重新允许「洛水流汐」即可。
> 从 1.2.4 往后版本签名固定，可以直接覆盖升级。

> [!NOTE]
> 若无法通过系统安装器安装，可使用 `adb install -r <下载的 APK>`。

### 从源码构建

```bash
git clone <your-repo-url>
cd watch
./build.sh              # 编译 release（R8 压缩，约 2 MB）并安装
./build.sh --no-install # 只编译
./build.sh --debug      # 编译 debug（速度快，体积大，含 Compose 工具）
```

release 产物：`app/build/outputs/apk/release/app-release.apk`
debug 产物：`app/build/outputs/apk/debug/app-debug.apk`

> release 包体积小是因为开启了 R8 代码压缩 + 资源裁剪；debug 包不做压缩，并且包含 `ui-tooling`，体积会大很多。

## 数据来源

所有数据均读取自系统公开节点，读取需要 Root。

| 指标 | 节点 |
|---|---|
| CPU 负载 | `/proc/stat`（总 cpu 行 + cpu0..N 行）两次采样差值 |
| 逐核频率 | `/sys/devices/system/cpu/cpu*/cpufreq/{scaling_cur_freq,cpuinfo_max_freq}` |
| 频率簇 / 调速器 | `/sys/devices/system/cpu/cpufreq/policy*/{related_cpus,scaling_governor,scaling_min_freq,scaling_max_freq}` |
| 在线核心 | `/sys/devices/system/cpu/online` |
| Load / 线程 | `/proc/loadavg`、`/proc/stat` 的 `procs_running` / `procs_blocked` |
| GPU 负载 | `/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage`（无则 `gpubusy` 的 busy/total） |
| GPU 频率 / 温度 | `/sys/class/kgsl/kgsl-3d0/{gpuclk,devfreq/max_freq,devfreq/min_freq,devfreq/governor,temp,gpu_model}` |
| 内存 / Swap | `/proc/meminfo` |
| ZRAM | `/sys/block/zram0/*`，缺失时回退 `hybridswap_meminfo` |
| SWAP IO | `/proc/vmstat` 的 `pswpin` / `pswpout` |
| NPU | debugfs `sysmon_subsystem_stats/master_cdsp_stats` |
| 温度 | `/sys/class/thermal/thermal_zone*/{type,temp}` |
| 电池 / 功耗 | `/sys/class/power_supply/battery/{voltage_now,current_now,status,power_now,temp,capacity}` |
| 磁盘 I/O | `/proc/diskstats`（扇区 / 完成次数 / io_ticks 差值） |
| 磁盘容量 / 文件系统 | `/proc/mounts`、`stat -f /data` |
| 磁盘型号 / 厂商 | `/sys/block/sd*/device/{model,vendor}`，回退 `/proc/devinfo/ufs`、`/proc/scsi/scsi` |
| UFS 寿命 / 健康 | `/sys/devices/platform/soc/*/health_descriptor/{life_time_estimation_a,eol_info}` |
| 累计写入（合计） | 汇总所有 `/sys/fs/{f2fs,ext4}/*/lifetime_write_kbytes`（排除 loop 设备） |
| 本次开机写入 | `/proc/oplus_storage/io_metrics/forever/ufs_total_write_size_mb`（部分厂商） |
| 内存型号 / 厂商 | `/proc/devinfo/ddr`（类型 / 厂商 / Die / 容量），回退 `/proc/hwinfo`、`dmesg`、`ro.boot.ddr_*` |
| 温控服务 | `dumpsys thermalservice`（Thermal Status、HAL 温度、HAL 降温设备） |
| 热区阈值 | `/sys/class/thermal/thermal_zone*/trip_point_*_temp` |
| 降温设备 | `/sys/class/thermal/cooling_device*/{type,cur_state,max_state}` |
| 限频状态 | `/sys/devices/system/cpu/cpufreq/policy*/{scaling_max_freq,cpuinfo_max_freq,scaling_governor}` |
| 厂商温控 | `/proc/oplus_thermal/*`、`/sys/class/thermal/thermal_message/*`、`/proc/driver/thermal/*`、`/sys/module/*thermal*/parameters/*` |
| 网速 | `/proc/net/dev` 差值 |
| 开机时间 | `/proc/uptime` |

### 跨品牌探测顺序

按「厂商专有节点 → 标准接口 → 内核日志」短路探测，命中即停：

| 模块 | 探测顺序 |
|---|---|
| CPU 温度 | `thermal_zone` 匹配 `cpu` / `cpuss` / `soc` / `tsens` / `tj`，跳过 0 与 -273 |
| GPU | 高通 kgsl → MTK `/proc/gpufreqv2/gpufreq_status` → `/sys/kernel/gpu` → 三星 `gpusysfs` → Mali/Xclipse devfreq → PowerVR |
| NPU | 高通 debugfs `master_cdsp_stats` → `/sys/devices/virtual/npu/msm_npu/pwr`；MTK / 三星无公开统一端点，显示不支持 |
| RAM 颗粒 | `/proc/devinfo/ddr` → `/proc/hwinfo` → `dmesg` → `ro.boot.ddr_*` |
| ROM 颗粒 | `/sys/block/sd*/device/*` → `/proc/devinfo/ufs` → `/proc/scsi/scsi` → `/proc/hwinfo` → `dmesg` |
| ROM 健康 | `ufshcd/*/health_descriptor/life_time_estimation_a`（通配）→ `eol_info` / `pre_eol_info` |

任何节点缺失或无权限时静默降级，界面显示「—」，不阻塞采样。

## 项目结构

```
watch/
├── app/src/main/
│   ├── java/luolang/status/
│   │   ├── data/         数据模型与设置存储
│   │   ├── monitor/      模式探测（Root / Shizuku / 普通）、采集脚本、解析与采样核心
│   │   ├── service/      前台采样服务与桌面悬浮窗
│   │   └── ui/           概览、工具、设置、温控参数、拦截页、主题与卡片
│   └── res/              图标与资源
├── docs/                 README 资源与截图
├── sign/                 本地签名文件（未入库）
├── build.sh              一键编译脚本
└── README.md
```

> 仓库不包含签名私钥。若本地不存在 `sign/LewoWoff.jks`，构建会自动回退到 Android 默认 debug 签名，clone 后可直接编译安装；需要固定签名时，自行把 keystore 放到 `sign/` 并同步修改 `app/build.gradle.kts`。

## 构建

| 工具 | 版本 |
|---|---|
| JDK | 17 |
| Gradle | 8.13 |
| Android Gradle Plugin | 8.9.0 |
| Kotlin | 2.0.21 |
| Compose BOM | 2025.09.00 |
| compileSdk / targetSdk | 35 / 35 |
| minSdk | 28 |

手动编译：

```bash
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=$HOME/Android/Sdk
cd watch
./gradle-8.13/bin/gradle assembleDebug --no-daemon
```

安装到设备：

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

> [!WARNING]
> 本软件在 **Termux**（Android 上的 Linux 环境）中开发和编译，`build.sh` 依赖该环境的路径与工具链（JDK 17、Android SDK、`su` 安装等），**可能不适用于其他设备或构建环境**。在其他环境构建时，请按上方「手动编译」配置好 `JAVA_HOME` 与 `ANDROID_HOME` 后直接调用 Gradle。

## 常见问题

<details>
<summary><b>打开后停在「还没有采集权限」？</b></summary>

本应用不会主动唤起 Root 管理器。请手动在 Magisk / KernelSU / SukiSU 中为「洛水流汐」授权，然后回到应用点击「重试授权」；
也可以装好 Shizuku 后在拦截页或设置页点击「Shizuku 授权」；两者都不想用时点「使用普通模式」。
</details>

<details>
<summary><b>普通模式和 Shizuku 模式能看什么？</b></summary>

普通模式（应用自身权限）：CPU 负载与频率、内存 / Swap / ZRAM、热区温度、热区阈值等；
GPU / NPU / 存储型号与 UFS 健康、ThermalService 数据通常读不到。

Shizuku 模式（shell 身份）：在上面基础上还能读 `dumpsys`、GPU / 存储型号与 UFS 健康、功耗与大部分厂商节点；
高通 NPU 的 `master_cdsp_stats` 能否读取，取决于系统是否已挂载 debugfs 且对 shell 可读
（本机实测可读，部分机型不可读）。

设置页的「各模式能拿到的数据」与「采样自检」会给出当前设备上的真实结果。
</details>

<details>
<summary><b>悬浮窗不显示？</b></summary>

需要在系统设置里给「洛水流汐」开启「显示在其他应用上层」权限（设置页可直接跳转），
并在设置页打开「桌面悬浮窗」开关。长按悬浮窗会立即隐藏，可在设置里重新打开。
</details>

<details>
<summary><b>小窗 / 分屏时数据不动了？</b></summary>

v1.2.0 起采样放在前台服务中，与界面生命周期解耦；只要通知还在，切后台或进小窗都会继续采样。
若系统把应用彻底冻结（如省电模式限制后台），需要在系统设置里允许后台运行。
</details>

<details>
<summary><b>NPU 显示「不可用」？</b></summary>

NPU 数据依赖高通平台的 debugfs 节点 `sysmon_subsystem_stats/master_cdsp_stats`。非高通设备或内核未导出该节点时无法读取。
</details>

<details>
<summary><b>GPU 显示「不可用」？</b></summary>

GPU 数据依赖 kgsl 节点（`/sys/class/kgsl/kgsl-3d0`），仅高通 Adreno 设备支持。
</details>

<details>
<summary><b>ZRAM 数据全是 0？</b></summary>

部分厂商使用 hybridswap 实现「内存拓展」，标准 zram 节点不存在。应用会自动回退读取 `hybridswap_meminfo`。
</details>

<details>
<summary><b>功耗数值方向不对？</b></summary>

不同厂商 `current_now` 单位不统一（µA / mA），应用会做合理性校验；方向以电池 `status` 为准。
</details>

<details>
<summary><b>采样间隔不准？</b></summary>

单次采集在 Root 模式约需 0.2s，因此 0.1s 档实际受采集耗时限制；其余档位会按设定值对齐。
设置页与工具页都会显示「本轮采集耗时」，可据此选择合适档位。
</details>

## 更新日志

### v1.2.4

- **更换签名证书**：以后版本固定用同一密钥；本次需先卸载旧版再安装（会清空应用内设置）
- 修复 Shizuku 授权后应用仍显示「未授权」：去掉 provider 上的 `API_V23` 限制，解决 shell 身份的 Shizuku 分支投递 binder 被系统拒绝的问题
- 授权判定改为「权限查询 + shell 能力探测」双保险，兼容不返回授权回调的第三方 Shizuku 分支
- 授权弹窗关闭后自动轮询结果，授权成功立即切换到 Shizuku 模式，无需手动重试
- 拦截页新增「Shizuku 授权」入口，并提示先在 Shizuku 里启动服务
- 回到前台时自动复查授权状态；Shizuku 服务断开时自动回退模式
- 设置页显示 Shizuku 服务版本与连接状态，便于排查
- 声明 `moe.shizuku.client.V3_SUPPORT`，兼容 Sui 等实现

### v1.2.3

- NPU 利用率改为可选的复合指标：自动（HMX / HVX / Q6 取最大）、HMX、HVX、Q6
- 修复部分机型跑大模型时 HMX 恒为 0、Q6 已满却显示 0% 的问题；卡片会标注当前主导指标
- 曲线、磁贴、悬浮窗统一使用同一指标
- 设置页新增「NPU 利用率指标」

### v1.2.2

- 修复 NPU 温度拿到假值（如 102°C）：只认可信热区、排除 CPU/SoC 热区、同组取中位数
- 修复 Q6 标量显示成百万级 KCPS：内核给 KCPS 时按当前时钟折算成百分比，无法折算显示「—」
- 兼容 `=` / `:` 两种分隔符与带单位的 NPU 统计字段
- 版本号改为 1.2.2

### v1.2.1

- 修复温控参数页加载圈撑破卡片
- 存储详情 / 关于改为不透明，其余页面保留毛玻璃效果
- 曲线改为按采样间隔匀速左移，修复抽动
- 新增界面风格切换：MIUIX / MD3（严格按 Material 3 的圆角、卡片色调与顶栏规格）
- 新增自定义 su 命令（支持 /system/xbin/su、ksu 等路径，可测试）
- 新增 Shizuku 支持总开关：关闭后不再请求授权，也不会出现在 Shizuku 的授权列表
- 二级页面补上层级提示（如「工具 › 温控参数」）

### v1.2.0

- 新增桌面悬浮窗：可勾选 CPU / GPU / NPU / 温度 / 内存 / 存储 / 功耗 / 网速，支持拖动与长按隐藏
- 新增普通模式与 Shizuku 模式，自动判断各模式实际能拿到的数据
- 新增工具页：温度合并曲线、温控参数（只读，二级页面）
- 新增设置页：采样间隔、显示方式、深色模式、权限、悬浮窗、个性化、功耗校准集中管理
- 新增个性化：自定义背景图 + 四档模糊 + 暗化、莫奈取色 / 自定义种子色
- 新增列表 / 磁贴两种显示方式，横屏与平板自动多列
- 新增卡片展开提示，明确哪些卡片有二级内容
- 优化曲线动画：数据变化平滑插值，多序列同时过渡
- 修复小窗 / 分屏时采样暂停：采样移入前台服务
- 修复普通模式下 `mount` / `dmesg` 触发 seccomp 导致整段采集失败

### v1.1.0

- 新增存储模块：读写速度 / IOPS / 繁忙度 / 队列 / 容量 / 文件系统 / UFS 健康 / 本次开机读写
- 新增内存颗粒信息：类型、制造商、型号
- 新增功耗手动校准（单位 / 方向 / 系数）
- 新增全品牌探测：GPU、NPU、RAM、ROM、温度
- 优化：`su` 只提权一次，采样复用常驻 root shell
- 优化：磁盘读写字号与排版，大速率不再换行

### v1.0.1

- 修复设备重启后 debugfs 未挂载导致 NPU 显示「不可用」
- 重建 v1.0.0 发布包

### v1.0.0

- 首个公开版本：CPU / GPU / NPU / 内存 / 功耗监控

## 免责声明

1. 本软件涉及 Root 权限和底层系统级操作。使用本软件造成的任何设备损坏（如变砖、死机、硬件烧毁）、数据丢失，均由使用者自行承担。
2. 作者不对任何因使用本软件引起的直接或间接损失负责。
3. 请务必在充分了解风险的情况下使用，建议在备用机上进行测试。

## 开源协议

本项目基于 [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0) 开源。

## 作者

- **洛狼LewoWoff**
- QQ：1504273583
- E-Mail：lewowoff@foxmail.com
- GitHub：[@CatXiaoShi](https://github.com/CatXiaoShi)

---

<div align="center">

如果这个项目对你有帮助，欢迎点个 Star。

</div>
