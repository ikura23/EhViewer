package com.hippo.ehviewer.updater

import com.ehviewer.core.files.write
import com.hippo.ehviewer.BuildConfig
import com.hippo.ehviewer.EhApplication.Companion.ktorClient
import com.hippo.ehviewer.Settings
import com.hippo.ehviewer.client.executeAndParseAs
import com.hippo.ehviewer.spider.timeoutBySpeed
import com.hippo.ehviewer.util.copyTo
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.accept
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.ContentType
import io.ktor.utils.io.jvm.javaio.toInputStream
import java.time.LocalDate
import java.util.zip.ZipInputStream
import kotlin.time.Clock
import kotlinx.io.asSource
import okio.Path
import tachiyomi.data.release.Release

const val API_URL = "https://api.github.com/repos/${BuildConfig.REPO_NAME}"
const val LATEST_RELEASE_URL = "$API_URL/releases/latest"

object AppUpdater {
    /**
     * 检查 GitHub Releases 最新正式版本：
     * - `forceCheck = false` 时遵循设置中的「不检查(0) / 每日首次打开(1) / 每周(7)」策略；
     * - 仅在成功拿到远端回包后才记录本次检查日期与时间戳，避免断网/临时波动吞掉当日检查机会。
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

        // 公开版统一使用 GitHub Releases 正式更新通道，避免拉取需鉴权的 Actions Artifact 死链。
        val curVersion = BuildConfig.RAW_VERSION_NAME
        val release = statement(LATEST_RELEASE_URL).executeAndParseAs<Release>()
        Settings.lastUpdateTime = now.epochSeconds
        Settings.lastUpdateDay = today

        val latestVersion = release.version.trim()
        val description = release.info
        val downloadUrl = release.getDownloadLinkOrNull().orEmpty()
        val releaseLink = release.releaseLink.trim()
        if (downloadUrl.isEmpty() && releaseLink.isEmpty()) return null
        if (isRemoteVersionNewer(latestVersion, curVersion)) {
            return EhRelease(
                version = latestVersion.removePrefix("v").removePrefix("V"),
                changelog = description,
                downloadLink = downloadUrl,
                releaseLink = releaseLink,
            )
        }
        return null
    }

    suspend fun downloadUpdate(url: String, path: Path) {
        val isZip = url.endsWith("zip")
        timeoutBySpeed(
            url,
            {
                statement(url) {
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
