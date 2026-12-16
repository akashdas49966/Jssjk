package com.akash.desktopbrowser.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akash.desktopbrowser.adblock.TabAdBlockStats
import com.akash.desktopbrowser.hud.HudLayoutGeometry
import com.akash.desktopbrowser.hud.HudPopupId
import com.akash.desktopbrowser.hud.LocalHudProfile
import com.akash.desktopbrowser.hud.LocalHudWorkspace
import com.akash.desktopbrowser.ui.theme.AppIcons
import com.example.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SiteControlsBottomSheet(
    pageHost: String,
    isIncognito: Boolean,
    globalAdBlockEnabled: Boolean,
    siteAdBlockEnabled: Boolean,
    siteDarkModeOverride: String,
    siteAllowInsecureContent: Boolean = false,
    siteDesktopModeOverride: String = "AUTO",
    siteJavaScriptOverride: String = "AUTO",
    siteLoadImagesOverride: String = "AUTO",
    sitePopupsOverride: String = "AUTO",
    siteSoundOverride: String = "AUTO",
    siteAutoDownloadsOverride: String = "AUTO",
    siteThirdPartyCookiesOverride: String = "AUTO",
    tabStats: TabAdBlockStats,
    onToggleSiteAdBlock: (Boolean) -> Unit,
    onSelectSiteThemeOverride: (String) -> Unit,
    onToggleAllowInsecureContent: (Boolean) -> Unit = {},
    onSelectSiteDesktopOverride: (String) -> Unit = {},
    onSelectSiteJsOverride: (String) -> Unit = {},
    onSelectSiteImagesOverride: (String) -> Unit = {},
    onSelectSitePopupsOverride: (String) -> Unit = {},
    onSelectSiteSoundOverride: (String) -> Unit = {},
    onSelectSiteAutoDownloadsOverride: (String) -> Unit = {},
    onSelectSiteThirdPartyCookiesOverride: (String) -> Unit = {},
    onOpenSitePermissions: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val hostLabel = pageHost.ifBlank { "Homepage (about:home)" }
    val domainEntries = tabStats.blockedDomains.entries
        .sortedByDescending { it.value }
        .take(25)

    val popupCfg = LocalHudProfile.current.popup(HudPopupId.SITE_SHIELD)
    val workspace = LocalHudWorkspace.current
    val sheetBg = HudLayoutGeometry.parseHexColorOrNull(popupCfg.backgroundHex, workspace.themeVariables)
        ?: MaterialTheme.colorScheme.surface

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = sheetBg,
        shape = RoundedCornerShape(topStart = popupCfg.cornerRadiusDp.dp, topEnd = popupCfg.cornerRadiusDp.dp),
        sheetMaxWidth = popupCfg.maxWidthDp.coerceIn(320, 760).dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = AppIcons.Shield(),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.site_controls_title),
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    )
                    Text(
                        text = hostLabel,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (isIncognito) {
                Text(
                    text = "Incognito protection active: ads & trackers are blocked using cached rules; per-tab counts are kept in memory only.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (siteAdBlockEnabled && globalAdBlockEnabled) {
                                stringResource(R.string.adblock_site_blocked)
                            } else {
                                stringResource(R.string.adblock_site_allowed)
                            },
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = stringResource(R.string.adblock_blocked_count, tabStats.blockedCount),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Switch(
                        checked = siteAdBlockEnabled,
                        enabled = pageHost.isNotBlank() && globalAdBlockEnabled,
                        onCheckedChange = onToggleSiteAdBlock,
                        modifier = Modifier.testTag("site_adblock_switch")
                    )
                }
            }

            if (pageHost.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Page Dark Mode Override", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = siteDarkModeOverride == "AUTO",
                            onClick = { onSelectSiteThemeOverride("AUTO") },
                            label = { Text(stringResource(R.string.site_theme_auto)) }
                        )
                        FilterChip(
                            selected = siteDarkModeOverride == "DARK",
                            onClick = { onSelectSiteThemeOverride("DARK") },
                            label = { Text(stringResource(R.string.site_theme_dark)) }
                        )
                        FilterChip(
                            selected = siteDarkModeOverride == "LIGHT",
                            onClick = { onSelectSiteThemeOverride("LIGHT") },
                            label = { Text(stringResource(R.string.site_theme_light)) }
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Site View Mode", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = siteDesktopModeOverride == "AUTO",
                            onClick = { onSelectSiteDesktopOverride("AUTO") },
                            label = { Text("Default") }
                        )
                        FilterChip(
                            selected = siteDesktopModeOverride == "DESKTOP",
                            onClick = { onSelectSiteDesktopOverride("DESKTOP") },
                            label = { Text("Desktop") }
                        )
                        FilterChip(
                            selected = siteDesktopModeOverride == "MOBILE",
                            onClick = { onSelectSiteDesktopOverride("MOBILE") },
                            label = { Text("Mobile") }
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("JavaScript for This Site", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = siteJavaScriptOverride == "AUTO",
                            onClick = { onSelectSiteJsOverride("AUTO") },
                            label = { Text("Default") }
                        )
                        FilterChip(
                            selected = siteJavaScriptOverride == "ALLOW",
                            onClick = { onSelectSiteJsOverride("ALLOW") },
                            label = { Text("Allow") }
                        )
                        FilterChip(
                            selected = siteJavaScriptOverride == "BLOCK",
                            onClick = { onSelectSiteJsOverride("BLOCK") },
                            label = { Text("Block") }
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Third-Party Cookies for This Site", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = siteThirdPartyCookiesOverride == "AUTO",
                            onClick = { onSelectSiteThirdPartyCookiesOverride("AUTO") },
                            label = { Text("Default") },
                            modifier = Modifier.testTag("site_3pcookies_auto")
                        )
                        FilterChip(
                            selected = siteThirdPartyCookiesOverride == "ALLOW",
                            onClick = { onSelectSiteThirdPartyCookiesOverride("ALLOW") },
                            label = { Text("Allow") },
                            modifier = Modifier.testTag("site_3pcookies_allow")
                        )
                        FilterChip(
                            selected = siteThirdPartyCookiesOverride == "BLOCK",
                            onClick = { onSelectSiteThirdPartyCookiesOverride("BLOCK") },
                            label = { Text("Block") },
                            modifier = Modifier.testTag("site_3pcookies_block")
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Images for This Site", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = siteLoadImagesOverride == "AUTO",
                            onClick = { onSelectSiteImagesOverride("AUTO") },
                            label = { Text("Default") }
                        )
                        FilterChip(
                            selected = siteLoadImagesOverride == "ALLOW",
                            onClick = { onSelectSiteImagesOverride("ALLOW") },
                            label = { Text("Load") }
                        )
                        FilterChip(
                            selected = siteLoadImagesOverride == "BLOCK",
                            onClick = { onSelectSiteImagesOverride("BLOCK") },
                            label = { Text("Block") }
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Pop-ups & Redirects", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = sitePopupsOverride == "AUTO",
                            onClick = { onSelectSitePopupsOverride("AUTO") },
                            label = { Text("Default") },
                            modifier = Modifier.testTag("site_popups_auto")
                        )
                        FilterChip(
                            selected = sitePopupsOverride == "ALLOW",
                            onClick = { onSelectSitePopupsOverride("ALLOW") },
                            label = { Text("Allow") },
                            modifier = Modifier.testTag("site_popups_allow")
                        )
                        FilterChip(
                            selected = sitePopupsOverride == "BLOCK",
                            onClick = { onSelectSitePopupsOverride("BLOCK") },
                            label = { Text("Block") },
                            modifier = Modifier.testTag("site_popups_block")
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Sound for This Site", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = siteSoundOverride == "AUTO",
                            onClick = { onSelectSiteSoundOverride("AUTO") },
                            label = { Text("Default") },
                            modifier = Modifier.testTag("site_sound_auto")
                        )
                        FilterChip(
                            selected = siteSoundOverride == "ALLOW",
                            onClick = { onSelectSiteSoundOverride("ALLOW") },
                            label = { Text("Allow") },
                            modifier = Modifier.testTag("site_sound_allow")
                        )
                        FilterChip(
                            selected = siteSoundOverride == "BLOCK",
                            onClick = { onSelectSiteSoundOverride("BLOCK") },
                            label = { Text("Mute") },
                            modifier = Modifier.testTag("site_sound_block")
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Automatic Downloads", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = siteAutoDownloadsOverride == "AUTO",
                            onClick = { onSelectSiteAutoDownloadsOverride("AUTO") },
                            label = { Text("Default") },
                            modifier = Modifier.testTag("site_autodownload_auto")
                        )
                        FilterChip(
                            selected = siteAutoDownloadsOverride == "ASK",
                            onClick = { onSelectSiteAutoDownloadsOverride("ASK") },
                            label = { Text("Ask") },
                            modifier = Modifier.testTag("site_autodownload_ask")
                        )
                        FilterChip(
                            selected = siteAutoDownloadsOverride == "ALLOW",
                            onClick = { onSelectSiteAutoDownloadsOverride("ALLOW") },
                            label = { Text("Allow") },
                            modifier = Modifier.testTag("site_autodownload_allow")
                        )
                        FilterChip(
                            selected = siteAutoDownloadsOverride == "BLOCK",
                            onClick = { onSelectSiteAutoDownloadsOverride("BLOCK") },
                            label = { Text("Block") },
                            modifier = Modifier.testTag("site_autodownload_block")
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Allow insecure mixed content", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                            Text(
                                "Blocked by default. Enable only if trusted HTTP subresources are missing.",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Switch(
                            checked = siteAllowInsecureContent,
                            onCheckedChange = onToggleAllowInsecureContent,
                            modifier = Modifier.testTag("site_allow_insecure_switch")
                        )
                    }
                }
            }

            HorizontalDivider()

            Text(
                text = "Blocked Domains on This Tab (${tabStats.blockedDomains.size})",
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp
            )

            if (domainEntries.isEmpty()) {
                Text(
                    text = "No blocked tracker or ad domains recorded on this tab yet.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.secondary
                )
            } else {
                Column {
                    domainEntries.forEach { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = AppIcons.Block(),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = entry.key,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${entry.value}x",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    onDismiss()
                    onOpenSitePermissions()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("site_controls_all_permissions_button")
            ) {
                Icon(AppIcons.Security(), contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("All Site Settings & Permissions")
            }

            OutlinedButton(
                onClick = {
                    onDismiss()
                    onOpenSettings()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(AppIcons.Tune(), contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Configure Filter Lists & Privacy Settings")
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}

