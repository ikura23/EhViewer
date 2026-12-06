/*
 * Copyright 2016 Hippo Seven
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.hippo.ehviewer.client

import arrow.core.Either
import arrow.core.left
import arrow.core.partially2
import arrow.core.right
import arrow.fx.coroutines.parMap
import arrow.fx.coroutines.parZip
import com.ehviewer.core.i18n.R
import com.ehviewer.core.model.BaseGalleryInfo
import com.ehviewer.core.model.GalleryInfo
import com.ehviewer.core.network.EhCookieStore
import com.ehviewer.core.util.logcat
import com.hippo.ehviewer.EhDB
import com.hippo.ehviewer.Settings
import com.hippo.ehviewer.client.data.FavListUrlBuilder
import com.hippo.ehviewer.client.data.fillInfo
import com.hippo.ehviewer.client.data.filterComments
import com.hippo.ehviewer.client.exception.CloudflareBypassException
import com.hippo.ehviewer.client.exception.EhError
import com.hippo.ehviewer.client.exception.EhException
import com.hippo.ehviewer.client.exception.InsufficientFundsException
import com.hippo.ehviewer.client.exception.InsufficientGpException
import com.hippo.ehviewer.client.exception.IpBannedException
import com.hippo.ehviewer.client.exception.NoHathClientException
import com.hippo.ehviewer.client.exception.NoHitsFoundException
import com.hippo.ehviewer.client.exception.NotLoggedInException
import com.hippo.ehviewer.client.exception.ParseException
import com.hippo.ehviewer.client.parser.ArchiveParser
import com.hippo.ehviewer.client.parser.EventPaneParser
import com.hippo.ehviewer.client.parser.FavParserResult
import com.hippo.ehviewer.client.parser.FavoritesParser
import com.hippo.ehviewer.client.parser.GalleryApiParser
import com.hippo.ehviewer.client.parser.GalleryDetailParser
import com.hippo.ehviewer.client.parser.GalleryListParser
import com.hippo.ehviewer.client.parser.GalleryMultiPageViewerPTokenParser
import com.hippo.ehviewer.client.parser.GalleryPageParser
import com.hippo.ehviewer.client.parser.GalleryTokenApiParser
import com.hippo.ehviewer.client.parser.GpExchangeResult
import com.hippo.ehviewer.client.parser.HathPerksResult
import com.hippo.ehviewer.client.parser.HomeParser
import com.hippo.ehviewer.client.parser.MyTagsPage
import com.hippo.ehviewer.client.parser.MyTagsParser
import com.hippo.ehviewer.client.parser.ProfileParser
import com.hippo.ehviewer.client.parser.RateGalleryResult
import com.hippo.ehviewer.client.parser.SignInParser
import com.hippo.ehviewer.client.parser.SiteHubParser
import com.hippo.ehviewer.client.parser.SiteNewsItem
import com.hippo.ehviewer.client.parser.TorrentParser
import com.hippo.ehviewer.client.parser.TorrentResult
import com.hippo.ehviewer.client.parser.UConfigFormParser
import com.hippo.ehviewer.client.parser.UConfigSnapshot
import com.hippo.ehviewer.client.parser.UserConfigParser
import com.hippo.ehviewer.client.parser.VoteCommentResult
import com.hippo.ehviewer.client.parser.VoteTagParser
import com.hippo.ehviewer.dailycheck.showEventNotification
import com.hippo.ehviewer.dailycheck.today
import com.hippo.ehviewer.util.AppConfig
import com.hippo.ehviewer.util.ReadableTime
import com.hippo.ehviewer.util.bodyAsUtf8Text
import com.hippo.ehviewer.util.ensureSuccess
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.HttpStatement
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.request
import io.ktor.http.Url
import io.ktor.util.moveToByteArray
import io.ktor.utils.io.pool.DirectByteBufferPool
import io.ktor.utils.io.pool.useInstance
import io.ktor.utils.io.readAvailable
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.ceil
import kotlin.system.measureTimeMillis
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.SerializationException
import kotlinx.serialization.cbor.Cbor
import kotlinx.serialization.decodeFromByteArray
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonArray
import kotlinx.serialization.json.put
import moe.tarsin.coroutines.removeAllSuspend
import moe.tarsin.coroutines.runSuspendCatching
import okio.buffer
import okio.sink
import splitties.init.appCtx

// https://ehwiki.org/wiki/API#Basics
private const val MAX_REQUEST_SIZE = 25
private const val MAX_SEQUENTIAL_REQUESTS = 5
private const val REQUEST_INTERVAL = 5000L

private val Url.isLogin get() = segments.firstOrNull() == "bounce_login.php"

private fun Either<String, ByteBuffer>.saveParseError(e: Throwable) {
    val dir = AppConfig.externalParseErrorDir ?: return
    val file = File(dir, ReadableTime.getFilenamableTime() + ".txt")
    file.sink().buffer().use { sink ->
        with(sink) {
            writeUtf8(e.message + "\n")
            onLeft { writeUtf8(it) }
            onRight { write(it) }
        }
    }
}

private fun rethrowExactly(response: HttpResponse, body: Either<String, ByteBuffer>, e: Throwable): Nothing {
    // Don't translate coroutine cancellation
    if (e is CancellationException) throw e

    if (response.headers["cf-mitigated"] == "challenge") throw CloudflareBypassException()

    // Check sad panda (without panda)
    val empty = body.fold(
        { it.isEmpty() },
        { !it.hasRemaining() },
    )
    if (empty) {
        val message = if (response.request.url.host == EhUrl.DOMAIN_EX) {
            "Sad Panda\n(without panda)"
        } else {
            appCtx.getString(R.string.error_ip_banned)
        }
        throw IpBannedException(message)
    }

    // Parse error from rust
    val error = body.getOrNull()?.runCatching {
        val array = moveToByteArray()
        rewind()
        Cbor.decodeFromByteArray<EhError>(array)
    }?.getOrNull()

    // Check Gallery Not Available - 404
    if (error is EhError.GalleryUnavailable) throw EhException(error.message)

    // Check bad response code
    response.status.ensureSuccess()

    when (error) {
        EhError.NoHits -> throw NoHitsFoundException()
        EhError.NoWatched -> throw EhException(R.string.gallery_list_empty_hit_subscription)
        EhError.NeedLogin -> throw NotLoggedInException()
        EhError.NoHathClient -> throw NoHathClientException()
        EhError.InsufficientFunds -> throw InsufficientFundsException()
        is EhError.IpBanned -> throw IpBannedException(error.message)
        is EhError.Error -> throw EhException(error.message)
        else -> Unit
    }

    if (e is ParseException || e is SerializationException) {
        body.onLeft { if ("<" !in it) throw IpBannedException(it) }
        if (Settings.saveParseErrorBody.value) body.saveParseError(e)
        throw EhException(appCtx.getString(R.string.error_parse_error), e)
    }

    // We can't translate it, rethrow it anyway
    throw e
}

private val httpContentPool = DirectByteBufferPool(8, 0x80000)

private suspend inline fun <T> HttpStatement.fetchUsingAsText(crossinline block: suspend String.() -> T) = executeSafely { response ->
    if (response.request.url.isLogin) throw NotLoggedInException()
    val body = response.bodyAsUtf8Text()
    runSuspendCatching {
        block(body)
    }.onFailure {
        rethrowExactly(response, body.left(), it)
    }.getOrThrow()
}

private suspend inline fun <T> HttpStatement.fetchUsingAsByteBuffer(crossinline block: suspend ByteBuffer.() -> T) = executeSafely { response ->
    if (response.request.url.isLogin) throw NotLoggedInException()
    httpContentPool.useInstance { buffer ->
        with(response.bodyAsChannel()) { while (!isClosedForRead) readAvailable(buffer) }
        buffer.flip()
        runSuspendCatching {
            block(buffer)
        }.onFailure {
            buffer.rewind()
            rethrowExactly(response, buffer.right(), it)
        }.getOrThrow()
    }
}

object EhEngine {
    suspend fun getOriginalImageUrl(url: String, referer: String?) = noRedirectEhRequest(url, referer).executeSafely { response ->
        val location = response.headers["Location"] ?: run {
            val body = response.bodyAsUtf8Text()
            rethrowExactly(response, body.left(), InsufficientGpException())
        }
        if (Url(location).isLogin) throw InsufficientGpException()
        location
    }

    suspend fun getPTokenListFromMpv(gid: Long, token: String) = ehRequest(EhUrl.getGalleryMultiPageViewerUrl(gid, token), EhUrl.referer)
        .fetchUsingAsText(GalleryMultiPageViewerPTokenParser::parse)

    suspend fun getTorrentList(gid: Long, token: String): TorrentResult {
        val url = EhUrl.getTorrentUrl(gid, token)
        val referer = EhUrl.getGalleryDetailUrl(gid, token)
        return ehRequest(url, referer).fetchUsingAsByteBuffer(TorrentParser::parse)
    }

    suspend fun getTorrentKey() = EhCookieStore.getUserId()?.let { id ->
        val key = ehRequest(EhUrl.URL_HOME).fetchUsingAsText(HomeParser::parseTorrentKey)
        "${id}x$key"
    }

    suspend fun getArchiveList(gid: Long, token: String): ArchiveParser.Result {
        val url = EhUrl.getArchiveUrl(gid, token)
        val funds = if (EhUtils.isExHentai) getFunds() else null
        return ehRequest(url, EhUrl.getGalleryDetailUrl(gid, token))
            .fetchUsingAsByteBuffer(ArchiveParser::parse.partially2(funds))
    }

    suspend fun getImageLimits() = parZip(
        { ehRequest(EhUrl.URL_HOME).fetchUsingAsByteBuffer(HomeParser::parse) },
        { getFunds() },
        { limits, funds -> HomeParser.Result(limits, funds) },
    )

    private suspend fun getFunds() = ehRequest(EhUrl.URL_FUNDS).fetchUsingAsText(HomeParser::parseFunds)

    suspend fun getNews(parse: Boolean) = ehRequest(EhUrl.URL_NEWS, EhUrl.REFERER_E)
        .fetchUsingAsByteBuffer { if (parse) EventPaneParser.parse(this) else null }

    suspend fun getProfile(): ProfileParser.Result {
        val url = ehRequest(EhUrl.URL_FORUMS).fetchUsingAsByteBuffer(ProfileParser::parseProfileUrl)
        return ehRequest(url, EhUrl.URL_FORUMS).fetchUsingAsByteBuffer(ProfileParser::parse)
    }

    suspend fun getUConfig(gallerySite: Int) {
        val url = EhUrl.getUConfigUrl(gallerySite)
        runSuspendCatching {
            ehRequest(url).fetchUsingAsByteBuffer(UserConfigParser::parse)
        }.onFailure { throwable ->
            // It may get redirected when accessing ex for the first time
            if (url == EhUrl.URL_UCONFIG_EX) {
                logcat(throwable)
                ehRequest(url).fetchUsingAsByteBuffer(UserConfigParser::parse)
            } else {
                throw throwable
            }
        }
    }

    /**
     * 拉取并解析 `uconfig.php` 完整表单快照，供原生网站设置页读取与安全回传使用。
     */
    suspend fun getUConfigForm(gallerySite: Int = Settings.gallerySite.value): UConfigSnapshot {
        val url = EhUrl.getUConfigUrl(gallerySite)
        val html = runSuspendCatching {
            ehRequest(url).fetchUsingAsText { this }
        }.getOrElse { throwable ->
            if (url == EhUrl.URL_UCONFIG_EX) {
                logcat(throwable)
                ehRequest(url).fetchUsingAsText { this }
            } else {
                throw throwable
            }
        }
        return UConfigFormParser.parse(html) ?: throw EhException("Failed to parse uconfig form")
    }

    /**
     * 全量提交 `uconfig.php` 表单参数并刷新本地 Cookie 与云端收藏夹名称缓存。
     */
    suspend fun saveUConfigForm(
        params: List<Pair<String, String>>,
        gallerySite: Int = Settings.gallerySite.value,
    ): UConfigSnapshot {
        val url = EhUrl.getUConfigUrl(gallerySite)
        val origin = if (gallerySite == EhUrl.SITE_EX) EhUrl.ORIGIN_EX else EhUrl.ORIGIN_E
        val html = ehRequest(url, url, origin) {
            formBody {
                params.forEach { (key, value) -> append(key, value) }
            }
        }.fetchUsingAsText { this }
        EhCookieStore.flush()
        val snapshot = UConfigFormParser.parse(html) ?: getUConfigForm(gallerySite)
        if (snapshot.favoriteCategories.size == 10 && snapshot.favoriteCategories.any { it.isNotBlank() }) {
            Settings.favCat = snapshot.favoriteCategories.mapIndexed { idx, name ->
                name.ifBlank { "Favorites $idx" }
            }.toTypedArray()
        }
        return snapshot
    }

    /**
     * 切换 `uconfig.php` 当前激活配置档（Profile），刷新 Cookie 并返回新配置档的完整表单快照。
     */
    suspend fun switchUConfigProfile(
        profileId: String,
        gallerySite: Int = Settings.gallerySite.value,
    ): UConfigSnapshot {
        val url = EhUrl.getUConfigUrl(gallerySite)
        val origin = if (gallerySite == EhUrl.SITE_EX) EhUrl.ORIGIN_EX else EhUrl.ORIGIN_E
        val params = UConfigFormParser.buildSwitchProfileParams(profileId)
        val html = ehRequest(url, url, origin) {
            formBody {
                params.forEach { (key, value) -> append(key, value) }
            }
        }.fetchUsingAsText { this }
        EhCookieStore.flush()
        val snapshot = UConfigFormParser.parse(html) ?: getUConfigForm(gallerySite)
        if (snapshot.favoriteCategories.size == 10 && snapshot.favoriteCategories.any { it.isNotBlank() }) {
            Settings.favCat = snapshot.favoriteCategories.mapIndexed { idx, name ->
                name.ifBlank { "Favorites $idx" }
            }.toTypedArray()
        }
        return snapshot
    }

    /**
     * 拉取并解析云端「我的标签（My Tags）」指定标签集；非合法页面直接抛错，避免把错误页误判为空规则。
     */
    suspend fun getMyTags(tagsetId: Int? = null): MyTagsPage {
        val url = ehUrl(
            path = EhUrl.MY_TAGS_PATH,
        ) {
            if (tagsetId != null && tagsetId > 0) {
                addQueryParameter("tagset", tagsetId.toString())
            }
        }.buildString()
        val html = ehRequest(url, EhUrl.referer).fetchUsingAsText { this }
        return MyTagsParser.parseStrict(html) ?: throw EhException("Failed to parse My Tags page")
    }

    /**
     * 向指定 Tagset 新增一条云端标签规则，校验响应页面有效且目标标签已实际落库。
     */
    suspend fun addMyTag(
        tagsetId: Int,
        tagName: String,
        watched: Boolean,
        hidden: Boolean,
        colorHex: String?,
        weight: Int,
    ): MyTagsPage {
        val url = ehUrl(EhUrl.MY_TAGS_PATH) {
            if (tagsetId > 0) addQueryParameter("tagset", tagsetId.toString())
        }.buildString()
        val html = ehRequest(url, url, EhUrl.origin) {
            formBody {
                append("usertag_action", "add")
                append("usertag_target", "0")
                append("tagname_new", tagName)
                if (watched) append("tagwatch_new", "on")
                if (hidden) append("taghide_new", "on")
                append("tagcolor_new", colorHex.orEmpty())
                append("tagweight_new", weight.coerceIn(-99, 99).toString())
            }
        }.fetchUsingAsText { this }
        val page = MyTagsParser.parseStrict(html) ?: throw EhException("Invalid response while adding tag")
        MyTagsParser.verifyAddResult(page, tagsetId, tagName, watched, hidden)?.let { throw EhException(it) }
        return page
    }

    /**
     * 通过原站 `api.php` 的 `setusertag` 方法更新已有用户标签的关注/屏蔽/高亮色/权重。
     */
    suspend fun updateMyTag(
        apiUid: Long,
        apiKey: String,
        tagId: Long,
        watched: Boolean,
        hidden: Boolean,
        colorHex: String?,
        weight: Int,
    ) {
        if (apiUid <= 0 || apiKey.isBlank()) {
            throw EhException("Missing My Tags API credentials")
        }
        val response = ehRequest(EhUrl.apiUrl, EhUrl.myTagsUrl, EhUrl.origin) {
            jsonBody {
                put("method", "setusertag")
                put("apiuid", apiUid)
                put("apikey", apiKey)
                put("tagid", tagId)
                put("tagwatch", if (watched) 1 else 0)
                put("taghide", if (hidden) 1 else 0)
                put("tagcolor", colorHex.orEmpty())
                put("tagweight", weight.coerceIn(-99, 99))
            }
        }.fetchUsingAsText { this }
        if (response.contains("\"error\"")) {
            throw EhException(response)
        }
    }

    /**
     * 从指定 Tagset 删除一条已有云端标签规则，校验响应有效且目标标签已实际移除。
     */
    suspend fun deleteMyTag(tagsetId: Int, tagId: Long): MyTagsPage {
        val url = ehUrl(EhUrl.MY_TAGS_PATH) {
            if (tagsetId > 0) addQueryParameter("tagset", tagsetId.toString())
        }.buildString()
        val html = ehRequest(url, url, EhUrl.origin) {
            formBody {
                append("usertag_action", "mass")
                append("usertag_target", "delete")
                append("modify_usertags[]", tagId.toString())
            }
        }.fetchUsingAsText { this }
        val page = MyTagsParser.parseStrict(html) ?: throw EhException("Invalid response while deleting tag")
        MyTagsParser.verifyDeleteResult(page, tagsetId, tagId)?.let { throw EhException(it) }
        return page
    }

    /**
     * 更新指定 Tagset 的启用状态、默认高亮色与可选名称，校验响应有效且改动已实际生效。
     */
    suspend fun saveMyTagSetSettings(
        tagsetId: Int,
        enabled: Boolean,
        colorHex: String?,
        renameTo: String? = null,
    ): MyTagsPage {
        val url = ehUrl(EhUrl.MY_TAGS_PATH) {
            if (tagsetId > 0) addQueryParameter("tagset", tagsetId.toString())
        }.buildString()
        val html = ehRequest(url, url, EhUrl.origin) {
            formBody {
                append("tagset_action", "update")
                if (enabled) append("tagset_enable", "on")
                append("tagset_color", colorHex.orEmpty())
                if (!renameTo.isNullOrBlank()) {
                    append("tagset_name", renameTo.trim())
                }
            }
        }.fetchUsingAsText { this }
        val page = MyTagsParser.parseStrict(html) ?: throw EhException("Invalid response while saving tagset")
        MyTagsParser.verifyTagSetUpdateResult(page, tagsetId, enabled, colorHex)?.let { throw EhException(it) }
        return page
    }

    /**
     * 拉取并解析原站官方新闻公告（`news.php`）。
     */
    suspend fun getSiteNews(): List<SiteNewsItem> {
        val html = ehRequest(EhUrl.URL_NEWS, EhUrl.REFERER_E).fetchUsingAsText { this }
        return SiteHubParser.parseNews(html)
    }

    /**
     * 拉取并解析原站 Hath Perks 特权列表（`hathperks.php`，需登录）。
     */
    suspend fun getHathPerks(): HathPerksResult {
        val html = ehRequest(EhUrl.URL_HATH_PERKS, EhUrl.REFERER_E).fetchUsingAsText { this }
        return SiteHubParser.parseHathPerks(html)
    }

    /**
     * 拉取并解析原站 GP 汇率与买卖盘口（`exchange.php?t=gp`，需登录）。
     */
    suspend fun getGpExchange(): GpExchangeResult {
        val html = ehRequest(EhUrl.URL_FUNDS, EhUrl.REFERER_E).fetchUsingAsText { this }
        return SiteHubParser.parseGpExchange(html)
    }

    suspend fun getGalleryPage(url: String, gid: Long, token: String): GalleryPageParser.Result {
        val referer = EhUrl.getGalleryDetailUrl(gid, token)
        return ehRequest(url, referer).fetchUsingAsText(GalleryPageParser::parse)
    }

    suspend fun getGalleryList(url: String) = ehRequest(url, EhUrl.referer).fetchUsingAsByteBuffer(GalleryListParser::parse)
        .apply { galleryInfoList.fillInfo(url, true) }
        .takeUnless { it.galleryInfoList.isEmpty() } ?: GalleryListParser.emptyResult

    suspend fun getGalleryDetail(url: String) = ehRequest(url, EhUrl.referer).fetchUsingAsByteBuffer(GalleryDetailParser::parse).run {
        event?.let {
            Settings.lastDawnDays = today
            showEventNotification(it)
        }
        detail.apply {
            // Fill info for database
            fillInfo()
            filterComments()
        }
    }

    suspend fun getPreviewList(url: String) = ehRequest(url, EhUrl.referer).fetchUsingAsByteBuffer(GalleryDetailParser::parsePreviews)

    suspend fun getFavorites(url: String) = ehRequest(url, EhUrl.referer).fetchUsingAsByteBuffer(FavoritesParser::parse)
        .apply { galleryInfoList.fillInfo(url) }

    suspend fun signIn(username: String, password: String): String {
        val referer = "https://forums.e-hentai.org/index.php?act=Login&CODE=00"
        val url = EhUrl.API_SIGN_IN
        val origin = "https://forums.e-hentai.org"
        return ehRequest(url, referer, origin) {
            formBody {
                append("referer", referer)
                append("b", "")
                append("bt", "")
                append("UserName", username)
                append("PassWord", password)
                append("CookieDate", "1")
            }
        }.fetchUsingAsText(SignInParser::parse)
    }

    suspend fun commentGallery(url: String, comment: String, id: Long = -1) = ehRequest(url, url, EhUrl.origin) {
        formBody {
            if (id == -1L) {
                append("commenttext_new", comment)
            } else {
                append("commenttext_edit", comment)
                append("edit_comment", id.toString())
            }
        }
    }.executeSafely { response ->
        // Ktor does not handle POST redirect, we need to do it manually
        // https://youtrack.jetbrains.com/issue/KTOR-478
        val location = response.headers["Location"] ?: url
        ehRequest(location, url).fetchUsingAsByteBuffer(GalleryDetailParser::parseComments)
    }

    suspend fun modifyFavorites(gid: Long, token: String, dstCat: Int = -1, note: String = "") {
        val catStr: String = when (dstCat) {
            -1 -> "favdel"
            in 0..9 -> dstCat.toString()
            else -> throw EhException("Invalid dstCat: $dstCat")
        }
        val url = EhUrl.getAddFavorites(gid, token)
        ehRequest(url, url, EhUrl.origin) {
            formBody {
                append("favcat", catStr)
                append("favnote", note)
                // apply=Add+to+Favorites is not necessary, just use apply=Apply+Changes all the time
                append("apply", "Apply Changes")
                append("update", "1")
            }
        }.executeSafely { }
    }

    suspend fun getFavoriteNote(gid: Long, token: String) = ehRequest(EhUrl.getAddFavorites(gid, token), EhUrl.getGalleryDetailUrl(gid, token))
        .fetchUsingAsText(FavoritesParser::parseNote)

    suspend fun downloadArchive(gid: Long, token: String, res: String, isHath: Boolean): String? {
        val url = EhUrl.getArchiveUrl(gid, token)
        val referer = EhUrl.getGalleryDetailUrl(gid, token)
        val request = ehRequest(url, referer, EhUrl.origin) {
            formBody {
                if (isHath) {
                    append("hathdl_xres", res)
                } else {
                    append("dltype", res)
                    if (res == "org") {
                        append("dlcheck", "Download Original Archive")
                    } else {
                        append("dlcheck", "Download Resample Archive")
                    }
                }
            }
        }
        var result = request.fetchUsingAsByteBuffer(ArchiveParser::parseArchiveUrl)
        if (!isHath) {
            if (result == null) {
                // Wait for the server to prepare archives
                delay(1000)
                result = request.fetchUsingAsByteBuffer(ArchiveParser::parseArchiveUrl)
                if (result == null) throw EhException("Archive unavailable")
            }
            return result
        }
        return null
    }

    suspend fun resetImageLimits() = ehRequest(EhUrl.URL_HOME) {
        formBody {
            append("reset_imagelimit", "Reset Quota")
        }
    }.fetchUsingAsText(HomeParser::parseResetLimits)

    suspend fun modifyFavorites(gidArray: LongArray, srcCat: Int, dstCat: Int): FavParserResult {
        val url = ehUrl(EhUrl.FAV_PATH) {
            if (FavListUrlBuilder.isValidFavCat(srcCat)) addQueryParameter("favcat", srcCat.toString())
        }.buildString()
        val catStr: String = when (dstCat) {
            -1 -> "delete"
            in 0..9 -> "fav$dstCat"
            else -> throw EhException("Invalid dstCat: $dstCat")
        }
        return ehRequest(url, url, EhUrl.origin) {
            formBody {
                append("ddact", catStr)
                gidArray.forEach { append("modifygids[]", it.toString()) }
            }
        }.fetchUsingAsByteBuffer(FavoritesParser::parse).apply { galleryInfoList.fillInfo(url) }
    }

    suspend fun getGalleryPageApi(gid: Long, index: Int, pToken: String, showKey: String?, previousPToken: String?): GalleryPageParser.Result {
        val referer = if (index > 0 && previousPToken != null) EhUrl.getPageUrl(gid, index - 1, previousPToken) else null
        return ehRequest(EhUrl.apiUrl, referer, EhUrl.origin) {
            jsonBody {
                put("method", "showpage")
                put("gid", gid)
                put("page", index + 1)
                put("imgkey", pToken)
                put("showkey", showKey)
            }
        }.fetchUsingAsText { GalleryPageParser.parse(filterNot { it == '\\' }) }
    }

    suspend fun rateGallery(apiUid: Long, apiKey: String?, gid: Long, token: String, rating: Float): RateGalleryResult = ehRequest(EhUrl.apiUrl, EhUrl.getGalleryDetailUrl(gid, token), EhUrl.origin) {
        jsonBody {
            put("method", "rategallery")
            put("apiuid", apiUid)
            put("apikey", requireNotNull(apiKey))
            put("gid", gid)
            put("token", token)
            put("rating", ceil((rating * 2).toDouble()).toInt())
        }
    }.fetchUsingAsText(String::parseAs)

    suspend fun fillGalleryListByApi(galleryInfoList: List<GalleryInfo>, referer: String? = null) = galleryInfoList.chunked(MAX_REQUEST_SIZE).chunked(MAX_SEQUENTIAL_REQUESTS).forEachIndexed { index, chunk ->
        if (index != 0) {
            delay(REQUEST_INTERVAL)
        }
        chunk.parMap {
            ehRequest(EhUrl.apiUrl, referer, EhUrl.origin) {
                jsonBody {
                    put("method", "gdata")
                    array("gidlist") {
                        it.forEach { info ->
                            addJsonArray {
                                add(info.gid)
                                add(info.token)
                            }
                        }
                    }
                    put("namespace", 1)
                }
            }.fetchUsingAsText { GalleryApiParser.parse(this, it) }
        }
    }

    suspend fun voteComment(apiUid: Long, apiKey: String?, gid: Long, token: String, commentId: Long, commentVote: Int): VoteCommentResult = ehRequest(EhUrl.apiUrl, EhUrl.referer, EhUrl.origin) {
        jsonBody {
            put("method", "votecomment")
            put("apiuid", apiUid)
            put("apikey", requireNotNull(apiKey))
            put("gid", gid)
            put("token", token)
            put("comment_id", commentId)
            put("comment_vote", commentVote)
        }
    }.fetchUsingAsText(String::parseAs)

    suspend fun voteTag(apiUid: Long, apiKey: String?, gid: Long, token: String, tags: String, vote: Int) = ehRequest(EhUrl.apiUrl, EhUrl.referer, EhUrl.origin) {
        jsonBody {
            put("method", "taggallery")
            put("apiuid", apiUid)
            put("apikey", requireNotNull(apiKey))
            put("gid", gid)
            put("token", token)
            put("tags", tags)
            put("vote", vote)
        }
    }.fetchUsingAsByteBuffer(VoteTagParser::parse)

    suspend fun getGalleryToken(gid: Long, gtoken: String, page: Int) = ehRequest(EhUrl.apiUrl, EhUrl.referer, EhUrl.origin) {
        jsonBody {
            put("method", "gtoken")
            array("pagelist") {
                addJsonArray {
                    add(gid)
                    add(gtoken)
                    add(page + 1)
                }
            }
        }
    }.fetchUsingAsText(GalleryTokenApiParser::parse)

    private suspend fun MutableList<BaseGalleryInfo>.fillInfo(url: String, filter: Boolean = false) = with(EhFilter) {
        if (filter) removeAllSuspend { filterTitle(it) || filterUploader(it) }
        // 全局 Non-H 模式兜底：拦截 /popular、/toplist.php 等服务端忽略 f_cats 的列表中非 Non-H 画廊
        if (filter && Settings.nonHMode.value) removeAllSuspend { it.category != EhUtils.NON_H }
        val hasTags = any { !it.simpleTags.isNullOrEmpty() }
        val hasPages = any { it.pages != 0 }
        val hasRated = any { it.rated }
        val needApi = filter && needTags() && !hasTags || Settings.showGalleryPages.value && !hasPages || hasRated
        if (needApi) fillGalleryListByApi(this@fillInfo, url)
        if (filter) removeAllSuspend { filterUploader(it) || filterTag(it) || filterTagNamespace(it) }
        forEach {
            if (it.favoriteSlot == GalleryInfo.NOT_FAVORITED && EhDB.containLocalFavorites(it.gid)) {
                it.favoriteSlot = GalleryInfo.LOCAL_FAVORITED
            }
            if (!needApi) it.generateSLang()
        }
    }

    suspend fun addFavorites(galleryList: List<Pair<Long, String>>, dstCat: Int) {
        galleryList.forEach { (gid, token) ->
            // https://github.com/FooIbar/EhViewer/issues/1190
            // Workaround for duplicate items when sorting by favorited time
            val timeTaken = measureTimeMillis {
                modifyFavorites(gid, token, dstCat)
            }
            delay(1000 - timeTaken)
        }
    }
}
