package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AiConfig
import com.example.data.AiUsage
import com.example.data.CoachingCatalog

@Composable
fun TeacherAiControlsDialog(
    aiConfig: AiConfig,
    allAiUsage: List<AiUsage>,
    onUpdateDisabledClasses: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var disabledClasses by remember(aiConfig.disabledClasses) {
        mutableStateOf(aiConfig.disabledClasses.toSet())
    }
    val totalRequests = allAiUsage.sumOf { it.requestCount }
    val activeLearners = allAiUsage.map { it.userId }.distinct().size
    val usageByClass = remember(allAiUsage) {
        allAiUsage.groupBy { it.className.ifBlank { "Other" } }
            .mapValues { (_, list) -> list.sumOf { it.requestCount } }
            .entries
            .sortedByDescending { it.value }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("GKC AI TEACHER • Class Controls") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Global Status: ${if (aiConfig.enabled) "Active (${aiConfig.activeModel})" else "Paused by Admin"}",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (aiConfig.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
                Text(
                    text = "Privacy Notice: Private student AI chats remain strictly private. Teachers can view aggregate usage counts and toggle class access below.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Aggregate Usage Summary", style = MaterialTheme.typography.titleSmall)
                        Text("Total AI Queries Logged: $totalRequests", style = MaterialTheme.typography.bodySmall)
                        Text("Active Learners: $activeLearners • Daily Cap: ${aiConfig.dailyLimitPerUser}/user", style = MaterialTheme.typography.bodySmall)
                        if (usageByClass.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            usageByClass.take(6).forEach { (cls, count) ->
                                Text("• $cls: $count questions", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                Text("Pause AI Access for Specific Classes:", style = MaterialTheme.typography.labelLarge)
                CoachingCatalog.classesList.forEach { cls ->
                    val isPaused = cls in disabledClasses
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (isPaused) "$cls (Paused)" else "$cls (Enabled)",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = !isPaused,
                            onCheckedChange = { allow ->
                                disabledClasses = if (allow) disabledClasses - cls else disabledClasses + cls
                            }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onUpdateDisabledClasses(disabledClasses.toList())
                    onDismiss()
                },
                modifier = Modifier.testTag("save_teacher_ai_controls_btn")
            ) {
                Text("Save Class Rules")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun AdminAiConfigSection(
    aiConfig: AiConfig,
    allAiUsage: List<AiUsage>,
    onSaveAiConfig: (
        enabled: Boolean,
        disabledClasses: List<String>,
        activeModel: String,
        fallbackModel: String,
        dailyLimitPerUser: Long,
        allowImageInput: Boolean,
        allowPdfInput: Boolean
    ) -> Unit
) {
    var enabled by remember(aiConfig) { mutableStateOf(aiConfig.enabled) }
    var activeModel by remember(aiConfig) { mutableStateOf(aiConfig.activeModel.ifBlank { "gemini-4-hydrogen" }) }
    var fallbackModel by remember(aiConfig) { mutableStateOf(aiConfig.fallbackModel.ifBlank { "gemini-3.5-flash-lite" }) }
    var dailyLimitText by remember(aiConfig) { mutableStateOf(aiConfig.dailyLimitPerUser.toString()) }
    var allowImages by remember(aiConfig) { mutableStateOf(aiConfig.allowImageInput) }
    var allowPdf by remember(aiConfig) { mutableStateOf(aiConfig.allowPdfInput) }
    var disabledClasses by remember(aiConfig) { mutableStateOf(aiConfig.disabledClasses.toSet()) }

    val totalQueries = allAiUsage.sumOf { it.requestCount }
    val totalAttachments = allAiUsage.sumOf { it.attachmentCount }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("GKC AI TEACHER Configuration", style = MaterialTheme.typography.titleSmall)
        Text(
            text = "Aggregate AI Usage: $totalQueries queries • $totalAttachments file attachments (Private chats stay private per student).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("Enable GKC AI TEACHER Globally", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Switch(checked = enabled, onCheckedChange = { enabled = it })
        }

        Text("Primary Gemini Free-Tier Model", style = MaterialTheme.typography.labelMedium)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(CoachingCatalog.supportedAiModels) { (modelId, label) ->
                FilterChip(
                    selected = activeModel == modelId,
                    onClick = { activeModel = modelId },
                    label = { Text(label.substringBefore(" (")) }
                )
            }
        }

        Text("Automatic Failover Model", style = MaterialTheme.typography.labelMedium)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(CoachingCatalog.supportedAiModels) { (modelId, label) ->
                FilterChip(
                    selected = fallbackModel == modelId,
                    onClick = { fallbackModel = modelId },
                    label = { Text(label.substringBefore(" (")) }
                )
            }
        }

        OutlinedTextField(
            value = dailyLimitText,
            onValueChange = { dailyLimitText = it.filter(Char::isDigit) },
            label = { Text("Daily Questions Limit per User (1-500)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("Allow Photo / Camera Questions", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            Switch(checked = allowImages, onCheckedChange = { allowImages = it })
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("Allow PDF / Document Analysis", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            Switch(checked = allowPdf, onCheckedChange = { allowPdf = it })
        }

        Text("Class Restrictions (Tap to Pause/Enable)", style = MaterialTheme.typography.labelMedium)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(CoachingCatalog.classesList) { cls ->
                val isPaused = cls in disabledClasses
                FilterChip(
                    selected = !isPaused,
                    onClick = {
                        disabledClasses = if (isPaused) disabledClasses - cls else disabledClasses + cls
                    },
                    label = { Text(cls.removePrefix("Class ")) }
                )
            }
        }

        Button(
            onClick = {
                onSaveAiConfig(
                    enabled,
                    disabledClasses.toList(),
                    activeModel,
                    fallbackModel,
                    (dailyLimitText.toLongOrNull() ?: 30L).coerceIn(1L, 500L),
                    allowImages,
                    allowPdf
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("save_admin_ai_config_btn")
        ) {
            Text("Save GKC AI Configuration")
        }
    }
}
