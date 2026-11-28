<div align="center">

<img src="docs/icon.png" width="120" alt="Watch" />

# Watch · 洛水流汐

**A local system monitor for Android**

With Root or Shizuku access it reads the kernel and vendor `sysfs` / `debugfs` nodes in real time and shows
CPU, GPU, NPU, memory, storage, temperature and power data. Without any permission you can still browse the basics in Normal mode.

![Platform](https://img.shields.io/badge/Android-9%2B-3DDC84?style=flat-square&logo=android&logoColor=white)
![minSdk](https://img.shields.io/badge/minSdk-28-FF6F00?style=flat-square)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)
![License](https://img.shields.io/badge/License-Apache--2.0-blue?style=flat-square)

[**简体中文**](README.md) · English

[Features](#features) · [Screenshots](#screenshots) · [Quick start](#quick-start) · [Data sources](#data-sources) · [Build](#build) · [FAQ](#faq) · [Disclaimer](#disclaimer)

</div>

---

> [!IMPORTANT]
> The app prefers **Root**, then **Shizuku**, and falls back to **Normal mode** when neither is available (some data will be missing).
> On first launch you get a permission screen: grant root in your manager and tap “Retry”, or pick “Use Normal mode”.
> Use it on a spare device or a device without important data.

## Screenshots

<p align="center">
  <img src="docs/screenshot-v1.2.0.jpg" width="260" alt="Main screen (list mode)" />
  <img src="docs/screenshot-v1.2.0-tools.jpg" width="260" alt="Tools page with temperature chart" />
  <img src="docs/screenshot-v1.2.0-settings.jpg" width="260" alt="Settings" />
</p>
<p align="center">
  <img src="docs/screenshot-v1.2.0-dark.jpg" width="260" alt="Dark mode" />
</p>

## Features

### CPU

- Total load with a smooth trend line
- Per-core load and current / max frequency
- cpufreq policies, governors and frequency ranges
- Online cores, load average (1 / 5 / 15 min)
- Running / blocked threads
- SoC temperature (invalid sensors reporting 0 are skipped)

### GPU

- Load with trend, current / max / min clocks
- Governor (e.g. `msm-adreno-tz`), GPU temperature and model
- Multi-platform probing: Qualcomm kgsl → MediaTek `gpufreqv2` → Mali / Samsung / PowerVR

### NPU

- HMX (tensor core) utilization with trend
- HVX / Q6 / core clock / low-power count
- HMX power state, NPU temperature, expandable parameter help

### Memory

- Physical memory and swap bars
- ZRAM compression stats (algorithm / original / compressed / memory used / ratio)
- Swap I/O counters and hybrid-swap writeback
- Capacity, type (DDR5 etc.), die model and vendor from `/proc/devinfo/ddr`; shows “Model not exposed” when unavailable

### Storage

- Live read / write speed (MB/s) with a dual-color trend
- IOPS, I/O busy ratio, queue depth
- Capacity, usage and file system (f2fs / ext4)
- UFS life estimate and health (normal / warning / critical)
- Data written / read this boot, storage temperature
- Tap the card for details (model, vendor, health, session totals)

### Power

- Live power draw (**charging positive, discharging negative**)
- Charging / discharging / full detection
- Manual calibration: current unit (auto / µA / mA), direction inversion, 0.5x – 2.0x scale

### Permission modes

- **Root**: `su` is requested once and reused through a persistent shell; full `/proc`, `debugfs` and `sysfs` access
- **Shizuku**: samples as the shell user; most of `/proc`, `sysfs`, `dumpsys` and vendor nodes, no root needed
- **Normal**: no permission at all; only data visible to the app (CPU clocks, memory, thermal zones, ...)
- The current mode is always shown in the top bar; Settings lists what each mode actually reads (available / unavailable)
- Settings includes a “Self-test” that shows which commands work in the current mode

### Display and personalization

- Display mode: **List** (large cards) or **Tiles** (grid), one tap to switch
- Landscape and tablets switch to multi-column layouts automatically (2 columns in list mode, 3 in tile mode)
- Dark mode: follow system / light / dark
- Colors: Monet (Android 12+) or a custom seed color (presets plus hue / saturation sliders)
- Background image from the gallery with four blur levels and a dim slider; cards become translucent frosted glass
- Animated charts: the curve slides uniformly instead of jumping

### Overlay

- System-level floating window showing CPU / GPU / NPU usage, temperatures, memory, storage I/O, power and network
- Pick any items, adjust opacity
- Drag to move (position is remembered), tap to open the app, long-press to hide immediately

### Tools page

- **Temperature chart**: merges every plausible temperature (CPU / GPU / NPU / storage / battery / board) into one chart with per-series toggles
- **Thermal config**: read-only view of ThermalService status, HAL temperatures, kernel zones and trip points, cooling device states, frequency limits and vendor thermal nodes, grouped on a second-level page

### Settings page

- Sampling interval, display mode, dark mode, UI style (MIUIX / MD3), language (中文 / English),
  permissions and mode, custom `su`, overlay, personalization, power calibration, About and disclaimer — all on one page

### Misc

- Adjustable interval: `0.1s / 0.2s / 0.5s / 1.0s / 2.0s / 5.0s`
- Persistent root shell: `su` is requested once, later samples reuse the same shell to reduce process churn and heat
- Vendor name mapping (MICRON → Micron, SK HYNIX → SK Hynix, ...)
- MIUIX / HyperOS style UI with light and dark themes, plus a strict Material 3 style
- Sampling runs in a **foreground service**, so split screen, floating windows and backgrounding never stop it

## Quick start

### Requirements

| Item | Requirement |
|---|---|
| Android | 9 (API 28) or newer |
| Permission | Root (Magisk / KernelSU / SukiSU …) or Shizuku; Normal mode works without either |
| Overlay | “Display over other apps” permission |
| Platform | Mainly tuned for Qualcomm Snapdragon devices (NPU / GPU depend on Qualcomm nodes) |

### Install

1. Download the latest APK from [Releases](../../releases) (e.g. `statuswatch-v1.2.1.apk`);
2. Install and open it;
3. Grant root for “洛水流汐” in your root manager;
4. Go back to the app and tap “Retry”.

> [!NOTE]
> If the system installer refuses the file, use `adb install -r <downloaded apk>`.

### Build from source

```bash
git clone https://github.com/CatXiaoShi/statuswatch.git
cd statuswatch
./build.sh              # build release (R8, ~2 MB) and install
./build.sh --no-install # build only
./build.sh --debug      # build debug (faster, larger, includes Compose tooling)
```

Release output: `app/build/outputs/apk/release/app-release.apk`
Debug output: `app/build/outputs/apk/debug/app-debug.apk`

> The release APK is small because R8 code shrinking and resource shrinking are enabled; the debug build is not minified and includes `ui-tooling`.

## Data sources

Every value comes from public system nodes; reading them requires root (or shell via Shizuku).

| Metric | Node |
|---|---|
| CPU load | `/proc/stat` (aggregate `cpu` line and `cpu0..N`), delta between two samples |
| Per-core clocks | `/sys/devices/system/cpu/cpu*/cpufreq/{scaling_cur_freq,cpuinfo_max_freq}` |
| Policies / governors | `/sys/devices/system/cpu/cpufreq/policy*/{related_cpus,scaling_governor,scaling_min_freq,scaling_max_freq}` |
| Online cores | `/sys/devices/system/cpu/online` |
| Load / threads | `/proc/loadavg`, `procs_running` / `procs_blocked` in `/proc/stat` |
| GPU load | `/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage` (fallback: busy/total from `gpubusy`) |
| GPU clocks / temp | `/sys/class/kgsl/kgsl-3d0/{gpuclk,devfreq/max_freq,devfreq/min_freq,devfreq/governor,temp,gpu_model}` |
| Memory / swap | `/proc/meminfo` |
| ZRAM | `/sys/block/zram0/*`, fallback `hybridswap_meminfo` |
| Swap I/O | `pswpin` / `pswpout` in `/proc/vmstat` |
| NPU | debugfs `sysmon_subsystem_stats/master_cdsp_stats` |
| Temperatures | `/sys/class/thermal/thermal_zone*/{type,temp}` |
| Battery / power | `/sys/class/power_supply/battery/{voltage_now,current_now,status,power_now,temp,capacity}` |
| Disk I/O | `/proc/diskstats` (sectors / completions / io_ticks deltas) |
| Disk size / FS | `/proc/mounts`, `stat -f /data` |
| Disk model / vendor | `/sys/block/sd*/device/{model,vendor}`, fallback `/proc/devinfo/ufs`, `/proc/scsi/scsi` |
| UFS life / health | `/sys/devices/platform/soc/*/health_descriptor/{life_time_estimation_a,eol_info}` |
| Session writes | `/proc/oplus_storage/io_metrics/forever/ufs_total_write_size_mb` (some vendors) |
| RAM model / vendor | `/proc/devinfo/ddr` (type / vendor / die / size), fallback `/proc/hwinfo`, `dmesg`, `ro.boot.ddr_*` |
| Thermal service | `dumpsys thermalservice` (status, HAL temperatures, HAL cooling devices) |
| Trip points | `/sys/class/thermal/thermal_zone*/trip_point_*_temp` |
| Cooling devices | `/sys/class/thermal/cooling_device*/{type,cur_state,max_state}` |
| Frequency limits | `/sys/devices/system/cpu/cpufreq/policy*/{scaling_max_freq,cpuinfo_max_freq,scaling_governor}` |
| Vendor thermal | `/proc/oplus_thermal/*`, `/sys/class/thermal/thermal_message/*`, `/proc/driver/thermal/*`, `/sys/module/*thermal*/parameters/*` |
| Network rate | `/proc/net/dev` deltas |
| Uptime | `/proc/uptime` |

### Cross-vendor probing

Short-circuit probing order — vendor-specific node → standard interface → kernel log:

| Module | Order |
|---|---|
| CPU temperature | `thermal_zone` matching `cpu` / `cpuss` / `soc` / `tsens` / `tj`, skipping 0 and -273 |
| GPU | Qualcomm kgsl → MediaTek `/proc/gpufreqv2/gpufreq_status` → `/sys/kernel/gpu` → Samsung `gpusysfs` → Mali/Xclipse devfreq → PowerVR |
| NPU | Qualcomm debugfs `master_cdsp_stats` → `/sys/devices/virtual/npu/msm_npu/pwr`; MediaTek / Samsung have no common endpoint |
| RAM die | `/proc/devinfo/ddr` → `/proc/hwinfo` → `dmesg` → `ro.boot.ddr_*` |
| Storage die | `/sys/block/sd*/device/*` → `/proc/devinfo/ufs` → `/proc/scsi/scsi` → `/proc/hwinfo` → `dmesg` |
| Storage health | `ufshcd/*/health_descriptor/life_time_estimation_a` → `eol_info` / `pre_eol_info` |

Missing or unreadable nodes degrade silently: the UI shows “—” and sampling is never blocked.

## Project layout

```
statuswatch/
├── app/src/main/
│   ├── java/luolang/status/
│   │   ├── data/         models and settings storage
│   │   ├── monitor/      mode detection (Root / Shizuku / Normal), scripts, parser and sampling core
│   │   ├── service/      foreground sampling service and overlay
│   │   └── ui/           overview, tools, settings, thermal, gate screen, theme and cards
│   └── res/              icons and resources
├── docs/                 README assets and screenshots
├── sign/                 local signing files (not committed)
├── build.sh              one-shot build script
├── README.md             Chinese
└── README.en.md          English
```

> The repository does not contain the signing key. If `sign/LewoWoff.jks` is missing, the build falls back to the default Android debug signature, so a fresh clone builds and installs out of the box. Put your keystore in `sign/` and adjust `app/build.gradle.kts` if you need a stable signature.

## Build

| Tool | Version |
|---|---|
| JDK | 17 |
| Gradle | 8.13 |
| Android Gradle Plugin | 8.9.0 |
| Kotlin | 2.0.21 |
| Compose BOM | 2025.09.00 |
| compileSdk / targetSdk | 35 / 35 |
| minSdk | 28 |

Manual build:

```bash
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=$HOME/Android/Sdk
cd statuswatch
./gradle-8.13/bin/gradle assembleDebug --no-daemon
```

Install:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

> [!WARNING]
> This app was developed and built inside **Termux** (a Linux environment on Android). `build.sh` relies on that
> environment's paths and toolchain (JDK 17, Android SDK, `su` install, ...) and **may not work elsewhere**.
> On another machine, configure `JAVA_HOME` and `ANDROID_HOME` as shown above and call Gradle directly.

## FAQ

<details>
<summary><b>Stuck on “Permission required”?</b></summary>

The app never launches your root manager by itself. Grant root for “洛水流汐” manually in Magisk / KernelSU / SukiSU,
then tap “Retry” in the app. If Shizuku is available you can also tap “Shizuku permission”;
otherwise “Use Normal mode” works without any permission.
</details>

<details>
<summary><b>What can Normal and Shizuku modes read?</b></summary>

Normal mode (app permissions): CPU clocks, memory / swap / ZRAM, thermal zones and trip points.
GPU / NPU / storage model and UFS health / ThermalService data are usually unavailable.

Shizuku mode (shell identity): additionally `dumpsys`, GPU, storage model and UFS health, power and most vendor nodes.
Whether the Qualcomm NPU node `master_cdsp_stats` is readable depends on debugfs being mounted and readable by shell
(readable on the test device, not on every model).

The “Data available per mode” table and the “Self-test” in Settings always reflect your own device.
</details>

<details>
<summary><b>The overlay does not show up?</b></summary>

Grant “Display over other apps” to the app (Settings has a shortcut), then enable “Floating window” in the app's
Settings. Long-pressing the overlay hides it immediately; turn it back on in Settings.
</details>

<details>
<summary><b>Sampling stops in a floating window / split screen?</b></summary>

Since v1.2.0 sampling lives in a foreground service and is decoupled from the UI lifecycle: as long as the notification
is alive, backgrounding or floating windows keep sampling. If the system freezes the app entirely (aggressive battery
saving), allow it to run in the background in system settings.
</details>

<details>
<summary><b>NPU shows “unavailable”?</b></summary>

NPU data depends on the Qualcomm debugfs node `sysmon_subsystem_stats/master_cdsp_stats`. Non-Qualcomm devices or
kernels that do not export it cannot be read.
</details>

<details>
<summary><b>GPU shows “unavailable”?</b></summary>

GPU data comes from the kgsl nodes (`/sys/class/kgsl/kgsl-3d0`); only Qualcomm Adreno devices provide them.
</details>

<details>
<summary><b>ZRAM values are all zero?</b></summary>

Some vendors implement “memory extension” with hybridswap, so the standard zram nodes do not exist.
The app automatically falls back to `hybridswap_meminfo`.
</details>

<details>
<summary><b>The power sign looks wrong?</b></summary>

`current_now` units differ between vendors (µA / mA); the app validates the range and derives the sign from the
battery `status`. You can invert the direction and scale the value manually in Settings → Power calibration.
</details>

<details>
<summary><b>The interval is not exact?</b></summary>

One sample takes roughly 0.2 s in Root mode, so the 0.1 s option is limited by sampling cost; other intervals are
aligned to the configured value. Settings and Tools show the last sample cost.
</details>

## Changelog

### v1.2.3

- NPU usage is now a selectable composite metric: Auto (max of HMX / HVX / Q6), HMX, HVX or Q6
- Fixed HMX staying at 0 while Q6 was saturated (e.g. while running LLMs); the card labels the dominant metric
- Charts, tiles and the overlay all use the same metric
- New “NPU usage metric” option in Settings

### v1.2.2

- Fixed bogus NPU temperatures (e.g. 102°C): only plausible zones, CPU/SoC zones excluded, median of the group
- Fixed Q6 scalar showing millions of KCPS: KCPS is converted to a percentage using the current clock, otherwise “—”
- NPU stats parsing now accepts both `=` and `:` separators and values with units
- Version bumped to 1.2.2

### v1.2.1

- Fixed the loading spinner overflowing the thermal config card
- Storage details and About are now opaque; other pages keep the frosted-glass look
- Charts slide at a constant speed instead of jittering
- New UI style switch: MIUIX / MD3 (strict Material 3 radii, card tones and top app bar spec)
- New custom `su` command (supports `/system/xbin/su`, `ksu`, ... with a one-tap test)
- New global Shizuku switch: when off the app never requests permission and never appears in Shizuku's list
- Second-level pages now show their parent (e.g. “Tools › Thermal”)
- Chinese / English in-app language switch; version number unified in `build.gradle`
- Fixed stale device info after switching modes and an occasional crash in the screenshot helper

### v1.2.0

- New desktop overlay: pick CPU / GPU / NPU / temperatures / memory / storage / power / network, drag and long-press to hide
- New Normal and Shizuku modes; available data is detected per mode
- New Tools page: merged temperature chart and read-only thermal config (second-level page)
- New Settings page: interval, display mode, dark mode, permissions, overlay, personalization, power calibration
- New personalization: custom background with four blur levels and dim, Monet or custom seed colors
- New list / tile display modes with automatic multi-column layouts in landscape and on tablets
- Cards with second-level content now show an expand hint
- Smoother chart animation with interpolated multi-series transitions
- Fixed sampling pausing in floating windows / split screen (sampling moved to a foreground service)
- Fixed `mount` / `dmesg` triggering seccomp in Normal mode and killing the whole sample

### v1.1.0

- New storage module: read / write speed, IOPS, busy ratio, queue depth, capacity, file system, UFS health, session I/O
- New memory die info: type, vendor, model
- New manual power calibration (unit / direction / scale)
- New cross-vendor probing for GPU, NPU, RAM, storage and temperature
- `su` is requested once and reused through a persistent root shell
- Storage card typography reworked so large rates do not wrap

### v1.0.1

- Fixed NPU showing “unavailable” after reboot because debugfs was not mounted
- Rebuilt the v1.0.0 release package

### v1.0.0

- First public release: CPU / GPU / NPU / memory / power monitoring

## Disclaimer

1. This app involves root access and low-level system operations. Any device damage (bricking, crashes, hardware damage) or data loss caused by using this app is the user's own responsibility.
2. The author is not liable for any direct or indirect loss caused by using this app.
3. Use it only when you fully understand the risks; testing on a spare device is recommended.

## License

Released under the [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0).

## Author

- **洛狼LewoWoff**
- QQ: 1504273583
- E-Mail: lewowoff@foxmail.com
- GitHub: [@CatXiaoShi](https://github.com/CatXiaoShi)

---

<div align="center">

If this project helps you, a star is appreciated.

</div>
