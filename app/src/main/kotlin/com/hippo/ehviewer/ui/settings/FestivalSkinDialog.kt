package com.hippo.ehviewer.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ehviewer.core.i18n.R
import com.hippo.ehviewer.ui.theme.FESTIVAL_SKIN_MODE_AUTO
import com.hippo.ehviewer.ui.theme.FESTIVAL_SKIN_MODE_OFF
import com.hippo.ehviewer.ui.theme.FestivalCalendar
import com.hippo.ehviewer.ui.theme.FestivalPixelIcon
import com.hippo.ehviewer.ui.theme.FestivalSkins

/**
 * 节日像素风皮肤可视化选择弹窗：
 * - 顶部支持一键选择「自动跟随节日（整个 12 月自动启用圣诞活景）」或「关闭」；
 * - 下方仅展示已完成原生 90×160《蔚蓝》活景打磨的精品皮肤，做到做一个放一个。
 */
@Composable
fun FestivalSkinPickerDialog(
    currentMode: String,
    onSelectMode: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val autoDetected = remember { FestivalCalendar.detectFestival() }
    val allSpecs = remember { FestivalSkins.allSpecs() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(id = R.string.settings_eh_festival_skin),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = currentMode.equals(FESTIVAL_SKIN_MODE_AUTO, ignoreCase = true) || currentMode.isBlank(),
                        onClick = {
                            onSelectMode(FESTIVAL_SKIN_MODE_AUTO)
                            onDismiss()
                        },
                        label = { Text(text = stringResource(id = R.string.festival_skin_mode_auto)) },
                        modifier = Modifier.weight(1f),
                    )
                    FilterChip(
                        selected = currentMode.equals(FESTIVAL_SKIN_MODE_OFF, ignoreCase = true),
                        onClick = {
                            onSelectMode(FESTIVAL_SKIN_MODE_OFF)
                            onDismiss()
                        },
                        label = { Text(text = stringResource(id = R.string.festival_skin_mode_off)) },
                        modifier = Modifier.weight(1f),
                    )
                }

                val autoHint = if (autoDetected != null) {
                    val name = stringResource(id = FestivalSkins.specOf(autoDetected).nameRes)
                    stringResource(id = R.string.festival_skin_auto_today_active, name)
                } else {
                    stringResource(id = R.string.festival_skin_auto_today_none)
                }
                Text(
                    text = autoHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(modifier = Modifier.height(2.dp))

                allSpecs.forEach { spec ->
                    val selected = currentMode.equals(spec.id.key, ignoreCase = true)
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) spec.accentColor else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(4.dp))
                            .clickable {
                                onSelectMode(spec.id.key)
                                onDismiss()
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FestivalPixelIcon(festival = spec.id, size = 24.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(id = spec.nameRes),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = stringResource(id = spec.subtitleRes),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .background(spec.accentColor, RoundedCornerShape(2.dp)),
                                )
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .background(spec.secondaryAccent, RoundedCornerShape(2.dp)),
                                )
                            }
                            if (selected) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(id = android.R.string.ok))
            }
        },
    )
}
