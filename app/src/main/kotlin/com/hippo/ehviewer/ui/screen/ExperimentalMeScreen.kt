package com.hippo.ehviewer.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Adb
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.cachedIn
import androidx.paging.compose.collectAsLazyPagingItems
import arrow.core.Either
import coil3.compose.AsyncImage
import com.ehviewer.core.i18n.R
import com.ehviewer.core.model.BaseGalleryInfo
import com.ehviewer.core.ui.icons.EhIcons
import com.ehviewer.core.ui.icons.filled.SadPanda
import com.ehviewer.core.ui.util.rememberInVM
import com.ehviewer.core.util.launch
import com.ehviewer.core.util.launchIO
import com.ehviewer.core.util.withIOContext
import com.hippo.ehviewer.EhDB
import com.hippo.ehviewer.Settings
import com.hippo.ehviewer.asMutableState
import com.hippo.ehviewer.client.EhUtils
import com.hippo.ehviewer.collectAsState
import com.hippo.ehviewer.download.DownloadManager
import com.hippo.ehviewer.ui.NavGraphs
import com.hippo.ehviewer.ui.Screen
import com.hippo.ehviewer.ui.destinations.HistoryScreenDestination
import com.hippo.ehviewer.ui.destinations.HomePageScreenDestination
import com.hippo.ehviewer.ui.main.AvatarIcon
import com.hippo.ehviewer.ui.main.FundsItem
import com.hippo.ehviewer.ui.main.imageLimitFlow
import com.hippo.ehviewer.ui.main.invalidateImageLimits
import com.hippo.ehviewer.ui.main.refreshImageLimits
import com.hippo.ehviewer.ui.main.requestOf
import com.hippo.ehviewer.ui.main.resetImageLimitsAndRefresh
import com.hippo.ehviewer.ui.navToReader
import com.hippo.ehviewer.ui.settings.AboutSettingsContent
import com.hippo.ehviewer.ui.settings.AdvancedSettingsContent
import com.hippo.ehviewer.ui.theme.FestivalPixelBadge
import com.hippo.ehviewer.ui.theme.LocalActiveFestival
import com.hippo.ehviewer.ui.settings.DownloadSettingsContent
import com.hippo.ehviewer.ui.settings.EhSettingsContent
import com.hippo.ehviewer.ui.settings.PrivacySettingsContent
import com.hippo.ehviewer.ui.tools.awaitConfirmationOrCancel
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.annotation.RootGraph
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import moe.tarsin.coroutines.runSwallowingWithUI
import moe.tarsin.navigate

private data class ContinueReadingItem(
    val galleryInfo: BaseGalleryInfo,
    val pageIndex: Int,
    val totalPages: Int,
)

/**
 * 实验性新版「我的」页面：账号/站点切换 + 按历史记录实时同步的继续阅读书架 + 常用显示直通开关 + 内嵌可展开设置 + 随时切回经典界面。
 */
@Destination<RootGraph>
@Composable
fun AnimatedVisibilityScope.ExperimentalMeScreen(
    navigator: DestinationsNavigator,
) = Screen(navigator) {
    val displayName by Settings.displayName.collectAsState()
    val hasSignedIn by Settings.hasSignedIn.collectAsState()
    var gallerySite by Settings.gallerySite.asMutableState()
    var listMode by Settings.listMode.asMutableState()
    var thumbColumns by Settings.thumbColumns.asMutableState()
    var experimentalNewUi by Settings.experimentalNewUi.asMutableState()

    val historyPagingItems = rememberInVM {
        Pager(
            config = PagingConfig(
                pageSize = 12,
                initialLoadSize = 12,
                enablePlaceholders = false,
            ),
        ) {
            EhDB.historyLazyList
        }.flow.cachedIn(viewModelScope)
    }.collectAsLazyPagingItems()

    // 页面回到前台时刷新进度，确保阅读器翻页返回后书架进度条立即同步
    var resumeTick by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                resumeTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val historySnapshot = historyPagingItems.itemSnapshotList.items
    val recentReading by produceState<List<ContinueReadingItem>>(emptyList(), historySnapshot, resumeTick) {
        value = withIOContext {
            historySnapshot.take(10).map { info ->
                val page = EhDB.getReadProgress(info.gid).coerceAtLeast(0)
                val totalPages = info.pages.takeIf { it > 0 }
                    ?: DownloadManager.getDownloadInfo(info.gid)?.pages
                    ?: 1
                ContinueReadingItem(
                    galleryInfo = info,
                    pageIndex = page,
                    totalPages = totalPages.coerceAtLeast(1),
                )
            }
        }
    }

    val limitResult by imageLimitFlow.collectAsState()
    LaunchedEffect(hasSignedIn, resumeTick) {
        if (hasSignedIn) {
            refreshImageLimits()
        } else {
            invalidateImageLimits()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val activeFestival = LocalActiveFestival.current
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.nav_tab_me),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            activeFestival?.let { festival ->
                FestivalPixelBadge(festival = festival)
            }
        }

        // 账号 + 站点切换卡 + My Home 图片配额与 GP/Credits 仪表盘
        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AvatarIcon()
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayName ?: stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = when {
                                !hasSignedIn -> stringResource(R.string.guest_mode)
                                gallerySite == 1 -> "ExHentai"
                                else -> "E-Hentai"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (hasSignedIn) {
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.width(104.dp)) {
                            SegmentedButton(
                                selected = gallerySite == 0,
                                onClick = { gallerySite = 0 },
                                shape = SegmentedButtonDefaults.itemShape(0, 2),
                                modifier = Modifier.weight(1f),
                                icon = {},
                                label = { Text(text = "E", maxLines = 1, softWrap = false) },
                            )
                            SegmentedButton(
                                selected = gallerySite == 1,
                                onClick = { gallerySite = 1 },
                                shape = SegmentedButtonDefaults.itemShape(1, 2),
                                modifier = Modifier.weight(1f),
                                icon = {},
                                label = { Text(text = "EX", maxLines = 1, softWrap = false) },
                            )
                        }
                    }
                }
                if (hasSignedIn) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                    limitResult.fold(
                        ifEmpty = {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                )
                                Text(
                                    text = stringResource(R.string.please_wait),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        ifSome = { current ->
                            when (current) {
                                is Either.Left -> {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = current.value,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        TextButton(onClick = { launchIO { refreshImageLimits() } }) {
                                            Text(text = stringResource(R.string.search_rec_retry))
                                        }
                                    }
                                }
                                is Either.Right -> {
                                    val (limits, funds) = current.value
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = stringResource(R.string.image_limits),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                val limitText = when (limits.maximum) {
                                                    -1 -> stringResource(R.string.image_limits_restricted)
                                                    0 -> stringResource(R.string.image_limits_normal)
                                                    else -> "${limits.current} / ${limits.maximum}"
                                                }
                                                Text(
                                                    text = limitText,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                            }
                                            IconButton(
                                                onClick = { launchIO { refreshImageLimits() } },
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Refresh,
                                                    contentDescription = stringResource(R.string.refresh),
                                                    modifier = Modifier.size(18.dp),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                        if (limits.maximum > 0) {
                                            val ratio = (limits.current.toFloat() / limits.maximum).coerceIn(0f, 1f)
                                            val animatedProgress by animateFloatAsState(targetValue = ratio)
                                            LinearProgressIndicator(
                                                progress = { animatedProgress },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(6.dp)
                                                    .clip(RoundedCornerShape(3.dp)),
                                                color = if (ratio >= 0.8f) {
                                                    MaterialTheme.colorScheme.error
                                                } else {
                                                    MaterialTheme.colorScheme.primary
                                                },
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                FundsItem(type = "GP", amount = funds.gp)
                                                FundsItem(type = "C", amount = funds.credit)
                                            }
                                            if (limits.resetCost > 0) {
                                                FilledTonalButton(
                                                    onClick = {
                                                        launch {
                                                            awaitConfirmationOrCancel(
                                                                confirmText = R.string.reset,
                                                                title = R.string.image_limits,
                                                            ) {
                                                                Text(text = stringResource(R.string.me_reset_limits_confirm, limits.resetCost))
                                                            }
                                                            launchIO {
                                                                runSwallowingWithUI {
                                                                    resetImageLimitsAndRefresh()
                                                                }
                                                            }
                                                        }
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.RestartAlt,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = stringResource(R.string.reset_cost, limits.resetCost),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        maxLines = 1,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        },
                    )
                }
            }
        }

        // 继续阅读横向书架（严格按历史记录时间倒序实时同步，保留唯一的历史记录入口）
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.me_continue_reading),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { navigate(HistoryScreenDestination) }) {
                Text(text = stringResource(R.string.history))
            }
        }
        if (recentReading.isNotEmpty()) {
            val shelfListState = rememberLazyListState()
            val edgeFadeColor = MaterialTheme.colorScheme.background
            Box(modifier = Modifier.fillMaxWidth()) {
                LazyRow(
                    state = shelfListState,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(end = 12.dp),
                ) {
                    items(recentReading, key = { it.galleryInfo.gid }) { item ->
                        val info = item.galleryInfo
                        Column(
                            modifier = Modifier
                                .width(92.dp)
                                .clickable { navToReader(info, item.pageIndex) },
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(0.68f)
                                    .clip(RoundedCornerShape(12.dp)),
                            ) {
                                AsyncImage(
                                    model = requestOf(info),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                if (item.pageIndex > 0) {
                                    LinearProgressIndicator(
                                        progress = { ((item.pageIndex + 1).toFloat() / item.totalPages).coerceIn(0f, 1f) },
                                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(3.dp),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = remember(info) { EhUtils.getSuitableTitle(info) },
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 2.dp),
                            )
                        }
                    }
                }
                if (shelfListState.canScrollForward) {
                    Box(modifier = Modifier.matchParentSize()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .fillMaxHeight()
                                .width(24.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(Color.Transparent, edgeFadeColor),
                                    ),
                                ),
                        )
                    }
                }
            }
        }

        // 显示设置直通卡
        Text(
            text = stringResource(R.string.me_display_settings),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.settings_eh_list_mode),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.width(164.dp)) {
                        SegmentedButton(
                            selected = listMode == 0,
                            onClick = { listMode = 0 },
                            shape = SegmentedButtonDefaults.itemShape(0, 2),
                            modifier = Modifier.weight(1f),
                            icon = {},
                            label = {
                                Text(
                                    text = stringResource(R.string.settings_eh_list_mode_detail),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            },
                        )
                        SegmentedButton(
                            selected = listMode != 0,
                            onClick = { listMode = 1 },
                            shape = SegmentedButtonDefaults.itemShape(1, 2),
                            modifier = Modifier.weight(1f),
                            icon = {},
                            label = {
                                Text(
                                    text = stringResource(R.string.settings_eh_list_mode_thumb),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.settings_eh_thumb_columns),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.width(164.dp)) {
                        listOf(2, 3, 4).forEachIndexed { idx, col ->
                            SegmentedButton(
                                selected = thumbColumns == col,
                                onClick = { thumbColumns = col },
                                shape = SegmentedButtonDefaults.itemShape(idx, 3),
                                modifier = Modifier.weight(1f),
                                icon = {},
                                label = { Text(text = col.toString(), maxLines = 1, softWrap = false) },
                            )
                        }
                    }
                }
            }
        }

        // 内嵌可展开设置区（自由多开，点击单项直接向下展开对应子选项）
        var expandEh by rememberSaveable { mutableStateOf(false) }
        var expandDownload by rememberSaveable { mutableStateOf(false) }
        var expandPrivacy by rememberSaveable { mutableStateOf(false) }
        var expandAdvanced by rememberSaveable { mutableStateOf(false) }
        var expandAbout by rememberSaveable { mutableStateOf(false) }

        Text(
            text = stringResource(R.string.settings),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column {
                ExpandableSettingsSection(
                    icon = EhIcons.Default.SadPanda,
                    title = stringResource(R.string.settings_eh),
                    expanded = expandEh,
                    onToggle = { expandEh = !expandEh },
                ) {
                    EhSettingsContent()
                }
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                ExpandableSettingsSection(
                    icon = Icons.Default.Download,
                    title = stringResource(R.string.settings_download),
                    expanded = expandDownload,
                    onToggle = { expandDownload = !expandDownload },
                ) {
                    DownloadSettingsContent()
                }
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                ExpandableSettingsSection(
                    icon = Icons.Default.Security,
                    title = stringResource(R.string.settings_privacy),
                    expanded = expandPrivacy,
                    onToggle = { expandPrivacy = !expandPrivacy },
                ) {
                    PrivacySettingsContent()
                }
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                ExpandableSettingsSection(
                    icon = Icons.Default.Adb,
                    title = stringResource(R.string.settings_advanced),
                    expanded = expandAdvanced,
                    onToggle = { expandAdvanced = !expandAdvanced },
                ) {
                    AdvancedSettingsContent()
                }
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                ExpandableSettingsSection(
                    icon = Icons.Default.Info,
                    title = stringResource(R.string.settings_about),
                    expanded = expandAbout,
                    onToggle = { expandAbout = !expandAbout },
                ) {
                    AboutSettingsContent()
                }
            }
        }

        // 一键切回经典界面
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        experimentalNewUi = false
                        navigator.navigate(HomePageScreenDestination) {
                            popUpTo(NavGraphs.root) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Default.Style,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.pref_experimental_new_ui),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = stringResource(R.string.experimental_switch_back_classic),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = experimentalNewUi,
                    onCheckedChange = { enabled ->
                        experimentalNewUi = enabled
                        if (!enabled) {
                            navigator.navigate(HomePageScreenDestination) {
                                popUpTo(NavGraphs.root) { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    },
                )
            }
        }

        // 预留底栏安全间距，保证最底部设置展开后也能完整滚出
        Spacer(modifier = Modifier.navigationBarsPadding().height(84.dp))
    }
}

@Composable
private fun ExpandableSettingsSection(
    icon: ImageVector,
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (expanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (expanded) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(),
            exit = shrinkVertically(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
            ) {
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                content()
            }
        }
    }
}
