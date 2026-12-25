package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.PortalRole
import com.example.data.UserProfile
import com.example.ui.theme.BrassAccent
import com.example.ui.theme.CobaltAccent
import com.example.ui.theme.DashboardTheme
import com.example.ui.theme.EspressoPrimary
import com.example.ui.theme.ForestPrimary
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TerracottaAccent

@Composable
fun SettingsDialog(
    profile: UserProfile?,
    activeTheme: DashboardTheme,
    hasNotificationPermission: Boolean,
    onDismiss: () -> Unit,
    onSwitchRole: (PortalRole) -> Unit,
    onSelectTheme: (DashboardTheme) -> Unit,
    onToggleReminders: (Boolean) -> Unit,
    onToggleAutoReceipts: (Boolean) -> Unit,
    onToggleOverdueAlerts: (Boolean) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onLoadSamplePortfolio: () -> Unit,
    onSignOut: () -> Unit,
) {
    val activeRole = PortalRole.fromKey(profile?.activeView ?: PortalRole.LANDLORD.name)

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("Workspace & Theme", style = MaterialTheme.typography.titleLarge)
                        Text(
                            profile?.email?.ifBlank { profile.displayName } ?: "Signed in with Google",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "Close settings") }
                }

                // Role Switcher
                Text("Portal View", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PortalRole.entries.forEach { r ->
                        FilterChip(
                            selected = activeRole == r,
                            onClick = { onSwitchRole(r) },
                            label = { Text("${r.label} Portal") },
                            modifier = Modifier.testTag("switch_role_${r.name.lowercase()}"),
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Customized Dashboard Theme Picker
                Text("Dashboard Theme", style = MaterialTheme.typography.titleSmall)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DashboardTheme.entries.forEach { theme ->
                        val (swatchA, swatchB) = when (theme) {
                            DashboardTheme.FOREST_BRASS -> ForestPrimary to BrassAccent
                            DashboardTheme.OBSIDIAN_NIGHT -> ObsidianBg to GoldAccent
                            DashboardTheme.SLATE_INDIGO -> IndigoPrimary to CobaltAccent
                            DashboardTheme.TERRACOTTA_SAND -> EspressoPrimary to TerracottaAccent
                        }
                        val selected = activeTheme == theme
                        Surface(
                            onClick = { onSelectTheme(theme) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(
                                if (selected) 2.dp else 1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("theme_${theme.name.lowercase()}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Box(Modifier.size(22.dp).clip(CircleShape).background(swatchA))
                                    Box(Modifier.size(22.dp).clip(CircleShape).background(swatchB))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(theme.displayName, style = MaterialTheme.typography.titleSmall)
                                    Text(theme.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (selected) {
                                    Icon(Icons.Rounded.Check, contentDescription = "Selected theme", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Notification Preferences
                Text("Notifications & Automation", style = MaterialTheme.typography.titleSmall)
                if (!hasNotificationPermission) {
                    OutlinedButton(
                        onClick = onRequestNotificationPermission,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Enable Push Notifications")
                    }
                }
                PrefSwitchRow("Overdue Rent Alerts", profile?.overdueNotificationsEnabled ?: true, onToggleOverdueAlerts)
                PrefSwitchRow("Automated Payment Receipts", profile?.autoReceiptsEnabled ?: true, onToggleAutoReceipts)
                PrefSwitchRow("Scheduled Rent Reminders", profile?.autoRemindersEnabled ?: true, onToggleReminders)

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                OutlinedButton(
                    onClick = {
                        onLoadSamplePortfolio()
                        onDismiss()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Load Sample Portfolio Data")
                }

                OutlinedButton(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth().testTag("sign_out_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun PrefSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
