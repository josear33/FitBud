@file:Suppress("MagicNumber", "TooManyFunctions")

package com.fitbud.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitbud.core.domain.courses.MachineCourse
import com.fitbud.core.domain.programs.SavedWorkoutPlan
import com.fitbud.core.domain.programs.WorkoutPlanActivity
import com.fitbud.core.ui.components.MeridianCellGrid3
import com.fitbud.core.ui.components.MeridianFieldModule
import com.fitbud.core.ui.components.MeridianHatchedGauge
import com.fitbud.core.ui.components.MeridianKeycapButton
import com.fitbud.core.ui.components.MeridianKeycapStyle
import com.fitbud.core.ui.components.MeridianMetricCell
import com.fitbud.core.ui.components.MeridianModuleConfig
import com.fitbud.core.ui.components.MeridianStampBadge
import com.fitbud.core.ui.components.MeridianStampStyle
import com.fitbud.core.ui.components.MeridianViewfinderBox
import com.fitbud.core.ui.icons.FitBudIcons
import com.fitbud.core.ui.theme.DisplayFontFamily
import com.fitbud.core.ui.theme.FitBudDimens
import com.fitbud.core.ui.theme.FitBudThemeTokens
import com.fitbud.core.ui.theme.MonoFontFamily
import com.fitbud.feature.devicediscovery.DeviceDiscoveryUiState

private data class PatchbayPodSpec(
    val slotCode: String,
    val deviceName: String,
    val statusLine: String,
    val ledColor: Color,
    val statusColor: Color,
)

private data class CartridgeBodySpec(
    val plan: SavedWorkoutPlan,
    val isRowingDominant: Boolean,
    val isMixed: Boolean,
    val strengthRatio: Float,
    val exerciseNamesById: Map<String, String>,
)

private data class CartridgeActions(
    val onStart: () -> Unit,
    val onEdit: () -> Unit,
    val onDelete: () -> Unit,
)

@Composable
private fun resolvePatchbayPods(deviceState: DeviceDiscoveryUiState): Pair<PatchbayPodSpec, PatchbayPodSpec> =
    buildMachinePod(deviceState) to buildWatchPod(deviceState)

@Composable
private fun buildMachinePod(deviceState: DeviceDiscoveryUiState): PatchbayPodSpec {
    val ext = FitBudThemeTokens.extended
    val machine = deviceState.discoveredDevices.firstOrNull { it.deviceId == deviceState.connectedMachineId }
    val statusLine =
        machine?.batteryPercent?.let { "BAT $it% · LISTO" }
            ?: if (machine != null) "CONECTADO · LISTO" else "TOCAR PARA VINCULAR"
    return PatchbayPodSpec(
        slotCode = "MÁQUINA",
        deviceName = machine?.displayName ?: "ProForm Sport RL",
        statusLine = statusLine,
        ledColor = if (machine != null) ext.electricLichen else Color(0xFF5D756C),
        statusColor = if (machine != null) ext.electricLichen else Color(0xFF9BB0A8),
    )
}

@Composable
private fun buildWatchPod(deviceState: DeviceDiscoveryUiState): PatchbayPodSpec {
    val ext = FitBudThemeTokens.extended
    val watch = deviceState.discoveredDevices.firstOrNull { it.deviceId == deviceState.connectedWearableId }
    val metrics = deviceState.healthMetrics
    val liveBpm = metrics.liveWatchHeartRateBpm ?: metrics.latestHeartRateBpm
    val hasWatch = watch != null || metrics.connectedWatchName != null
    val statusLine =
        when {
            liveBpm != null -> "♥ $liveBpm PPM · VIVO"
            hasWatch -> "VINCULADO · LISTO"
            else -> "SIN PULSÓMETRO"
        }
    return PatchbayPodSpec(
        slotCode = "RELOJ",
        deviceName = watch?.displayName ?: metrics.connectedWatchName ?: "Pixel Watch",
        statusLine = statusLine,
        ledColor = if (hasWatch) ext.signalPersimmon else Color(0xFF5D756C),
        statusColor = if (hasWatch) Color(0xFFFF8C66) else Color(0xFF9BB0A8),
    )
}

/**
 * Deep-Pine BLE Hardware Patchbay Console (`02 · ENTRENAR`, `UI-0007` §4.4).
 */
@Composable
fun MeridianBlePatchbayCard(
    deviceState: DeviceDiscoveryUiState,
    onOpenDevicesTab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    val (machinePod, watchPod) = resolvePatchbayPods(deviceState)
    val hasWatch =
        deviceState.connectedWearableId != null || deviceState.healthMetrics.connectedWatchName != null
    val activeCount = (if (deviceState.connectedMachineId != null) 1 else 0) + (if (hasWatch) 1 else 0)

    MeridianFieldModule(
        modifier = modifier.clickable(onClick = onOpenDevicesTab),
        pineDeck = {
            val statusLabel =
                when (activeCount) {
                    0 -> "SIN CONEXIÓN"
                    1 -> "● 1 CONECTADO"
                    else -> "● $activeCount CONECTADOS"
                }
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "DISPOSITIVOS",
                    fontFamily = MonoFontFamily,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF9BB0A8),
                )
                Text(
                    statusLabel,
                    fontFamily = MonoFontFamily,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (activeCount > 0) ext.electricLichen else Color(0xFF9BB0A8),
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PatchbayPod(spec = machinePod, modifier = Modifier.weight(1f))
                PatchbayPod(spec = watchPod, modifier = Modifier.weight(1f))
            }
        },
    )
}

@Composable
private fun PatchbayPod(
    spec: PatchbayPodSpec,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .clip(RoundedCornerShape(11.dp))
                .background(Color(0xFF19322A))
                .border(1.dp, Color(0xFF315247), RoundedCornerShape(11.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = spec.slotCode,
                fontFamily = MonoFontFamily,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF9BB0A8),
            )
            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(spec.ledColor))
        }
        Text(
            text = spec.deviceName,
            fontFamily = DisplayFontFamily,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = spec.statusLine,
            fontFamily = MonoFontFamily,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            color = spec.statusColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Collectible numbered Routine Cartridge (`01`, `02`, ...) with vertical spine, hatched gauge,
 * 3-cell KPI footer, edit/delete actions, and tactile play button (`UI-0007` §4.4).
 */
@Composable
fun MeridianRoutineCartridgeCard(
    indexNumber: Int,
    plan: SavedWorkoutPlan,
    completionCount: Int = 0,
    exerciseNamesById: Map<String, String> = emptyMap(),
    onStart: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    val strengthCount = plan.activities.count { it is WorkoutPlanActivity.StrengthActivity }
    val rowingCount = plan.activities.count { it is WorkoutPlanActivity.RowingCourseActivity }
    val isRowingDominant = rowingCount > strengthCount
    val isMixed = rowingCount > 0 && strengthCount > 0
    val estMinutes = (strengthCount * 8 + rowingCount * 15).coerceAtLeast(20)
    val radius = FitBudDimens.CornerLg
    val ratio = strengthCount.toFloat() / (strengthCount + rowingCount).coerceAtLeast(1).toFloat()
    val (historyVal, historyLabel) = formatPlanCompletionsCell(completionCount)

    Box(
        modifier =
            modifier.fillMaxWidth().padding(bottom = FitBudDimens.BevelModule).drawBehind {
                drawRoundRect(
                    color = ext.bevelShadow,
                    topLeft = Offset(0f, FitBudDimens.BevelModule.toPx()),
                    size = Size(size.width, size.height),
                    cornerRadius = CornerRadius(radius.toPx(), radius.toPx()),
                )
            },
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(radius),
            color = ext.surfaceParchment,
            border = BorderStroke(FitBudDimens.BorderArchitectural, ext.borderStrong),
        ) {
            Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                CartridgeSpine("%02d".format(indexNumber), if (isRowingDominant) "REMO" else "FUERZA", isRowingDominant)
                Column(modifier = Modifier.weight(1f)) {
                    CartridgeMainBody(
                        spec = CartridgeBodySpec(plan, isRowingDominant, isMixed, ratio, exerciseNamesById),
                        actions = CartridgeActions(onStart, onEdit, onDelete),
                    )
                    MeridianCellGrid3(
                        listOf(
                            MeridianMetricCell(
                                "${plan.activities.size}",
                                if (rowingCount == 0) "Ejercicios" else "Bloques",
                            ),
                            MeridianMetricCell("$estMinutes min", "Duración"),
                            MeridianMetricCell(historyVal, historyLabel),
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun CartridgeSpine(
    code: String,
    tag: String,
    isFjord: Boolean,
) {
    val ext = FitBudThemeTokens.extended
    val bg = if (isFjord) ext.fjordTint else ext.persimmonTint
    val fg = if (isFjord) ext.glacierFjord else ext.coralSoftText
    Row(modifier = Modifier.fillMaxHeight()) {
        Column(
            modifier = Modifier.width(34.dp).fillMaxHeight().background(bg).padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(code, fontFamily = MonoFontFamily, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = fg)
            Text(
                text = tag.take(4),
                fontFamily = MonoFontFamily,
                fontSize = 8.sp,
                fontWeight = FontWeight.ExtraBold,
                color = fg,
            )
        }
        Box(modifier = Modifier.width(FitBudDimens.BorderArchitectural).fillMaxHeight().background(ext.borderStrong))
    }
}

@Composable
private fun CartridgeMainBody(
    spec: CartridgeBodySpec,
    actions: CartridgeActions,
) {
    val ext = FitBudThemeTokens.extended
    val subtitle =
        spec.plan.activities
            .take(3)
            .joinToString(", ") { act -> resolveActivityDisplayName(act, spec.exerciseNamesById) }
            .ifBlank { "Plan listo para iniciar" }

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            CartridgeStampActionsRow(spec.isRowingDominant, spec.isMixed, actions.onEdit, actions.onDelete)
            Text(
                text = spec.plan.name,
                fontFamily = DisplayFontFamily,
                fontSize = 16.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ext.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = ext.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            MeridianHatchedGauge(
                primaryFraction = if (spec.isRowingDominant) 0.25f else spec.strengthRatio.coerceAtLeast(0.65f),
                secondaryFraction = if (spec.isRowingDominant) 0.65f else (1f - spec.strengthRatio).coerceAtLeast(0f),
            )
        }
        MeridianKeycapButton(
            label = "▶",
            onClick = actions.onStart,
            style = if (spec.isRowingDominant) MeridianKeycapStyle.PINE else MeridianKeycapStyle.PERSIMMON,
        )
    }
}

@Composable
private fun CartridgeStampActionsRow(
    isRowingDominant: Boolean,
    isMixed: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    val stampLabel =
        when {
            isMixed -> "MIXTO"
            isRowingDominant -> "REMO"
            else -> "FUERZA"
        }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MeridianStampBadge(
            text = stampLabel,
            style = if (isRowingDominant) MeridianStampStyle.FJORD else MeridianStampStyle.PERSIMMON,
        )
        Row {
            IconButton(onClick = onEdit, modifier = Modifier.size(28.dp)) {
                Icon(FitBudIcons.Edit, "Editar", tint = ext.inkSecondary, modifier = Modifier.size(15.dp))
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                Icon(FitBudIcons.Delete, "Eliminar", tint = ext.danger, modifier = Modifier.size(15.dp))
            }
        }
    }
}

/**
 * Panoramic 3D Rowing Expedition banner card inside `02 · ENTRENAR`.
 */
@Composable
fun MeridianFeaturedRowingRouteCard(
    course: MachineCourse?,
    onLaunch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = FitBudThemeTokens.extended
    val title = course?.title ?: "Travesía Lago Alpino"
    val targetLabel = formatCourseTargetLabel(course)
    val biomeLabel = courseBiomeLabelEs(course)
    val blocksCount = course?.blocks?.size ?: 3
    val metaSubtitle = "$blocksCount tramos · ${courseDifficultyLabelEs(course?.difficulty)}"
    MeridianFieldModule(
        modifier = modifier,
        config =
            MeridianModuleConfig(
                headerLeft = "REMO 3D",
                headerRight = targetLabel,
                headerRightColor = ext.glacierFjord,
                bodyPadding = PaddingValues(12.dp),
            ),
    ) {
        MeridianViewfinderBox(modifier = Modifier.fillMaxWidth().height(88.dp)) {
            MeridianAlpineSceneGraphic(modifier = Modifier.fillMaxSize())
            Box(
                modifier =
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0xE011241E))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(
                    text = biomeLabel,
                    fontFamily = MonoFontFamily,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                )
            }
        }
        FeaturedRouteFooter(title = title, subtitle = metaSubtitle, onLaunch = onLaunch)
    }
}

@Composable
private fun FeaturedRouteFooter(
    title: String,
    subtitle: String,
    onLaunch: () -> Unit,
) {
    val ext = FitBudThemeTokens.extended
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = DisplayFontFamily,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ext.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = ext.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        MeridianKeycapButton("ZARPAR →", onLaunch, style = MeridianKeycapStyle.FJORD)
    }
}
