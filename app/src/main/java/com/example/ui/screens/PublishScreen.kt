package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DirectoryCatalog
import com.example.data.model.EntityType
import com.example.data.model.TelegramGroup
import com.example.data.model.UiState
import com.example.domain.LiveTelegramResult
import com.example.domain.SecurityValidator
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorRetryBanner
import com.example.ui.components.RiskBadge
import com.example.ui.components.StatusBadge
import com.example.ui.theme.LocalSemanticColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PublishScreen(
    isAdmin: Boolean,
    isBusy: Boolean,
    mySubmissionsState: UiState<List<TelegramGroup>>,
    onSubmitGroup: (
        name: String,
        description: String,
        category: String,
        country: String,
        language: String,
        rawLink: String,
        keywordsRaw: String,
        entityType: EntityType,
        approveImmediately: Boolean,
        onResetForm: () -> Unit,
    ) -> Unit,
    onEditGroup: (TelegramGroup) -> Unit,
    onDeleteGroup: (TelegramGroup) -> Unit,
    onVerifyLiveLink: (String, (LiveTelegramResult?, String?) -> Unit) -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    var name by remember { mutableStateOf("") }
    var rawLink by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var keywords by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("tech_ai") }
    var country by remember { mutableStateOf("GT") }
    var language by remember { mutableStateOf("es") }
    var entityType by remember { mutableStateOf(EntityType.GROUP) }
    var approveNow by remember { mutableStateOf(true) }

    val analysis = remember(name, description, rawLink, keywords) {
        SecurityValidator.analyzeSubmission(name, description, rawLink, keywords)
    }
    val canSubmit = !isBusy &&
        name.trim().length in 3..80 &&
        description.trim().length in 10..600 &&
        !analysis.isBlocked

    val sem = LocalSemanticColors.current

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 900.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.publish_title),
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text(
                        text = stringResource(R.string.publish_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item(key = "tabs") {
                val myCount = (mySubmissionsState as? UiState.Success)?.data?.size ?: 0
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.testTag("publish_tab_new"),
                    ) {
                        Text("Nuevo registro")
                    }
                    SegmentedButton(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier.testTag("publish_tab_mine"),
                    ) {
                        Text("${stringResource(R.string.publish_my_submissions)} ($myCount)")
                    }
                }
            }

            if (selectedTab == 0) {
                item(key = "form") {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Text("Tipo de comunidad", style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                EntityType.entries.forEach { type ->
                                    FilterChip(
                                        selected = entityType == type,
                                        onClick = { entityType = type },
                                        label = { Text(type.label) },
                                        modifier = Modifier.testTag("publish_type_${type.name.lowercase()}"),
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = name,
                                onValueChange = { if (it.length <= 80) name = it },
                                label = { Text("Nombre del grupo o canal *") },
                                placeholder = { Text("Ej. Developers Centroamérica") },
                                supportingText = { Text("${name.trim().length}/80 (mín. 3)") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("publish_name_input"),
                            )

                            OutlinedTextField(
                                value = rawLink,
                                onValueChange = { if (it.length <= 160) rawLink = it },
                                label = { Text("Enlace oficial de Telegram *") },
                                placeholder = { Text("https://t.me/mi_comunidad o @usuario") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Link, contentDescription = null)
                                },
                                trailingIcon = {
                                    if (rawLink.isNotBlank()) {
                                        Icon(
                                            imageVector = if (analysis.isLinkValid) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                                            contentDescription = null,
                                            tint = if (analysis.isLinkValid) sem.verified else sem.danger,
                                        )
                                    }
                                },
                                isError = rawLink.isNotBlank() && !analysis.isLinkValid,
                                supportingText = {
                                    val msg = when {
                                        rawLink.isBlank() -> "Solo enlaces seguros https://t.me/... sin acortadores"
                                        analysis.isLinkValid -> "Enlace válido: ${analysis.normalizedLink?.normalizedUrl}"
                                        else -> analysis.linkError.orEmpty()
                                    }
                                    Text(msg)
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("publish_link_input"),
                            )

                            if (analysis.isLinkValid && analysis.normalizedLink?.isInviteLink == false) {
                                var verifyError by remember(rawLink) { mutableStateOf<String?>(null) }
                                OutlinedButton(
                                    onClick = {
                                        verifyError = null
                                        onVerifyLiveLink(rawLink) { live, err ->
                                            if (live != null) {
                                                name = live.title.take(80)
                                                description = live.description.take(600)
                                                entityType = live.entityType
                                            } else {
                                                verifyError = err
                                            }
                                        }
                                    },
                                    enabled = !isBusy,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("verify_live_link_button"),
                                ) {
                                    Icon(Icons.Rounded.TravelExplore, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Verificar y autocompletar desde t.me")
                                }
                                if (verifyError != null) {
                                    Text(
                                        text = verifyError.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = sem.caution,
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = description,
                                onValueChange = { if (it.length <= 600) description = it },
                                label = { Text("Descripción detallada *") },
                                placeholder = { Text("Explica la temática, reglas y qué encontrarán los miembros...") },
                                supportingText = { Text("${description.trim().length}/600 (mín. 10)") },
                                minLines = 3,
                                maxLines = 5,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("publish_desc_input"),
                            )

                            OutlinedTextField(
                                value = keywords,
                                onValueChange = { keywords = it },
                                label = { Text("Palabras clave (opcional)") },
                                placeholder = { Text("kotlin, android, empleo, noticias") },
                                supportingText = { Text("Separa por comas (máx. 10)") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("publish_keywords_input"),
                            )

                            Text("Categoría", style = MaterialTheme.typography.titleSmall)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                DirectoryCatalog.categories.forEach { cat ->
                                    FilterChip(
                                        selected = category == cat.id,
                                        onClick = { category = cat.id },
                                        leadingIcon = {
                                            Icon(cat.icon, contentDescription = null, modifier = Modifier.size(16.dp))
                                        },
                                        label = { Text(cat.shortLabel) },
                                    )
                                }
                            }

                            Text("País o región", style = MaterialTheme.typography.titleSmall)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                DirectoryCatalog.countries.take(15).forEach { c ->
                                    FilterChip(
                                        selected = country == c.code,
                                        onClick = { country = c.code },
                                        label = { Text(c.name) },
                                    )
                                }
                            }

                            Text("Idioma principal", style = MaterialTheme.typography.titleSmall)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                DirectoryCatalog.languages.forEach { lang ->
                                    FilterChip(
                                        selected = language == lang.code,
                                        onClick = { language = lang.code },
                                        label = { Text(lang.name) },
                                    )
                                }
                            }

                            // Live Anti-Spam & Security Scanner Panel
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(
                                    1.dp,
                                    when {
                                        analysis.isBlocked -> sem.danger.copy(alpha = 0.6f)
                                        analysis.riskScore >= 25 -> sem.caution.copy(alpha = 0.6f)
                                        else -> sem.verified.copy(alpha = 0.45f)
                                    },
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Security,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Text("Escáner anti-spam", style = MaterialTheme.typography.titleSmall)
                                        }
                                        RiskBadge(riskScore = analysis.riskScore)
                                    }

                                    LinearProgressIndicator(
                                        progress = { (analysis.riskScore / 100f).coerceIn(0f, 1f) },
                                        color = when {
                                            analysis.riskScore >= 55 -> sem.danger
                                            analysis.riskScore >= 25 -> sem.caution
                                            else -> sem.verified
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(3.dp)),
                                    )

                                    AnimatedVisibility(visible = analysis.riskFlags.isNotEmpty()) {
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            analysis.riskFlags.forEach { flag ->
                                                Text(
                                                    text = "• $flag",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = sem.caution,
                                                )
                                            }
                                        }
                                    }
                                    if (analysis.riskFlags.isEmpty() && rawLink.isNotBlank()) {
                                        Text(
                                            text = "Verificación preliminar limpia. Lista para enviar.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = sem.verified,
                                        )
                                    }
                                }
                            }

                            if (isAdmin) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Aprobar inmediatamente (Admin)", style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                "Publica directamente en el directorio público.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Switch(checked = approveNow, onCheckedChange = { approveNow = it })
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    onSubmitGroup(
                                        name,
                                        description,
                                        category,
                                        country,
                                        language,
                                        rawLink,
                                        keywords,
                                        entityType,
                                        approveNow,
                                    ) {
                                        name = ""
                                        rawLink = ""
                                        description = ""
                                        keywords = ""
                                        selectedTab = 1
                                    }
                                },
                                enabled = canSubmit,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("publish_submit_button"),
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                } else {
                                    Icon(Icons.Rounded.AddCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (isAdmin && approveNow) {
                                            stringResource(R.string.publish_admin_direct_button)
                                        } else {
                                            stringResource(R.string.publish_submit_button)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                when (mySubmissionsState) {
                    is UiState.Loading -> {
                        item(key = "mine_loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp),
                                contentAlignment = Alignment.Center,
                            ) { CircularProgressIndicator() }
                        }
                    }
                    is UiState.Error -> {
                        item(key = "mine_error") { ErrorRetryBanner(mySubmissionsState.message) }
                    }
                    is UiState.Success -> {
                        if (mySubmissionsState.data.isEmpty()) {
                            item(key = "mine_empty") {
                                EmptyStateCard(
                                    icon = Icons.Rounded.AddCircle,
                                    title = "Aún no has publicado grupos",
                                    description = "Comparte una comunidad pública de Telegram con enlaces verificados.",
                                    primaryActionLabel = "Crear publicación",
                                    onPrimaryAction = { selectedTab = 0 },
                                )
                            }
                        } else {
                            items(mySubmissionsState.data, key = { "mine_${it.id}" }) { group ->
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
                                                    text = "@${group.username}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                            StatusBadge(status = group.parsedStatus)
                                        }
                                        Text(
                                            text = group.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (!group.moderationNote.isNullOrBlank()) {
                                            Text(
                                                text = "Moderación: ${group.moderationNote}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            RiskBadge(riskScore = group.safeRiskScore)
                                            Row {
                                                IconButton(
                                                    onClick = { onEditGroup(group) },
                                                    modifier = Modifier.testTag("edit_mine_${group.id}"),
                                                ) {
                                                    Icon(Icons.Rounded.Edit, contentDescription = "Editar publicación")
                                                }
                                                IconButton(
                                                    onClick = { onDeleteGroup(group) },
                                                    modifier = Modifier.testTag("delete_mine_${group.id}"),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Delete,
                                                        contentDescription = "Eliminar publicación",
                                                        tint = MaterialTheme.colorScheme.error,
                                                    )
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
