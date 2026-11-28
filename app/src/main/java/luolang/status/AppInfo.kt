package luolang.status

/**
 * 全局版本与项目信息：版本号唯一来源是 build.gradle.kts 的 versionName，
 * 通过 BuildConfig.VERSION_NAME 注入，这里只做引用，不再硬编码。
 */
object AppInfo {
    const val VERSION = BuildConfig.VERSION_NAME
    const val REPO_URL = "https://github.com/CatXiaoShi/statuswatch"
    const val RELEASES_URL = "https://github.com/CatXiaoShi/statuswatch/releases"
    const val LICENSE_URL = "https://www.apache.org/licenses/LICENSE-2.0"
    const val AUTHOR = "洛狼LewoWoff"
    const val QQ = "1504273583"
    const val EMAIL = "lewowoff@foxmail.com"
    const val GITHUB = "https://github.com/CatXiaoShi"
}
