package com.hippo.ehviewer.updater

import com.ehviewer.core.files.write
import com.hippo.ehviewer.BuildConfig
import com.hippo.ehviewer.EhApplication.Companion.ktorClient
import com.hippo.ehviewer.EhApplication.Companion.noRedirectKtorClient
import com.hippo.ehviewer.Settings
import com.hippo.ehviewer.client.executeAndParseAs
import com.hippo.ehviewer.ktor.reset
import com.hippo.ehviewer.spider.timeoutBySpeed
import com.hippo.ehviewer.util.AppConfig
import com.hippo.ehviewer.util.copyTo
import io.ktor.client.plugins.timeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.accept
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.request
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.utils.io.jvm.javaio.toInputStream
import java.time.LocalDate
import java.util.zip.ZipInputStream
import kotlin.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.io.asSource
import okio.Path
import tachiyomi.data.release.Release

const val API_URL = "https://api.github.com/repos/${BuildConfig.REPO_NAME}"
const val LATEST_RELEASE_URL = "$API_URL/releases/latest"
const val WEB_LATEST_RELEASE_URL = "https://github.com/${BuildConfig.REPO_NAME}/releases/latest"

private const val GITHUB_API_ACCEPT = "application/vnd.github+json"
private const val GITHUB_API_VERSION = "2022-11-28"
private const val UPDATE_CHECK_TIMEOUT_MS = 20_000L

object AppUpdater {
    /**
     * 检查 GitHub Releases 最新正式版本：
     * - `forceCheck = false` 时遵循设置中的「不检查(0) / 每日首次打开(1) / 每周(7)」策略；
     * - 优先走 GitHub REST API（带标准 JSON Accept 头与 20 秒超时）；
     * - 当机场共享出口 IP 遭遇 GitHub API 403 限流或接口波动时，自动降级请求网页 `/releases/latest` 302 重定向解析最新 tag 与直链；
     * - 仅在成功拿到远端回包后才记录本次检查日期与时间戳，避免断网吞掉当日检查机会。
     */
    suspend fun checkForUpdate(forceCheck: Boolean = false): EhRelease? {
        val now = Clock.System.now()
        val today = LocalDate.now().toString()
        val interval = Settings.updateIntervalDays.value
        val shouldCheck = forceCheck || shouldAutoCheckUpdate(
            intervalDays = interval,
            lastUpdateDay = Settings.lastUpdateDay,
            today = today,
            lastEpochSeconds = Settings.lastUpdateTime,
            nowEpochSeconds = now.epochSeconds,
        )
        if (!shouldCheck) return null

        val curVersion = BuildConfig.RAW_VERSION_NAME
        val remoteRelease = fetchLatestReleaseWithFallback()
        Settings.lastUpdateTime = now.epochSeconds
        Settings.lastUpdateDay = today

        if (remoteRelease == null) return null
        if (remoteRelease.downloadLink.isEmpty() && remoteRelease.releaseLink.isEmpty()) return null
        return remoteRelease.takeIf { isRemoteVersionNewer(it.version, curVersion) }
    }

    /**
     * 先请求 GitHub REST API，失败时自动降级走 `github.com/<repo>/releases/latest` 302 Location 兜底通道。
     */
    private suspend fun fetchLatestReleaseWithFallback(): EhRelease? {
        val apiError = try {
            val release = statement(LATEST_RELEASE_URL) {
                headers[HttpHeaders.Accept] = GITHUB_API_ACCEPT
                header("X-GitHub-Api-Version", GITHUB_API_VERSION)
                timeout {
                    requestTimeoutMillis = UPDATE_CHECK_TIMEOUT_MS
                }
            }.executeAndParseAs<Release>()
            return EhRelease(
                version = release.version.trim().removePrefix("v").removePrefix("V"),
                changelog = release.info,
                downloadLink = release.getDownloadLinkOrNull().orEmpty(),
                releaseLink = release.releaseLink.trim(),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            e
        }

        // API 通道受机场 IP 403 限流或波动影响时，降级通过网页 /releases/latest 302 Location 获取最新 tag
        return try {
            val locationOrUrl = noRedirectKtorClient.prepareGet(WEB_LATEST_RELEASE_URL) {
                timeout {
                    requestTimeoutMillis = UPDATE_CHECK_TIMEOUT_MS
                }
            }.execute { response ->
                val status = response.status.value
                if (status >= 400) {
                    throw IllegalStateException("GitHub fallback HTTP $status")
                }
                response.headers[HttpHeaders.Location] ?: response.request.url.toString()
            }
            val tag = extractReleaseTagFromLocation(locationOrUrl) ?: return null
            buildFallbackRelease(
                repoName = BuildConfig.REPO_NAME,
                tag = tag,
                abi = AppConfig.preferredAbi,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            // 若降级通道同样连不上网络，抛出原始错误供界面提示
            throw apiError
        }
    }

    suspend fun downloadUpdate(url: String, path: Path) {
        val isZip = url.endsWith("zip", ignoreCase = true)
        timeoutBySpeed(
            url,
            {
                statement(url) {
                    // 解除全局 10 秒请求总超时，避免较大 APK 在代理环境下被强杀（由 timeoutBySpeed 网速看门狗兜底）
                    timeout { reset() }
                    // https://docs.github.com/en/rest/releases/assets?apiVersion=2022-11-28#get-a-release-asset
                    if (!isZip) accept(ContentType.Application.OctetStream)
                    it()
                }
            },
            { _, _, _ -> },
            { response ->
                if (isZip) {
                    response.bodyAsChannel().toInputStream().use { stream ->
                        ZipInputStream(stream).use { zip ->
                            zip.nextEntry
                            path.write { transferFrom(zip.asSource()) }
                        }
                    }
                } else {
                    response.bodyAsChannel().copyTo(path)
                }
            },
        )
    }
}

suspend inline fun statement(
    url: String,
    builder: HttpRequestBuilder.() -> Unit = {},
) = ktorClient.prepareGet(url) {
    apply(builder)
}

data class EhRelease(
    val version: String,
    val changelog: String,
    val downloadLink: String,
    val releaseLink: String = "",
)

/**
 * 从 GitHub `/releases/latest` 的 302 `Location` 或最终 URL 中提取发布标签（例如 `.../releases/tag/v1.16.4` -> `v1.16.4`）。
 * 若仓库尚无正式 Release（重定向回 `/releases`），返回 `null`。
 */
internal fun extractReleaseTagFromLocation(location: String?): String? {
    val raw = location?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val marker = "/releases/tag/"
    val idx = raw.indexOf(marker, ignoreCase = true)
    if (idx < 0) return null
    val tag = raw.substring(idx + marker.length)
        .substringBefore('?')
        .substringBefore('#')
        .trim('/')
        .trim()
    return tag.takeIf { it.isNotEmpty() }
}

/**
 * 根据降级解析到的 Release tag 与当前设备 ABI，构造与 `.github/workflows/build-release.yml` 严格一致的直链与发布页地址。
 */
internal fun buildFallbackRelease(
    repoName: String,
    tag: String,
    abi: String,
): EhRelease {
    val cleanTag = tag.trim()
    val cleanVersion = cleanTag.removePrefix("v").removePrefix("V")
    val safeAbi = abi.trim().ifEmpty { "universal" }
    val base = "https://github.com/${repoName.trim('/')}"
    return EhRelease(
        version = cleanVersion,
        changelog = "",
        downloadLink = "$base/releases/download/$cleanTag/EhViewer-$cleanTag-$safeAbi.apk",
        releaseLink = "$base/releases/tag/$cleanTag",
    )
}

/**
 * 判断启动时是否应自动触发 GitHub 版本检查：
 * - `intervalDays <= 0`：关闭自动检查；
 * - `intervalDays == 1`：自然日首次打开检查一次（只要本地日期与上次检查日期不同即触发）；
 * - `intervalDays > 1`（如每周 7 天）：距上次成功检查满 `intervalDays` 天后触发。
 */
internal fun shouldAutoCheckUpdate(
    intervalDays: Int,
    lastUpdateDay: String,
    today: String,
    lastEpochSeconds: Long,
    nowEpochSeconds: Long,
): Boolean {
    if (intervalDays <= 0) return false
    if (intervalDays == 1) {
        return lastUpdateDay != today
    }
    if (lastEpochSeconds <= 0L) return true
    return nowEpochSeconds - lastEpochSeconds >= intervalDays.toLong() * 86_400L
}

/**
 * 将历史旧版的多档更新周期平滑映射到精简后的 3 档（0=不检查 / 1=每日 / 7=每周）。
 */
internal fun normalizeUpdateInterval(rawDays: Int): Int = when {
    rawDays <= 0 -> 0
    rawDays <= 3 -> 1
    else -> 7
}

/**
 * 比较远端发布版本号是否严格高于本地当前版本：
 * - 自动忽略前导 `v`/`V`；
 * - 逐段比较点分数字版本号；
 * - 若主版本号相等，且本地为 `-SNAPSHOT` 而远端为正式版，视为有新正式版可更新；
 * - 同版本或更低版本返回 `false`，避免稳定渠道反复提示更新。
 */
internal fun isRemoteVersionNewer(remoteVersion: String, currentVersion: String): Boolean {
    val cleanRemote = remoteVersion.trim().removePrefix("v").removePrefix("V")
    val cleanCurrent = currentVersion.trim().removePrefix("v").removePrefix("V")
    if (cleanRemote.isEmpty() || cleanCurrent.isEmpty()) return false

    val remoteCore = cleanRemote.substringBefore('-')
    val currentCore = cleanCurrent.substringBefore('-')
    val remoteParts = remoteCore.split('.').map { it.toIntOrNull() ?: 0 }
    val currentParts = currentCore.split('.').map { it.toIntOrNull() ?: 0 }
    val maxLen = maxOf(remoteParts.size, currentParts.size)

    for (i in 0 until maxLen) {
        val r = remoteParts.getOrElse(i) { 0 }
        val c = currentParts.getOrElse(i) { 0 }
        if (r != c) return r > c
    }

    val currentIsSnapshot = cleanCurrent.contains("SNAPSHOT", ignoreCase = true)
    val remoteIsSnapshot = cleanRemote.contains("SNAPSHOT", ignoreCase = true)
    return currentIsSnapshot && !remoteIsSnapshot
}
