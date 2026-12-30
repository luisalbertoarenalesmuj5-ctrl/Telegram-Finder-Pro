package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DirectoryCatalog
import com.example.data.model.GroupReport
import com.example.data.model.GroupStatus
import com.example.data.model.OfficialChannelTemplate
import com.example.data.model.ReportStatus
import com.example.data.model.TelegramGroup
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorRetryBanner
import com.example.ui.components.RiskBadge
import com.example.ui.components.StatusBadge
import com.example.ui.theme.LocalSemanticColors

@Composable
fun AdminScreen(
    allGroupsState: UiState<List<TelegramGroup>>,
    reportsState: UiState<List<GroupReport>>,
    isBusy: Boolean,
    onApprove: (TelegramGroup) -> Unit,
    onReject: (TelegramGroup, String) -> Unit,
    onEdit: (TelegramGroup) -> Unit,
    onDelete: (TelegramGroup) -> Unit,
    onResolveReport: (String, ReportStatus) -> Unit,
    onRegisterOfficial: (OfficialChannelTemplate) -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var rejectTarget by remember { mutableStateOf<TelegramGroup?>(null) }
    var rejectReason by remember { mutableStateOf("") }

    val allGroups = (allGroupsState as? UiState.Success)?.data.orEmpty()
    val allReports = (reportsState as? UiState.Success)?.data.orEmpty()
    val pendingGroups = allGroups.filter { it.parsedStatus == GroupStatus.PENDING }
    val approvedCount = allGroups.count { it.parsedStatus == GroupStatus.APPROVED }
    val openReportsCount = allReports.count { it.parsedStatus == ReportStatus.OPEN }
    val totalVisits = allGroups.sumOf { it.visitsCount }

    val sem = LocalSemanticColors.current

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 980.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "header") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AdminPanelSettings,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp),
                    )
                    Text(
                        text = stringResource(R.string.admin_title),
                        style = MaterialTheme.typography.headlineMedium,
                    )
                }
            }

            // KPI Stats Row
            item(key = "stats") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    item { AdminStatCard("Pendientes", pendingGroups.size.toString(), sem.caution) }
                    item { AdminStatCard("Aprobados", approvedCount.toString(), sem.verified) }
                    item { AdminStatCard("Reportes", openReportsCount.toString(), sem.danger) }
                    item { AdminStatCard("Visitas", totalVisits.toString(), MaterialTheme.colorScheme.primary) }
                }
            }

            // Official Verified Channels Quick Registration
            item(key = "official_sources") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Fuentes oficiales verificadas de Telegram",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(DirectoryCatalog.officialTelegramSeedTemplates, key = { it.username }) { tpl ->
                            val alreadyAdded = allGroups.any { it.username.equals(tpl.username, ignoreCase = true) }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Column {
                                        Text(tpl.name, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "@${tpl.username}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    if (alreadyAdded) {
                                        Icon(
                                            imageVector = Icons.Rounded.VerifiedUser,
                                            contentDescription = "Ya registrado",
                                            tint = sem.verified,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    } else {
                                        IconButton(
                                            onClick = { onRegisterOfficial(tpl) },
                                            enabled = !isBusy,
                                            modifier = Modifier.testTag("register_official_${tpl.username}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.AddLink,
                                                contentDescription = "Agregar canal oficial",
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Segmented Tabs
            item(key = "tabs") {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        shape = SegmentedButtonDefaults.itemShape(0, 3),
                        modifier = Modifier.testTag("admin_tab_pending"),
                    ) {
                        Text("${stringResource(R.string.admin_pending_tab)} (${pendingGroups.size})")
                    }
                    SegmentedButton(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        shape = SegmentedButtonDefaults.itemShape(1, 3),
                        modifier = Modifier.testTag("admin_tab_reports"),
                    ) {
                        Text("${stringResource(R.string.admin_reports_tab)} ($openReportsCount)")
                    }
                    SegmentedButton(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        shape = SegmentedButtonDefaults.itemShape(2, 3),
                        modifier = Modifier.testTag("admin_tab_all"),
                    ) {
                        Text("${stringResource(R.string.admin_all_tab)} (${allGroups.size})")
                    }
                }
            }

            when (selectedTab) {
                0, 2 -> {
                    when (allGroupsState) {
                        is UiState.Loading -> item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp),
                                contentAlignment = Alignment.Center,
                            ) { CircularProgressIndicator() }
                        }
                        is UiState.Error -> item { ErrorRetryBanner(allGroupsState.message) }
                        is UiState.Success -> {
                            val list = if (selectedTab == 0) pendingGroups else allGroups
                            if (list.isEmpty()) {
                                item {
                                    EmptyStateCard(
                                        icon = Icons.Rounded.VerifiedUser,
                                        title = if (selectedTab == 0) "Cola de moderación limpia" else "Sin registros en la base de datos",
                                        description = if (selectedTab == 0) {
                                            "No hay grupos pendientes de revisión en este momento."
                                        } else {
                                            "Usa los accesos rápidos de fuentes oficiales o publica una comunidad."
                                        },
                                    )
                                }
                            } else {
                                items(list, key = { "adm_${it.id}" }) { group ->
                                    AdminGroupModerationCard(
                                        group = group,
                                        isBusy = isBusy,
                                        onApprove = { onApprove(group) },
                                        onRejectClick = {
                                            rejectReason = ""
                                            rejectTarget = group
                                        },
                                        onEdit = { onEdit(group) },
                                        onDelete = { onDelete(group) },
                                    )
                                }
                            }
                        }
                    }
                }

                1 -> {
                    when (reportsState) {
                        is UiState.Loading -> item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp),
                                contentAlignment = Alignment.Center,
                            ) { CircularProgressIndicator() }
                        }
                        is UiState.Error -> item { ErrorRetryBanner(reportsState.message) }
                        is UiState.Success -> {
                            if (allReports.isEmpty()) {
                                item {
                                    EmptyStateCard(
                                        icon = Icons.Rounded.Flag,
                                        title = "Sin reportes activos",
                                        description = "Los reportes de spam o enlaces sospechosos enviados por usuarios aparecerán aquí.",
                                    )
                                }
                            } else {
                                items(allReports, key = { "rep_${it.id}" }) { report ->
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Text(
                                                    text = report.groupName,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = when (report.parsedStatus) {
                                                        ReportStatus.OPEN -> sem.dangerContainer
                                                        ReportStatus.RESOLVED -> sem.verifiedContainer
                                                        ReportStatus.DISMISSED -> MaterialTheme.colorScheme.surfaceVariant
                                                    },
                                                ) {
                                                    Text(
                                                        text = report.parsedStatus.label,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = when (report.parsedStatus) {
                                                            ReportStatus.OPEN -> sem.danger
                                                            ReportStatus.RESOLVED -> sem.verified
                                                            ReportStatus.DISMISSED -> MaterialTheme.colorScheme.onSurfaceVariant
                                                        },
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "Motivo: ${report.parsedReason.label}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                            if (report.details.isNotBlank()) {
                                                Text(
                                                    text = report.details,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            if (report.parsedStatus == ReportStatus.OPEN) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Button(
                                                        onClick = { onResolveReport(report.id, ReportStatus.RESOLVED) },
                                                        shape = RoundedCornerShape(12.dp),
                                                    ) {
                                                        Text("Resolver")
                                                    }
                                                    OutlinedButton(
                                                        onClick = { onResolveReport(report.id, ReportStatus.DISMISSED) },
                                                        shape = RoundedCornerShape(12.dp),
                                                    ) {
                                                        Text("Descartar")
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    rejectTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { rejectTarget = null },
            title = { Text("Rechazar ${target.name}") },
            text = {
                OutlinedTextField(
                    value = rejectReason,
                    onValueChange = { if (it.length <= 300) rejectReason = it },
                    label = { Text("Motivo (visible para el autor)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReject(target, rejectReason.ifBlank { "No cumple las normas de seguridad del directorio." })
                        rejectTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("Rechazar") }
            },
            dismissButton = {
                TextButton(onClick = { rejectTarget = null }) { Text("Cancelar") }
            },
        )
    }
}

@Composable
private fun AdminStatCard(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = accent,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AdminGroupModerationCard(
    group: TelegramGroup,
    isBusy: Boolean,
    onApprove: () -> Unit,
    onRejectClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val sem = LocalSemanticColors.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = group.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${group.telegramLink} • por ${group.ownerName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                StatusBadge(status = group.parsedStatus)
            }
            Text(
                text = group.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RiskBadge(riskScore = group.safeRiskScore)
                if (group.reportsCount > 0) {
                    Text(
                        text = "${group.reportsCount} reportes",
                        style = MaterialTheme.typography.labelSmall,
                        color = sem.danger,
                    )
                }
            }
            if (group.riskFlags.isNotEmpty()) {
                Text(
                    text = "Alertas: ${group.riskFlags.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = sem.caution,
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (group.parsedStatus != GroupStatus.APPROVED) {
                    Button(
                        onClick = onApprove,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("admin_approve_${group.id}"),
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Aprobar")
                    }
                }
                if (group.parsedStatus != GroupStatus.REJECTED) {
                    OutlinedButton(
                        onClick = onRejectClick,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("admin_reject_${group.id}"),
                    ) {
                        Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Rechazar")
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Editar")
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Eliminar", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
