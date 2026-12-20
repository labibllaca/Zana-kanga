package com.labix.navirom.ui.components

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.labix.navirom.diagnostics.AppDiagnostics
import com.labix.navirom.diagnostics.LogEntry
import com.labix.navirom.diagnostics.LogLevel
import com.labix.ui.theme.LatoFamily
import com.labix.ui.theme.LocalDsColors
import com.labix.navirom.ui.AppLanguage
import com.labix.navirom.ui.NaviromStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebugLogsDialog(
    onDismissRequest: () -> Unit,
    appLanguage: AppLanguage = AppLanguage.ENGLISH
) {
    fun str(key: String): String = NaviromStrings.get(key, appLanguage)
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val logs by AppDiagnostics.logsFlow.collectAsState()

    var selectedFilter by remember { mutableStateOf("ALL") } // ALL, ERROR, WARN, INFO
    var searchQuery by remember { mutableStateOf("") }

    val filteredLogs = remember(logs, selectedFilter, searchQuery) {
        logs.filter { entry ->
            val matchesFilter = when (selectedFilter) {
                "ERROR" -> entry.level == LogLevel.ERROR
                "WARN" -> entry.level == LogLevel.WARN
                "INFO" -> entry.level == LogLevel.INFO || entry.level == LogLevel.DEBUG
                else -> true
            }
            val matchesSearch = searchQuery.isBlank() ||
                    entry.errorCode.contains(searchQuery, ignoreCase = true) ||
                    entry.message.contains(searchQuery, ignoreCase = true) ||
                    entry.tag.contains(searchQuery, ignoreCase = true)
            matchesFilter && matchesSearch
        }
    }

    val dsColors = LocalDsColors.current
    val errorCount = remember(logs) { logs.count { it.level == LogLevel.ERROR } }
    val warnCount = remember(logs) { logs.count { it.level == LogLevel.WARN } }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.testTag("debug_logs_dialog")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .padding(horizontal = 16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Outlined.BugReport,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = str("debug_title"),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
                IconButton(onClick = onDismissRequest) {
                    Icon(Icons.Filled.Close, contentDescription = str("cd_close"))
                }
            }

            // Stats row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BadgeChip(String.format(str("debug_total"), logs.size), MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                BadgeChip(String.format(str("debug_errors"), errorCount), dsColors.statusDangerSubtle, dsColors.statusDangerStrong)
                BadgeChip(String.format(str("debug_warnings"), warnCount), dsColors.statusWarningSubtle, dsColors.statusWarningStrong)
            }

            // Search input
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(str("debug_filter_hint"), fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Clear, contentDescription = str("debug_clear_search"), modifier = Modifier.size(18.dp))
                        }
                    }
                } else null,
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                shape = RoundedCornerShape(12.dp)
            )

            // Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedFilter == "ALL",
                    onClick = { selectedFilter = "ALL" },
                    label = { Text(String.format(str("debug_filter_all"), logs.size), fontSize = 12.sp) }
                )
                FilterChip(
                    selected = selectedFilter == "ERROR",
                    onClick = { selectedFilter = "ERROR" },
                    label = { Text(String.format(str("debug_filter_error"), errorCount), fontSize = 12.sp) }
                )
                FilterChip(
                    selected = selectedFilter == "WARN",
                    onClick = { selectedFilter = "WARN" },
                    label = { Text(String.format(str("debug_filter_warn"), warnCount), fontSize = 12.sp) }
                )
                FilterChip(
                    selected = selectedFilter == "INFO",
                    onClick = { selectedFilter = "INFO" },
                    label = { Text(str("debug_filter_info"), fontSize = 12.sp) }
                )
            }

            // Action Buttons (Copy & Clear) - scrollable group with icons only
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        val exported = AppDiagnostics.exportFormattedLogs()
                        clipboardManager.setText(AnnotatedString(exported))
                        try {
                            val sysClipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                            val clip = android.content.ClipData.newPlainText("Diagnostics Logs", exported)
                            sysClipboard?.setPrimaryClip(clip)
                        } catch (_: Exception) {}
                        Toast.makeText(context, str("debug_logs_copied"), Toast.LENGTH_SHORT).show()
                    },
                    shape = CircleShape,
                    contentPadding = PaddingValues(0.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = str("debug_copy_all"), modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }

                OutlinedButton(
                    onClick = {
                        AppDiagnostics.clearLogs()
                        Toast.makeText(context, str("debug_logs_cleared"), Toast.LENGTH_SHORT).show()
                    },
                    shape = CircleShape,
                    contentPadding = PaddingValues(0.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Outlined.Delete, contentDescription = str("debug_clear_logs"), modifier = Modifier.size(20.dp))
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Logs List
            if (filteredLogs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = str("debug_no_logs"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(filteredLogs, key = { it.id }) { logItem ->
                        LogEntryCard(logItem, ::str)
                    }
                }
            }
        }
    }
}

@Composable
private fun BadgeChip(text: String, containerColor: Color, textColor: Color) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.padding(end = 4.dp)
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun LogEntryCard(entry: LogEntry, str: (String) -> String) {
    var isExpanded by remember { mutableStateOf(false) }

    val dsColors = LocalDsColors.current
    val (badgeBg, badgeFg) = when (entry.level) {
        LogLevel.ERROR -> dsColors.statusDangerSubtle to dsColors.statusDangerStrong
        LogLevel.WARN -> dsColors.statusWarningSubtle to dsColors.statusWarningStrong
        LogLevel.INFO -> dsColors.statusInfoSubtle to dsColors.statusInfoStrong
        LogLevel.DEBUG -> dsColors.bgSubtle to dsColors.textSecondary
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { isExpanded = !isExpanded },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = badgeBg,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = entry.level.name,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeFg,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "[${entry.errorCode}]",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = LatoFamily,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = entry.tag,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = entry.formattedTime,
                        fontSize = 11.sp,
                        fontFamily = LatoFamily,
                        color = MaterialTheme.colorScheme.outline
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    val clipboard = LocalClipboardManager.current
                    val context = LocalContext.current
                    IconButton(
                        onClick = {
                            val logText = buildString {
                                appendLine("[${entry.level.name}] [${entry.errorCode}] ${entry.tag} at ${entry.formattedTime}")
                                appendLine(entry.message)
                                if (!entry.contextInfo.isNullOrBlank()) {
                                    appendLine("Context: ${entry.contextInfo}")
                                }
                                if (!entry.stackTrace.isNullOrBlank()) {
                                    appendLine("Stacktrace:")
                                    appendLine(entry.stackTrace)
                                }
                            }
                            clipboard.setText(AnnotatedString(logText))
                            try {
                                val sysClipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                val clip = android.content.ClipData.newPlainText("Log Entry", logText)
                                sysClipboard?.setPrimaryClip(clip)
                            } catch (_: Exception) {}
                            Toast.makeText(context, str("debug_log_copied"), Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            Icons.Filled.ContentCopy,
                            contentDescription = str("debug_copy_log"),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            SelectionContainer {
                Column {
                    Text(
                        text = entry.message,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Normal,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = if (isExpanded) Int.MAX_VALUE else 3,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (!entry.contextInfo.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Context: ${entry.contextInfo}",
                            fontSize = 11.sp,
                            fontFamily = LatoFamily,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }

                    if (!entry.stackTrace.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (isExpanded) str("debug_hide_stack") else str("debug_view_stack"),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.tertiary
                        )

                        AnimatedVisibility(visible = isExpanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp)
                                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp))
                                    .padding(8.dp)
                            ) {
                                Text(
                                    text = entry.stackTrace,
                                    fontSize = 10.sp,
                                    fontFamily = LatoFamily,
                                    color = dsColors.statusDangerStrong
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
