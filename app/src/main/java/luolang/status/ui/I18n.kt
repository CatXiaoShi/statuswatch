package luolang.status.ui

import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import luolang.status.data.AppLanguage
import luolang.status.data.SettingsStore

/**
 * 极简双语支持：以中文原文为键，运行时查表翻译。
 *
 * 这样界面代码里仍然写中文原文，不需要到处包函数；新增文案时补一条词条即可。
 */
object I18n {

    /** 当前是否英文。 */
    fun isEnglish(): Boolean = SettingsStore.state.language == AppLanguage.EN

    fun tr(zh: String): String {
        if (!isEnglish() || zh.isEmpty()) return zh
        EN[zh]?.let { return it }
        // 动态拼接的文案：按片段替换，尽量让句子读起来通顺
        var out = zh
        for (i in RULES.indices step 2) {
            out = out.replace(RULES[i], RULES[i + 1])
        }
        return out
    }

    private val EN: Map<String, String> = mapOf(
        // 应用与通用
        "洛水流汐" to "Watch",
        "实时性能与温控监控" to "Real-time performance monitor",
        "关于" to "About",
        "设置" to "Settings",
        "关闭" to "Close",
        "取消" to "Cancel",
        "保存" to "Save",
        "返回" to "Back",
        "退出" to "Exit",
        "退出应用" to "Quit",
        "概览" to "Overview",
        "工具" to "Tools",
        "其他" to "Other",
        "个性化" to "Personalization",
        "测试" to "Test",
        "可用" to "Available",
        "不可用" to "Unavailable",
        "未知" to "Unknown",
        "无" to "Off",
        "轻" to "Light",
        "中" to "Medium",
        "强" to "Strong",
        "是" to "Yes",
        "否" to "No",
        "自动" to "Auto",
        "只读" to "Read-only",
        "保存" to "Save",
        "收起" to "Collapse",
        "展开/收起" to "Expand / collapse",
        "设备未暴露" to "Not exposed",
        "未提供" to "Not provided",
        "型号未暴露" to "Model not exposed",
        "无输出" to "No output",
        "执行失败（无输出）" to "Failed (no output)",
        "正在读取…" to "Reading…",
        "检测中…" to "Detecting…",
        "自检中…" to "Testing…",

        // 顶栏 / 层级
        "首页 › 设置 · 采样、显示、个性化与权限" to "Home › Settings · sampling, display, personalization, permissions",
        "工具 › 温控参数 · 只读读取系统温控配置" to "Tools › Thermal · read-only system thermal config",
        "采样、显示、个性化与权限" to "Sampling, display, personalization, permissions",
        "只读读取系统温控配置" to "Read-only system thermal configuration",

        // 拦截页
        "还没有采集权限" to "Permission required",
        "洛水流汐需要 Root 或 Shizuku 才能读取完整的性能与温度数据。\n没有授权也可以先用普通模式体验。"
            to "Watch needs Root or Shizuku to read full performance and temperature data.\nYou can still try Normal mode without authorization.",
        "检测结果" to "Detection result",
        "普通模式" to "Normal mode",
        "普通" to "Normal",
        "Root 模式" to "Root mode",
        "Shizuku 模式" to "Shizuku mode",
        "无需授权，仅部分数据" to "No permission needed, limited data",
        "已授权" to "Granted",
        "已安装，未授权" to "Installed, not granted",
        "未安装" to "Not installed",
        "重试授权" to "Retry",
        "使用普通模式" to "Use Normal mode",
        "正在检测权限…" to "Checking permissions…",
        "Shizuku 授权" to "Shizuku permission",

        // 免责声明
        "免责声明" to "Disclaimer",
        "《免责声明》" to "Disclaimer",
        "1. 本软件涉及 Root 权限和底层系统级操作。使用本软件造成的任何设备损坏（如变砖、死机、硬件烧毁）、数据丢失，均由使用者自行承担。"
            to "1. This app involves root access and low-level system operations. Any device damage (bricking, crashes, hardware damage) or data loss caused by using this app is the user's own responsibility.",
        "2. 作者不对任何因使用本软件引起的直接或间接损失负责。"
            to "2. The author is not liable for any direct or indirect loss caused by using this app.",
        "3. 请务必在充分了解风险的情况下使用，建议在备用机上进行测试。"
            to "3. Use it only when you fully understand the risks; testing on a spare device is recommended.",

        // 卡片标题
        "CPU 负载" to "CPU load",
        "GPU 负载" to "GPU load",
        "内存占用" to "Memory",
        "内存" to "Memory",
        "存储 I/O" to "Storage I/O",
        "存储" to "Storage",
        "NPU利用率" to "NPU usage",
        "NPU 利用率" to "NPU usage",
        "功耗" to "Power",
        "温度曲线" to "Temperature chart",
        "温控参数" to "Thermal config",
        "采样状态" to "Sampling status",
        "系统温控配置" to "System thermal configuration",
        "电池" to "Battery",
        "主板" to "Board",

        // CPU 卡
        "运行 0 · 阻塞 0" to "",
        "运行" to "Run",
        "阻塞" to "Blocked",
        "当前频率" to "Current clock",
        "最高" to "Max",
        "最低" to "Min",
        "调速器" to "Governor",
        "型号" to "Model",
        "在线核心 · 0-7" to "",
        "在线核心" to "Online CPUs",
        "当前模式读不到 /proc/stat" to "/proc/stat is blocked in this mode",
        "当前模式读不到 /proc/stat，CPU 占用与负载无法显示；频率与温度仍可读取。"
            to "/proc/stat is blocked in this mode, so CPU load is unavailable; clocks and temperature still work.",
        "当前模式不可用" to "Not available in this mode",

        // GPU / NPU
        "GPU 不可用（未找到 kgsl 节点或设备不支持）" to "GPU unavailable (no kgsl node or unsupported)",
        "NPU 不可用（未挂载 debugfs 或设备不支持 CDSP 监控）" to "NPU unavailable (debugfs not mounted or CDSP monitor unsupported)",
        "HVX 向量" to "HVX vector",
        "Q6 标量" to "Q6 scalar",
        "时钟" to "Clock",
        "休眠计数" to "Low-power count",
        "参数说明" to "Parameter help",
        "HMX" to "HMX",
        "张量核心利用率（NPU 主算力，Hexagon Matrix eXtension，本卡片显示的利用率为该值）"
            to "Tensor core utilization (main NPU engine, Hexagon Matrix eXtension; this card reports this value)",
        "向量扩展核心利用率" to "Vector extension utilization",
        "标量核心负载（KCPS）" to "Scalar core load (KCPS)",
        "CDSP 当前核心频率" to "Current CDSP clock",
        "NPU 张量核电源状态（ON/OFF）" to "NPU tensor core power state (ON/OFF)",
        "子系统低功耗模式累计进入次数" to "Total entries into subsystem low-power mode",
        "HMX电源" to "HMX power",

        // 内存
        "物理" to "Physical",
        "内存 · " to "RAM · ",
        "压缩率 " to "Ratio ",
        "该设备未开放 ZRAM 压缩统计节点" to "This device does not expose ZRAM compression stats",
        "SWAP IO" to "SWAP IO",

        // 存储
        "存储详情" to "Storage details",
        "设备型号" to "Device model",
        "制造商" to "Vendor",
        "文件系统" to "File system",
        "容量" to "Capacity",
        "UFS 寿命估计" to "UFS life estimate",
        "UFS 健康状态" to "UFS health",
        "本次开机写入" to "Written this boot",
        "本次开机读取" to "Read this boot",
        "温度" to "Temperature",
        "点击查看存储详情" to "Tap for storage details",
        "数据来自 /proc/diskstats、UFS health_descriptor、F2FS/EXT4 lifetime_write_kbytes，部分设备可能不提供寿命与温度信息。"
            to "Data from /proc/diskstats, UFS health_descriptor and F2FS/EXT4 lifetime_write_kbytes; some devices do not expose life and temperature.",
        "0x01 · 正常" to "0x01 · Normal",
        "0x02 · 警告" to "0x02 · Warning",
        "0x03 · 紧急" to "0x03 · Critical",
        "0x0B · 损耗 > 100%" to "0x0B · Wear > 100%",
        "UFS 正常" to "UFS OK",
        "UFS 警告" to "UFS warning",
        "UFS 紧急" to "UFS critical",
        "IOPS 读" to "IOPS read",
        "IOPS 写" to "IOPS write",
        "繁忙" to "Busy",
        "队列" to "Queue",

        // 功耗
        "充电中" to "Charging",
        "放电中" to "Discharging",
        "已充满" to "Full",
        "充电为正 · 放电为负" to "Charge positive · discharge negative",
        "校准" to "Calibrate",
        "功耗校准" to "Power calibration",
        "电流单位" to "Current unit",
        "单位" to "Unit",
        "倍率" to "Scale",
        "校准系数" to "Calibration factor",
        "反转充放电方向" to "Invert charge direction",
        "显示与实际相反时打开" to "Enable if the sign is reversed",
        "默认充电为正、放电为负" to "Charging is positive, discharging is negative by default",
        "不同设备的电流单位与方向可能不同。数值异常时可在这里手动校正。"
            to "Current units and direction vary by device. Adjust here if values look wrong.",

        // Footer
        "开机时间" to "Uptime",
        "电网" to "",
        "电量" to "Battery",
        "电量 \$cap%" to "Battery \$cap%",
        "电量 \$cap% · \$bt°C" to "Battery \$cap% · \$bt°C",

        // 工具页
        "把各传感器里可能是真实温度的读数合并到一张图" to "All plausible sensor temperatures merged into one chart",
        "最近 \$maxCount 个采样点" to "Recent \$maxCount samples",
        "暂无温度数据，请确认当前模式下能读取 /sys/class/thermal"
            to "No temperature data; make sure /sys/class/thermal is readable in this mode",
        "只读读取系统的温控服务、热区阈值与降温设备" to "Read-only view of thermal service, trip points and cooling devices",
        "点击查看全部温控参数" to "Tap for all thermal parameters",
        "采集模式" to "Capture mode",
        "采样间隔" to "Interval",
        "本轮耗时" to "Sample cost",
        "后台运行" to "Background",
        "曲线点数" to "Chart points",
        "最近错误" to "Last error",
        "是（前台服务）" to "Yes (foreground service)",
        "否" to "No",

        // 温控页
        "全部为只读读取，不修改任何系统设置" to "Read-only; nothing is modified",
        "温控状态" to "Thermal status",
        "热区 / 降温设备" to "Zones / cooling devices",
        "读取时间" to "Read at",
        "重新读取" to "Refresh",
        "温控服务" to "Thermal service",
        "热区数量" to "Thermal zones",
        "降温设备" to "Cooling devices",
        "内核热区" to "Kernel thermal zones",
        "休眠 " to "LPM ",
        "内核降温设备" to "Kernel cooling devices",
        "限频状态" to "Frequency limits",
        "内核温控参数" to "Kernel thermal params",
        "厂商温控" to "Vendor thermal",
        "Thermal Status" to "Thermal Status",
        "状态覆盖" to "Status override",
        "温度条目" to "HAL temperatures",
        "HAL 温度" to "HAL temperatures",
        "HAL 温度条目" to "HAL temperature entries",
        "HAL 降温设备" to "HAL cooling devices",
        "正常（NONE）" to "Normal (NONE)",
        "轻度限制（LIGHT）" to "Light (LIGHT)",
        "中度限制（MODERATE）" to "Moderate (MODERATE)",
        "重度限制（SEVERE）" to "Severe (SEVERE)",
        "临界（CRITICAL）" to "Critical (CRITICAL)",
        "紧急（EMERGENCY）" to "Emergency (EMERGENCY)",
        "关机（SHUTDOWN）" to "Shutdown (SHUTDOWN)",
        "来自 /sys/class/thermal/thermal_zone*，含内核驱动上报的温度与触发阈值（最多列出 80 个）"
            to "From /sys/class/thermal/thermal_zone*, with reported temperature and trip points (max 80 shown)",
        "来自 /sys/class/thermal/cooling_device*，状态 / 档位上限（最多列出 30 个）"
            to "From /sys/class/thermal/cooling_device*, state / max level (max 30 shown)",
        "cpufreq policy 的当前上限与硬件上限，被温控压低时两者不等"
            to "Current vs hardware cpufreq limit; they differ when thermal throttling lowers it",
        "温控驱动模块参数（只读），不同内核命名差异较大"
            to "Thermal driver module parameters (read-only); naming varies by kernel",
        "厂商私有温控节点（OPPO / 小米 / MTK 等），通常只在自家机型存在"
            to "Vendor thermal nodes (OPPO / Xiaomi / MediaTek etc.), usually only on their own devices",
        "没有读到温控参数。普通模式下 /sys/class/thermal 通常仍可读，若这里为空说明内核没有导出热区。"
            to "No thermal parameters read. /sys/class/thermal is usually readable even in Normal mode; an empty result means the kernel exposes no zones.",
        "未读到温控参数" to "No thermal parameters",

        // 设置
        "采样与显示" to "Sampling & display",
        "本轮采集耗时" to "Sample cost",
        "间隔越短曲线越细腻，但耗电与 CPU 占用也会上升；0.1s 建议只在排查问题时使用。"
            to "Shorter intervals give smoother curves but cost more power and CPU; use 0.1s only for debugging.",
        "显示方式" to "Display mode",
        "列表" to "List",
        "磁贴" to "Tiles",
        "深色模式" to "Dark mode",
        "跟随系统" to "System",
        "浅色" to "Light",
        "深色" to "Dark",
        "界面风格" to "UI style",
        "MIUIX：大圆角 + 纯色卡片；MD3：标准圆角 + 色调卡片（跟随取色）。"
            to "MIUIX: large radius, solid cards. MD3: standard radius, tonal cards following the color scheme.",
        "权限与采集模式" to "Permissions & capture mode",
        "当前模式" to "Current mode",
        "Root：可读取全部 /proc、debugfs 与 sysfs 数据" to "Root: full access to /proc, debugfs and sysfs",
        "Shizuku：shell 身份，可读大部分 /proc 与 sysfs、dumpsys" to "Shizuku: shell identity; most /proc, sysfs and dumpsys",
        "普通：仅应用自身可见数据，无需任何授权" to "Normal: only data visible to the app; no permission",
        "以 root 身份采样，能力最完整" to "Sample as root; most complete",
        "以 shell 身份采样，需 Shizuku 授权" to "Sample as shell; requires Shizuku permission",
        "仅本应用可见的数据，无需授权" to "Only app-visible data; no permission needed",
        "启用 Shizuku 支持" to "Enable Shizuku support",
        "开启后才会向 Shizuku 请求授权；关闭时不会出现在 Shizuku 的授权列表里"
            to "Only when enabled will the app request Shizuku permission; when disabled it never appears in Shizuku's list",
        "Shizuku 授权" to "Shizuku permission",
        "重新检测" to "Re-check",
        "自定义 su 命令" to "Custom su command",
        "默认 su；可以填 /system/xbin/su、ksu 等路径（可带参数）。改完会自动重建常驻 shell。"
            to "Default is su; you can use /system/xbin/su, ksu, etc. (arguments allowed). The persistent shell is rebuilt automatically.",
        "当前 su: " to "Current su: ",
        "各模式能拿到的数据" to "Data available per mode",
        "CPU 占用 / 频率" to "CPU usage / clocks",
        "内存 / 交换 / ZRAM" to "Memory / swap / ZRAM",
        "温度热区" to "Thermal zones",
        "GPU 占用 / 频率" to "GPU usage / clocks",
        "NPU 利用率" to "NPU usage",
        "存储型号 / UFS 健康" to "Storage model / UFS health",
        "温控服务 (ThermalService)" to "ThermalService",
        "以上为实际读到的能力；换模式后需重新采样一次才会刷新。"
            to "Based on data actually read; refresh after switching modes.",
        "悬浮窗" to "Overlay",
        "桌面悬浮窗" to "Floating window",
        "在其他应用上层显示实时指标" to "Show live metrics above other apps",
        "悬浮窗权限" to "Overlay permission",
        "已授予" to "Granted",
        "未授予" to "Not granted",
        "去授予悬浮窗权限" to "Grant overlay permission",
        "显示内容" to "Items",
        "悬浮窗不透明度" to "Overlay opacity",
        "拖动可移动位置，点击回到应用，长按立即隐藏。" to "Drag to move, tap to open the app, long-press to hide.",
        "CPU 占用" to "CPU usage",
        "CPU 温度" to "CPU temp",
        "GPU 占用" to "GPU usage",
        "GPU 温度" to "GPU temp",
        "NPU 占用" to "NPU usage",
        "内存占用" to "Memory",
        "存储读写" to "Storage I/O",
        "电池温度" to "Battery temp",
        "整机功耗" to "Power",
        "网络速率" to "Network",
        "背景图片" to "Background image",
        "使用纯色背景" to "Solid color background",
        "已应用自定义底图" to "Custom background applied",
        "选择图片" to "Choose image",
        "更换图片" to "Change image",
        "移除" to "Remove",
        "背景模糊" to "Background blur",
        "背景暗化" to "Background dim",
        "取色方式" to "Color source",
        "莫奈取色" to "Monet",
        "自定义颜色" to "Custom color",
        "色相" to "Hue",
        "饱和度" to "Saturation",
        "当前系统版本低于 Android 12，莫奈取色不可用，将使用默认配色。"
            to "Android 12+ is required for Monet; the default palette will be used.",
        "小米蓝" to "Mi Blue",
        "青竹" to "Bamboo",
        "暖橙" to "Amber",
        "曜石紫" to "Obsidian",
        "樱粉" to "Sakura",
        "湖绿" to "Lagoon",
        "沙金" to "Sand gold",
        "石墨" to "Graphite",
        "通知权限" to "Notification permission",
        "后台采样需要一个低优先级常驻通知" to "Background sampling needs a low-priority notification",
        "采样自检" to "Self-test",
        "可在设置页点「采样自检」查看当前模式能执行哪些命令。"
            to "Run “Self-test” in Settings to see which commands work in this mode.",
        "采样异常：\$text" to "Sampling error: \$text",
        "截图已保存到相册" to "Screenshot saved to gallery",
        "截图失败：\$result" to "Screenshot failed: \$result",

        // 品牌
        "三星" to "Samsung",
        "美光" to "Micron",
        "美光 MICRON" to "Micron",
        "铠侠" to "Kioxia",
        "SK 海力士" to "SK Hynix",
        "长江存储" to "YMTC",
        "紫光" to "UNIC",
        "江波龙" to "Longsys",
        "群联" to "Phison",
        "慧荣" to "Silicon Motion",
        "闪迪" to "SanDisk",
        "金士顿" to "Kingston",
        "西部数据" to "Western Digital",
        "东芝" to "Toshiba",
        "英睿达" to "Crucial",
        "海盗船" to "Corsair",
        "威刚" to "ADATA",
        "华为" to "Huawei",
        "苹果" to "Apple",

        // 关于
        "作者" to "Author",
        "开源协议 · Apache License 2.0" to "License · Apache License 2.0",
        "版本" to "Version",
        "NPU 利用率指标" to "NPU usage metric",
        "自动" to "Auto",
        "HMX 张量" to "HMX tensor",
        "HVX 向量" to "HVX vector",
        "Q6 标量" to "Q6 scalar",
        "部分机型跑大模型时 HMX 不上报、负载集中在 Q6 / HVX；「自动」取三者最大值，并在卡片上标注主导指标。"
            to "On some devices HMX is not reported while running LLMs and the load shows on Q6 / HVX; Auto takes the maximum of the three and labels the dominant metric.",
        "项目地址" to "Project",
    )

    /**
     * 动态文案的片段替换表（成对存放：中文片段, 英文片段）。
     * 只覆盖拼接出来的句子，静态文案走 [EN] 精确匹配。
     */
    private val RULES: List<String> = listOf(
        "运行 ", "Run ", " · 阻塞 ", " · Blocked ",
        " 核", " cores", " 路", " series", " 项", " items", " 个", "",
        " 已用 / ", " used / ", "写入 ", "Written ", "读取 ", "Read ",
        "最近 ", "Recent ", " 个采样点", " samples", "°C 起", "°C",
        "天 ", "d ", "时 ", "h ", "分 ", "m ", "秒", "s",
        "已用", "used", "压成", "→", "或", "or",
        "当前 su: ", "Current su: ",
        "电量 ", "Battery ", "型号 ", "Model ", "内存 · ", "RAM · ",
        "在线核心 · ", "Online · ", "容量 ", "Capacity ", "温度 ", "Temp ",
        "已用 ", "Used ", "写 ", "Write ", "读 ", "Read ",
    )
}

/** 组合式取词：界面里用 ls("中文") 即可。 */
@Composable
@ReadOnlyComposable
fun ls(zh: String): String = I18n.tr(zh)

/**
 * 与 [Text] 等价、但会自动翻译的文本组件。
 */
@Composable
fun Txt(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: androidx.compose.ui.text.font.FontStyle? = null,
    fontWeight: androidx.compose.ui.text.font.FontWeight? = null,
    fontFamily: androidx.compose.ui.text.font.FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    style: TextStyle = androidx.compose.material3.LocalTextStyle.current,
) {
    Text(
        text = ls(text),
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontStyle = fontStyle,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        letterSpacing = letterSpacing,
        textDecoration = textDecoration,
        textAlign = textAlign,
        lineHeight = lineHeight,
        overflow = overflow,
        softWrap = softWrap,
        maxLines = maxLines,
        minLines = minLines,
        style = style,
    )
}
