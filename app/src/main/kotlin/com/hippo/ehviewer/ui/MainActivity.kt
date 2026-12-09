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
package com.hippo.ehviewer.ui

import android.annotation.SuppressLint
import android.app.assist.AssistContent
import android.content.ContentResolver.SCHEME_CONTENT
import android.content.ContentResolver.SCHEME_FILE
import android.content.Intent
import android.content.pm.verify.domain.DomainVerificationManager
import android.content.pm.verify.domain.DomainVerificationUserState.DOMAIN_STATE_NONE
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerDefaults
import androidx.compose.material3.DrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberDrawerState2
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.currentCompositeKeyHashCode
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import androidx.core.net.toUri
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.rememberNavController
import com.ehviewer.core.files.isDirectory
import com.ehviewer.core.files.toOkioPath
import com.ehviewer.core.i18n.R
import com.ehviewer.core.ui.component.LabeledCheckbox
import com.ehviewer.core.ui.component.LocalSideSheetState
import com.ehviewer.core.ui.component.MutableSideSheet
import com.ehviewer.core.ui.icons.EhIcons
import com.ehviewer.core.ui.icons.filled.Subscriptions
import com.ehviewer.core.ui.util.LocalSnackBarFabPadding
import com.ehviewer.core.ui.util.LocalWindowSizeClass
import com.ehviewer.core.util.isAtLeastQ
import com.ehviewer.core.util.isAtLeastR
import com.ehviewer.core.util.isAtLeastS
import com.ehviewer.core.util.withIOContext
import com.hippo.ehviewer.EhApplication.Companion.initialized
import com.hippo.ehviewer.Settings
import com.hippo.ehviewer.client.MyTagsStore
import com.hippo.ehviewer.client.data.ListUrlBuilder
import com.hippo.ehviewer.client.parser.GalleryDetailUrlParser
import com.hippo.ehviewer.client.parser.GalleryPageUrlParser
import com.hippo.ehviewer.collectAsState
import com.hippo.ehviewer.download.DownloadManager
import com.hippo.ehviewer.download.DownloadService
import com.hippo.ehviewer.download.GalleryUpdateTracker
import com.hippo.ehviewer.download.LocalGalleryScanner
import com.hippo.ehviewer.download.downloadLocation
import com.hippo.ehviewer.download.ensureValidDownloadLocation
import com.hippo.ehviewer.ui.destinations.DownloadScreenDestination
import com.hippo.ehviewer.ui.destinations.DownloadsScreenDestination
import com.hippo.ehviewer.ui.destinations.ExperimentalHotScreenDestination
import com.hippo.ehviewer.ui.destinations.ExperimentalMeScreenDestination
import com.hippo.ehviewer.ui.destinations.ExperimentalSearchScreenDestination
import com.hippo.ehviewer.ui.destinations.FavouritesScreenDestination
import com.hippo.ehviewer.ui.destinations.HistoryScreenDestination
import com.hippo.ehviewer.ui.destinations.HomePageScreenDestination
import com.hippo.ehviewer.ui.destinations.ProgressScreenDestination
import com.hippo.ehviewer.ui.destinations.ReaderScreenDestination
import com.hippo.ehviewer.ui.destinations.SettingsScreenDestination
import com.hippo.ehviewer.ui.destinations.SignInScreenDestination
import com.hippo.ehviewer.ui.destinations.SubscriptionScreenDestination
import com.hippo.ehviewer.ui.destinations.ToplistScreenDestination
import com.hippo.ehviewer.ui.destinations.WhatshotScreenDestination
import com.hippo.ehviewer.ui.experimental.ExperimentalNavEvents
import com.hippo.ehviewer.ui.experimental.ExperimentalSearchPrewarmer
import com.hippo.ehviewer.ui.experimental.shouldShowExperimentalBottomBar
import com.hippo.ehviewer.ui.screen.asDst
import com.hippo.ehviewer.ui.screen.asDstWith
import com.hippo.ehviewer.ui.screen.navWithUrl
import com.hippo.ehviewer.ui.settings.showNewVersion
import com.hippo.ehviewer.ui.theme.FestivalPixelSceneryBackground
import com.hippo.ehviewer.ui.theme.FestivalSkins
import com.hippo.ehviewer.ui.theme.LocalActiveFestival
import com.hippo.ehviewer.ui.theme.LocalFestivalUseDarkTheme
import com.hippo.ehviewer.ui.theme.celesteChristmasNavTopBorder
import com.hippo.ehviewer.ui.tools.DialogState
import com.hippo.ehviewer.ui.tools.awaitConfirmationOrCancel
import com.hippo.ehviewer.ui.tools.awaitInputText
import com.hippo.ehviewer.ui.updater.UpdateToastBanner
import com.hippo.ehviewer.updater.AppUpdater
import com.hippo.ehviewer.updater.EhRelease
import com.hippo.ehviewer.util.AppConfig
import com.hippo.ehviewer.util.addTextToClipboard
import com.hippo.ehviewer.util.calculateFraction
import com.hippo.ehviewer.util.displayString
import com.hippo.ehviewer.util.getParcelableExtraCompat
import com.hippo.ehviewer.util.getUrlFromClipboard
import com.hippo.ehviewer.util.sha1
import com.ramcosta.composedestinations.DestinationsNavHost
import com.ramcosta.composedestinations.spec.Direction
import com.ramcosta.composedestinations.utils.currentDestinationAsState
import com.ramcosta.composedestinations.utils.rememberDestinationsNavigator
import eu.kanade.tachiyomi.util.view.setSecureScreen
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import moe.tarsin.coroutines.runSuspendCatching
import splitties.systemservices.clipboardManager
import splitties.systemservices.connectivityManager

private val navItems = arrayOf<Triple<Direction, Int, ImageVector>>(
    Triple(HomePageScreenDestination, R.string.homepage, Icons.Default.Home),
    Triple(SubscriptionScreenDestination, R.string.subscription, EhIcons.Default.Subscriptions),
    Triple(WhatshotScreenDestination, R.string.whats_hot, Icons.Default.Whatshot),
    Triple(ToplistScreenDestination, R.string.toplist, Icons.Default.FormatListNumbered),
    Triple(FavouritesScreenDestination, R.string.favourite, Icons.Default.Favorite),
    Triple(HistoryScreenDestination, R.string.history, Icons.Default.History),
    Triple(DownloadsScreenDestination, R.string.downloads, Icons.Default.Download),
    Triple(SettingsScreenDestination, R.string.settings, Icons.Default.Settings),
)

class MainActivity : AppCompatActivity() {

    private var shareUrl: String? = null

    @Composable
    fun ProvideAssistContent(url: String) {
        val urlState by rememberUpdatedState(url)
        DisposableEffect(urlState) {
            shareUrl = urlState
            onDispose {
                shareUrl = null
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intentChannel.trySend(intent)
    }

    private val tipFlow = MutableSharedFlow<String>(extraBufferCapacity = 1)
    private val intentChannel = Channel<Intent>(capacity = 4, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    private val intentFlow = intentChannel.receiveAsFlow()

    @SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen().setKeepOnScreenCondition { !initialized }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // https://issuetracker.google.com/204791558
        // Fix system bars insets still exist in fullscreen mode on API < 30
        @Suppress("DEPRECATION")
        if (!isAtLeastR) {
            with(window.decorView) {
                systemUiVisibility = systemUiVisibility and View.SYSTEM_UI_FLAG_LAYOUT_STABLE.inv()
            }
        }
        setMD3Content {
            val configuration = LocalConfiguration.current
            val navDrawerState = rememberDrawerState(DrawerValue.Closed)
            val sideSheetState = rememberDrawerState2(DrawerValue.Closed)
            val snackbarState = remember { SnackbarHostState() }
            val scope = rememberCoroutineScope()
            val navController = rememberNavController()
            val navigator = navController.rememberDestinationsNavigator()
            fun closeDrawer(callback: () -> Unit = {}) = scope.launch {
                navDrawerState.close()
                callback()
            }

            suspend fun DialogState.checkDownloadLocation() {
                val valid = withIOContext { ensureValidDownloadLocation() }
                if (!valid) {
                    awaitConfirmationOrCancel(
                        confirmText = R.string.open_settings,
                        title = R.string.waring,
                        showCancelButton = false,
                    ) {
                        Text(
                            text = stringResource(id = R.string.invalid_download_location),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    navigator.navigate(DownloadScreenDestination)
                }
            }

            val hasNetwork = remember { connectivityManager.activeNetwork != null }
            val hasSignedInForMyTags by Settings.hasSignedIn.collectAsState()
            var pendingAutoUpdateRelease by remember { mutableStateOf<EhRelease?>(null) }
            val festivalPixelParticles by Settings.festivalPixelParticles.collectAsState()
            LaunchedEffect(hasSignedInForMyTags, hasNetwork) {
                if (hasSignedInForMyTags) {
                    withIOContext {
                        MyTagsStore.preloadOnStart(allowNetwork = hasNetwork)
                    }
                } else {
                    MyTagsStore.clear()
                }
            }
            if (!AppConfig.isBenchmark) {
                val noNetwork = stringResource(R.string.no_network)
                LaunchedEffect(Unit) {
                    runCatching { checkDownloadLocation() }
                    runCatching { checkAppLinkVerify() }
                    if (hasNetwork) {
                        // 启动自动检查更新静默执行：发现新版本弹右上角非打扰浮窗，网络失败不弹烦人报错
                        runSuspendCatching {
                            withIOContext {
                                AppUpdater.checkForUpdate()
                            }
                        }.onSuccess { release ->
                            if (release != null) {
                                pendingAutoUpdateRelease = release
                            }
                        }
                    } else {
                        snackbarState.showSnackbar(noNetwork)
                    }
                }
            }

            LaunchedEffect(Unit) {
                Settings.enabledSecurity.valueFlow().collect {
                    window.setSecureScreen(it)
                }
            }
            if (isAuthenticationSupported()) {
                SecurityScreen(onError = { moveTaskToBack(true) }, modifier = Modifier.zIndex(1f))
            }

            val cannotParse = stringResource(R.string.error_cannot_parse_the_url)
            LaunchedEffect(Unit) {
                intentFlow.collect { intent ->
                    when (intent.action) {
                        Intent.ACTION_VIEW -> with(navigator) {
                            val uri = intent.data ?: return@collect
                            when (uri.scheme) {
                                SCHEME_FILE -> navToReader(uri.path!!)
                                SCHEME_CONTENT -> navToReader(uri.toString())
                                else -> {
                                    val url = uri.toString()
                                    if (!navWithUrl(url)) {
                                        val new = awaitInputText(initial = url, title = cannotParse)
                                        addTextToClipboard(new)
                                    }
                                }
                            }
                        }
                        Intent.ACTION_SEND -> with(navigator) {
                            val type = intent.type
                            if ("text/plain" == type) {
                                val keyword = intent.getStringExtra(Intent.EXTRA_TEXT)
                                if (keyword != null && !navWithUrl(keyword)) {
                                    navigate(ListUrlBuilder(keyword = keyword).asDst())
                                }
                            } else if (type != null && type.startsWith("image/")) {
                                val uri = intent.getParcelableExtraCompat<Uri>(Intent.EXTRA_STREAM)
                                if (null != uri) {
                                    val hash = withIOContext { uri.toOkioPath().sha1() }
                                    navigate(
                                        ListUrlBuilder(
                                            mode = ListUrlBuilder.MODE_IMAGE_SEARCH,
                                            hash = hash,
                                        ).asDst(),
                                    )
                                }
                            }
                        }
                        DownloadService.ACTION_START_DOWNLOADSCENE -> {
                            val args = intent.getBundleExtra(DownloadService.ACTION_START_DOWNLOADSCENE_ARGS)!!
                            if (args.getString(DownloadService.KEY_ACTION) == DownloadService.ACTION_CLEAR_DOWNLOAD_SERVICE) {
                                DownloadService.clear()
                            }
                            navigator.navigate(DownloadsScreenDestination)
                        }
                    }
                }
            }

            LaunchedEffect(Unit) {
                tipFlow.collectLatest {
                    snackbarState.currentSnackbarData?.dismiss()
                    snackbarState.showSnackbar(message = it, withDismissAction = true)
                }
            }
            // 代码级强制自动关闭兜底：防止部分国产 ROM 或无障碍服务将普通提示条超时拉长为永久导致卡死
            val activeSnackbarData = snackbarState.currentSnackbarData
            LaunchedEffect(activeSnackbarData) {
                val data = activeSnackbarData ?: return@LaunchedEffect
                if (data.visuals.duration != SnackbarDuration.Indefinite) {
                    delay(4_500)
                    if (snackbarState.currentSnackbarData === data) {
                        data.dismiss()
                    }
                }
            }
            val warning = stringResource(R.string.metered_network_warning)
            val settings = stringResource(R.string.settings)
            val checkMeteredNetwork by Settings.meteredNetworkWarning.collectAsState()
            if (checkMeteredNetwork) {
                LaunchedEffect(Unit) {
                    if (connectivityManager.isActiveNetworkMetered) {
                        if (isAtLeastQ) {
                            val ret = snackbarState.showSnackbar(warning, settings, true)
                            if (ret == SnackbarResult.ActionPerformed) {
                                val panelIntent = Intent(android.provider.Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
                                startActivity(panelIntent)
                            }
                        } else {
                            snackbarState.showSnackbar(warning)
                        }
                    }
                }
            }
            val snackMessage = stringResource(R.string.clipboard_gallery_url_snack_message)
            val snackAction = stringResource(R.string.clipboard_gallery_url_snack_action)
            LifecycleResumeEffect(scope) {
                val job = scope.launch {
                    delay(300)
                    val text = clipboardManager.getUrlFromClipboard(applicationContext)
                    val hashCode = text?.hashCode() ?: 0
                    if (text != null && hashCode != 0 && Settings.clipboardTextHashCode != hashCode) {
                        val result1 = GalleryDetailUrlParser.parse(text, false)
                        var launch: (() -> Unit)? = null
                        if (result1 != null) {
                            launch = { navigator.navigate(result1.gid asDstWith result1.token) }
                        }
                        val result2 = GalleryPageUrlParser.parse(text, false)
                        if (result2 != null) {
                            launch = { navigator.navigate(ProgressScreenDestination(result2.gid, result2.pToken, result2.page)) }
                        }
                        launch?.let {
                            val ret = snackbarState.showSnackbar(snackMessage, snackAction, true)
                            if (ret == SnackbarResult.ActionPerformed) it()
                        }
                    }
                    Settings.clipboardTextHashCode = hashCode
                }
                onPauseOrDispose { job.cancel() }
            }
            val currentDestination by navController.currentDestinationAsState()
            val drawerHandle = remember { mutableStateListOf<Long>() }
            var snackbarFabPadding by remember { mutableStateOf(0.dp) }
            val drawerEnabled = drawerHandle.isNotEmpty()
            val density = LocalDensity.current
            val adaptiveInfo = currentWindowAdaptiveInfoV2()
            val needSignIn by Settings.needSignIn.collectAsState()
            val launchPage by Settings.launchPage.collectAsState()
            val experimentalNewUi by Settings.experimentalNewUi.collectAsState()
            val gallerySite by Settings.gallerySite.collectAsState()
            val nonHMode by Settings.nonHMode.collectAsState()
            val runningDownloads by DownloadManager.collectRunningCount()

            LaunchedEffect(experimentalNewUi, gallerySite, nonHMode) {
                if (experimentalNewUi) {
                    kotlinx.coroutines.delay(1500)
                    ExperimentalSearchPrewarmer.prewarm(applicationContext, gallerySite, nonHMode)
                }
            }
            val scanProgress by LocalGalleryScanner.scanProgress.collectAsState()
            val updateProgress by GalleryUpdateTracker.progress.collectAsState()
            // 使用 rememberSaveable 记录已消费事件号，避免配置变化或重建 Activity 时重弹历史提示
            var lastHandledScanEventId by rememberSaveable { mutableIntStateOf(scanProgress.completedEventId) }
            var lastHandledUpdateEventId by rememberSaveable { mutableIntStateOf(updateProgress.finishedEventId) }
            LaunchedEffect(scanProgress.completedEventId) {
                val eventId = scanProgress.completedEventId
                if (eventId <= lastHandledScanEventId) return@LaunchedEffect
                lastHandledScanEventId = eventId
                val res = scanProgress.lastResult ?: return@LaunchedEffect
                if (scanProgress.lastRunUserInitiated || res.imported > 0 || res.metadataUpdated > 0) {
                    snackbarState.showSnackbar(
                        getString(
                            R.string.download_scan_complete_summary,
                            res.scannedDirectories,
                            res.imported,
                            res.metadataUpdated,
                        ),
                    )
                }
            }
            LaunchedEffect(updateProgress.finishedEventId) {
                val eventId = updateProgress.finishedEventId
                if (eventId <= lastHandledUpdateEventId) return@LaunchedEffect
                lastHandledUpdateEventId = eventId
                val error = updateProgress.errorMessage
                val msg = if (error != null) {
                    getString(R.string.download_update_failed, error)
                } else if (updateProgress.remainingCount == 0) {
                    getString(R.string.download_update_all_reused, updateProgress.reusedCount)
                } else {
                    getString(R.string.download_update_started, updateProgress.reusedCount, updateProgress.remainingCount)
                }
                snackbarState.showSnackbar(msg)
            }
            val experimentalTopRoutes = remember {
                setOf(
                    HomePageScreenDestination.route,
                    ExperimentalHotScreenDestination.route,
                    WhatshotScreenDestination.route,
                    ToplistScreenDestination.route,
                    SubscriptionScreenDestination.route,
                    ExperimentalSearchScreenDestination.route,
                    DownloadsScreenDestination.route,
                    ExperimentalMeScreenDestination.route,
                )
            }
            val showBottomBar = shouldShowExperimentalBottomBar(
                enabled = experimentalNewUi,
                currentRoute = currentDestination?.route,
                topLevelRoutes = experimentalTopRoutes,
            )
            val isInReader = currentDestination?.route == ReaderScreenDestination.route
            val activeFestival = LocalActiveFestival.current
            val isFestivalDark = LocalFestivalUseDarkTheme.current
            // 当启用深色夜空类节日皮肤（如 12 月《蔚蓝》暖极光圣诞）且不在阅读器时，同步把状态栏/导航栏图标切为浅色
            LaunchedEffect(activeFestival, isInReader, isFestivalDark) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                val useLightIcons = !isInReader && (
                    isFestivalDark ||
                        (activeFestival != null && FestivalSkins.specOf(activeFestival).forcesDarkChrome)
                    )
                if (!isInReader) {
                    controller.isAppearanceLightStatusBars = !useLightIcons
                    controller.isAppearanceLightNavigationBars = !useLightIcons
                }
            }
            CompositionLocalProvider(
                LocalNavDrawerState provides navDrawerState,
                LocalSideSheetState provides sideSheetState,
                LocalDrawerHandle provides drawerHandle,
                LocalSnackBarHostState provides snackbarState,
                LocalSnackBarFabPadding provides animateDpAsState(snackbarFabPadding, label = "SnackbarFabPadding"),
                LocalWindowSizeClass provides adaptiveInfo.windowSizeClass,
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // 非阅读器全屏最底层《蔚蓝》纯血 90×160 原生像素活景背景（进阅读器自动隐身停帧）
                    FestivalPixelSceneryBackground(
                        festival = activeFestival,
                        visible = !isInReader,
                        animated = festivalPixelParticles,
                        modifier = Modifier.matchParentSize(),
                    )
                    Scaffold(
                    bottomBar = {
                        if (showBottomBar) {
                            val currentRoute = currentDestination?.route
                            NavigationBar(
                                modifier = Modifier.celesteChristmasNavTopBorder(activeFestival),
                            ) {
                                val tabs = listOf(
                                    Triple(HomePageScreenDestination, R.string.nav_tab_home, Icons.Default.Home),
                                    Triple(ExperimentalHotScreenDestination, R.string.nav_tab_hot, Icons.Default.Whatshot),
                                    Triple(ExperimentalSearchScreenDestination, R.string.nav_tab_search, Icons.Default.Search),
                                    Triple(DownloadsScreenDestination, R.string.nav_tab_downloads, Icons.Default.Download),
                                    Triple(ExperimentalMeScreenDestination, R.string.nav_tab_me, Icons.Default.Person),
                                )
                                tabs.forEach { (direction, titleRes, icon) ->
                                    val isHotSelected = direction == ExperimentalHotScreenDestination &&
                                        currentRoute in setOf(
                                            ExperimentalHotScreenDestination.route,
                                            WhatshotScreenDestination.route,
                                            ToplistScreenDestination.route,
                                            SubscriptionScreenDestination.route,
                                        )
                                    val selected = isHotSelected || currentRoute == direction.route
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = {
                                            if (selected && direction == ExperimentalSearchScreenDestination) {
                                                ExperimentalNavEvents.notifySearchReselected()
                                            } else {
                                                navController.navigate(direction.route) {
                                                    popUpTo(navController.graph.findStartDestination().id) {
                                                        saveState = true
                                                    }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            }
                                        },
                                        icon = {
                                            if (direction == DownloadsScreenDestination && runningDownloads > 0) {
                                                BadgedBox(
                                                    badge = {
                                                        Badge { Text(text = runningDownloads.toString()) }
                                                    },
                                                ) {
                                                    Icon(imageVector = icon, contentDescription = null)
                                                }
                                            } else {
                                                Icon(imageVector = icon, contentDescription = null)
                                            }
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(id = titleRes),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    },
                    snackbarHost = {
                        SnackbarHost(
                            hostState = snackbarState,
                            modifier = Modifier.onGloballyPositioned {
                                with(density) {
                                    snackbarFabPadding = it.size.height.toDp()
                                }
                            },
                        ) { data ->
                            val dismissState = rememberSwipeToDismissBoxState()
                            SwipeToDismissBox(
                                state = dismissState,
                                onDismiss = { data.dismiss() },
                                backgroundContent = {},
                            ) {
                                Snackbar(snackbarData = data)
                            }
                        }
                    },
                ) { scaffoldPadding ->
                    var minOffset by remember {
                        mutableFloatStateOf(-with(density) { DrawerDefaults.MaximumDrawerWidth.toPx() })
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = if (showBottomBar) scaffoldPadding.calculateBottomPadding() else 0.dp),
                    ) {
                        ModalNavigationDrawer(
                            drawerContent = {
                                ModalDrawerSheet(
                                    drawerState = navDrawerState,
                                    modifier = Modifier.widthIn(max = (configuration.screenWidthDp - 56).dp)
                                        .onSizeChanged { minOffset = -it.width.toFloat() },
                                    windowInsets = WindowInsets.systemBars.only(WindowInsetsSides.Start),
                                ) {
                                    val scrollState = rememberScrollState()
                                    Column(
                                        modifier = Modifier.verticalScroll(scrollState)
                                            .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Bottom)),
                                    ) {
                                        Image(
                                            painter = painterResource(id = com.hippo.ehviewer.R.drawable.sadpanda_low_poly),
                                            contentDescription = null,
                                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                            contentScale = ContentScale.FillWidth,
                                        )
                                        navItems.forEach { (direction, stringId, icon) ->
                                            NavigationDrawerItem(
                                                label = {
                                                    Text(text = stringResource(id = stringId))
                                                },
                                                selected = currentDestination === direction,
                                                onClick = {
                                                    navigator.navigate(direction)
                                                    closeDrawer()
                                                },
                                                modifier = Modifier.padding(horizontal = 12.dp),
                                                icon = {
                                                    Icon(imageVector = icon, contentDescription = null)
                                                },
                                            )
                                        }
                                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                                        NavigationDrawerItem(
                                            label = {
                                                Text(text = stringResource(id = R.string.pref_experimental_new_ui))
                                            },
                                            selected = experimentalNewUi,
                                            onClick = {
                                                val nextEnabled = !experimentalNewUi
                                                Settings.experimentalNewUi.value = nextEnabled
                                                closeDrawer()
                                                if (!nextEnabled && currentDestination?.route in experimentalTopRoutes) {
                                                    navigator.navigate(HomePageScreenDestination) {
                                                        popUpTo(NavGraphs.root) { inclusive = true }
                                                        launchSingleTop = true
                                                    }
                                                }
                                            },
                                            modifier = Modifier.padding(horizontal = 12.dp),
                                            icon = {
                                                Icon(imageVector = Icons.Default.Style, contentDescription = null)
                                            },
                                            badge = {
                                                Switch(
                                                    checked = experimentalNewUi,
                                                    onCheckedChange = null,
                                                )
                                            },
                                        )
                                    }
                                }
                            },
                            drawerState = navDrawerState,
                            gesturesEnabled = (!experimentalNewUi && drawerEnabled && sideSheetState.isClosed) || navDrawerState.isOpen,
                        ) {
                            val radius by remember {
                                snapshotFlow {
                                    val step = calculateFraction(minOffset, 0f, navDrawerState.currentOffset)
                                    with(density) { lerp(0, 10, step).dp.toPx() }
                                }
                            }.collectAsState(0f)
                            MutableSideSheet(
                                drawerState = sideSheetState,
                                modifier = Modifier.graphicsLayer {
                                    if (radius != 0f) {
                                        renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
                                        shape = RectangleShape
                                        clip = true
                                    }
                                },
                                enabled = drawerEnabled,
                            ) {
                                SharedTransitionLayout {
                                    CompositionLocalProvider(LocalSharedTransitionScope provides this) {
                                        val start = when {
                                            needSignIn -> SignInScreenDestination
                                            hasNetwork -> navItems[launchPage].first
                                            else -> DownloadsScreenDestination
                                        }
                                        DestinationsNavHost(
                                            navGraph = NavGraphs.root,
                                            start = start,
                                            defaultTransitions = rememberEhNavAnim(),
                                            navController = navController,
                                        )
                                    }
                                }
                            }
                        }
                        // 启动发现新版本时的右上角非打扰横向圆角浮窗（可划掉 / 5.5 秒自动消失 / 点击查看详情）
                        UpdateToastBanner(
                            release = pendingAutoUpdateRelease.takeUnless { isInReader },
                            onClick = { release ->
                                pendingAutoUpdateRelease = null
                                scope.launch {
                                    runSuspendCatching {
                                        showNewVersion(release)
                                    }.onFailure {
                                        snackbarState.currentSnackbarData?.dismiss()
                                        snackbarState.showSnackbar(
                                            message = getString(R.string.update_failed, it.displayString()),
                                            withDismissAction = true,
                                        )
                                    }
                                }
                            },
                            onDismiss = { pendingAutoUpdateRelease = null },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .statusBarsPadding()
                                .padding(top = 10.dp, end = 12.dp)
                                .zIndex(12f),
                        )
                        // 非下载页、非阅读器画面时的全局扫描进度悬浮条（下载页内改为列表头部内嵌卡片，避免遮挡顶部搜索栏）
                        AnimatedVisibility(
                            visible = scanProgress.running &&
                                scanProgress.lastRunUserInitiated &&
                                currentDestination?.route != ReaderScreenDestination.route &&
                                currentDestination?.route != DownloadsScreenDestination.route,
                            enter = fadeIn() + slideInVertically { -it },
                            exit = fadeOut() + slideOutVertically { -it },
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .statusBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .zIndex(10f),
                        ) {
                            ElevatedCard(
                                modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                    val statusText = when (scanProgress.stage) {
                                        LocalGalleryScanner.ScanStage.FETCHING_METADATA -> stringResource(
                                            R.string.download_scan_progress_metadata,
                                            scanProgress.scanned,
                                            scanProgress.total,
                                        )
                                        else -> stringResource(
                                            R.string.download_scan_progress_scanning,
                                            scanProgress.scanned,
                                            scanProgress.total,
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                        )
                                        Text(
                                            text = statusText,
                                            modifier = Modifier.weight(1f),
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        TextButton(onClick = LocalGalleryScanner::cancelScan) {
                                            Text(text = stringResource(id = R.string.action_cancel))
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    if (scanProgress.total > 0) {
                                        LinearProgressIndicator(
                                            progress = { (scanProgress.scanned.toFloat() / scanProgress.total).coerceIn(0f, 1f) },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    } else {
                                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                    }
                                }
                            }
                        }
                    }
                }
                }
            }
        }

        if (savedInstanceState == null) {
            if (intent.action != Intent.ACTION_MAIN) {
                onNewIntent(intent)
            }
        }
    }

    private suspend fun DialogState.checkAppLinkVerify() {
        if (isAtLeastS && !Settings.appLinkVerifyTip) {
            val manager = getSystemService(DomainVerificationManager::class.java)
            val packageName = packageName
            val userState = manager.getDomainVerificationUserState(packageName) ?: return
            val hasUnverified = userState.hostToStateMap.values.any { it == DOMAIN_STATE_NONE }
            if (hasUnverified) {
                var checked by mutableStateOf(false)
                awaitConfirmationOrCancel(
                    confirmText = R.string.open_settings,
                    title = R.string.app_link_not_verified_title,
                    onCancelButtonClick = {
                        if (checked) Settings.appLinkVerifyTip = true
                    },
                ) {
                    Column {
                        Text(
                            text = stringResource(id = R.string.app_link_not_verified_message),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        LabeledCheckbox(
                            modifier = Modifier.fillMaxWidth(),
                            checked = checked,
                            onCheckedChange = { checked = it },
                            label = stringResource(id = R.string.dont_show_again),
                            indication = null,
                        )
                    }
                }
                if (checked) {
                    Settings.appLinkVerifyTip = true
                }
                try {
                    val intent = Intent(
                        android.provider.Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS,
                        "package:$packageName".toUri(),
                    )
                    startActivity(intent)
                } catch (_: Throwable) {
                    val intent = Intent(
                        android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        "package:$packageName".toUri(),
                    )
                    startActivity(intent)
                }
            }
        }
    }

    fun showTip(message: String, useToast: Boolean = false) {
        if (useToast || !tipFlow.tryEmit(message)) {
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onProvideAssistContent(outContent: AssistContent?) {
        super.onProvideAssistContent(outContent)
        shareUrl?.let { outContent?.webUri = it.toUri() }
    }
}

val LocalNavDrawerState = compositionLocalOf<DrawerState> { error("CompositionLocal LocalNavDrawerState not present!") }

val LocalDrawerHandle = compositionLocalOf<SnapshotStateList<Long>> { error("CompositionLocal LocalDrawerHandle not present!") }
val LocalSnackBarHostState = compositionLocalOf<SnackbarHostState> { error("CompositionLocal LocalSnackBarHostState not present!") }
val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope> { error("CompositionLocal LocalSharedTransitionScope not present!") }

@Composable
fun DrawerHandle(enabled: Boolean) {
    if (enabled) {
        val current = currentCompositeKeyHashCode
        val handle = LocalDrawerHandle.current
        DisposableEffect(current) {
            handle.add(current)
            onDispose {
                handle.remove(current)
            }
        }
    }
}
