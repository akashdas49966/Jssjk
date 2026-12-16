package com.akash.desktopbrowser.hud.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akash.desktopbrowser.hud.BrowserLayoutProfile
import com.akash.desktopbrowser.hud.HudCodeApplyResult
import com.akash.desktopbrowser.hud.HudCodeEngine
import com.akash.desktopbrowser.hud.HudWorkspaceState

enum class HudCodeSyntax(val label: String) {
    CSS("CSS-like Rules"),
    JSON("Full JSON")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HudCodeEditorPanel(
    workspace: HudWorkspaceState,
    editingDesktopProfile: Boolean,
    onApplyCode: (String, Boolean) -> HudCodeApplyResult,
    onUpdateThemeVars: (Map<String, String>) -> Unit,
    onResetProfile: () -> Unit,
    onExportConfigJson: () -> Unit,
    onImportConfigJson: () -> Unit,
    modifier: Modifier = Modifier
) {
    var syntax by remember { mutableStateOf(HudCodeSyntax.CSS) }
    val activeProfile: BrowserLayoutProfile = if (editingDesktopProfile) workspace.desktopProfile else workspace.mobileProfile
    var codeText by remember(syntax, editingDesktopProfile) {
        mutableStateOf(
            if (syntax == HudCodeSyntax.CSS) {
                HudCodeEngine.exportProfileToCss(activeProfile, workspace.themeVariables)
            } else {
                HudCodeEngine.exportProfileToJson(activeProfile, pretty = true)
            }
        )
    }
    var lastResult by remember { mutableStateOf<HudCodeApplyResult?>(null) }

    LaunchedEffect(syntax, editingDesktopProfile) {
        lastResult = null
    }

    var accentVar by remember(workspace.themeVariables) {
        mutableStateOf(workspace.themeVariables["--accent"] ?: "#1A73E8")
    }
    var bgVar by remember(workspace.themeVariables) {
        mutableStateOf(workspace.themeVariables["--bg"].orEmpty())
    }
    var radiusVar by remember(workspace.themeVariables) {
        mutableStateOf(workspace.themeVariables["--radius"] ?: "18")
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Safe Code & Theme Variables Editor",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Edit CSS-like layout blocks or JSON config with live validation and safe bounds clamping. Arbitrary scripts are never executed.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.secondary
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            HudCodeSyntax.entries.forEach { mode ->
                FilterChip(
                    selected = syntax == mode,
                    onClick = { syntax = mode },
                    label = { Text(mode.label, fontSize = 12.sp) },
                    modifier = Modifier.testTag("hud_code_syntax_${mode.name.lowercase()}")
                )
            }
            OutlinedButton(
                onClick = {
                    codeText = if (syntax == HudCodeSyntax.CSS) {
                        HudCodeEngine.exportProfileToCss(activeProfile, workspace.themeVariables)
                    } else {
                        HudCodeEngine.exportProfileToJson(activeProfile, pretty = true)
                    }
                    lastResult = null
                }
            ) {
                Text("Reload Current", fontSize = 12.sp)
            }
        }

        // Theme Variables bar
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Theme Variables (:root)", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = accentVar,
                        onValueChange = { accentVar = it },
                        label = { Text("--accent", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = bgVar,
                        onValueChange = { bgVar = it },
                        label = { Text("--bg hex", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = radiusVar,
                        onValueChange = { radiusVar = it },
                        label = { Text("--radius", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                }
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    TextButton(
                        onClick = {
                            onUpdateThemeVars(
                                workspace.themeVariables + mapOf(
                                    "--accent" to accentVar.trim(),
                                    "--bg" to bgVar.trim(),
                                    "--radius" to radiusVar.trim()
                                )
                            )
                        }
                    ) {
                        Text("Save Variables", fontSize = 12.sp)
                    }
                }
            }
        }

        // Snippet templates
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(
                onClick = {
                    syntax = HudCodeSyntax.CSS
                    codeText = """
                        searchBar {
                          position: bottom;
                          width: 96%;
                          height: 44px;
                          border-radius: 22px;
                          font-size: 14sp;
                          opacity: 0.98;
                        }
                        floatingToolbar {
                          visible: true;
                          border-radius: 24px;
                          opacity: 0.95;
                        }
                    """.trimIndent()
                    lastResult = null
                }
            ) {
                Text("Bottom Pill Sample", fontSize = 11.sp)
            }
            OutlinedButton(
                onClick = {
                    syntax = HudCodeSyntax.CSS
                    codeText = """
                        popup.mainMenu {
                          width: 92%;
                          border-radius: 24px;
                          padding: 16px;
                          gap: 8px;
                          opacity: 0.98;
                        }
                    """.trimIndent()
                    lastResult = null
                }
            ) {
                Text("Menu Popup Sample", fontSize = 11.sp)
            }
        }

        OutlinedTextField(
            value = codeText,
            onValueChange = {
                codeText = it
                lastResult = null
            },
            label = { Text(if (syntax == HudCodeSyntax.CSS) "CSS Layout Code" else "JSON Layout Code") },
            textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
            minLines = 10,
            maxLines = 18,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 210.dp)
                .testTag("hud_code_editor_input")
        )

        lastResult?.let { res ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (res.success) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                } else {
                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("hud_code_validation_banner")
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (res.success) {
                        Text(
                            text = "Valid configuration applied.",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        res.errors.take(4).forEach { err ->
                            Text(
                                text = "Line ${err.line}: ${err.message}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    res.warnings.take(3).forEach { warn ->
                        Text(
                            text = "Warning: $warn",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = {
                    lastResult = onApplyCode(codeText, editingDesktopProfile)
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("hud_code_apply_button")
            ) {
                Text("Validate & Apply")
            }
            OutlinedButton(
                onClick = onResetProfile,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Reset")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onExportConfigJson,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("hud_export_config_button")
            ) {
                Text("Export JSON", fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = onImportConfigJson,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("hud_import_config_button")
            ) {
                Text("Import JSON", fontSize = 12.sp)
            }
        }
        Spacer(Modifier.width(4.dp))
    }
}
