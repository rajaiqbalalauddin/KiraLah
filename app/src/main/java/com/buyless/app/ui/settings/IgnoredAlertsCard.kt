package com.buyless.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.buyless.app.data.repo.IgnoredAlert
import com.buyless.app.ui.components.IconDot
import com.buyless.app.ui.theme.BColors

/**
 * Settings > Ignored alerts: what "Always ignore" in Quick check has hidden, with a way to undo each.
 * Folded by default so a long list never pushes the rest of Settings down.
 */
@Composable
fun IgnoredAlertsCard(alerts: List<IgnoredAlert>, onStopIgnoring: (String) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(BColors.Surface)
            .border(1.dp, BColors.Border, RoundedCornerShape(18.dp)),
    ) {
        Row(
            Modifier.fillMaxWidth().clickable { open = !open }.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconDot(Icons.Rounded.NotificationsOff, BColors.Lavender, BColors.Muted, size = 40.dp, iconSize = 20.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Ignored alerts", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (alerts.size == 1) "1 kind of alert is skipped" else "${alerts.size} kinds of alerts are skipped",
                    style = MaterialTheme.typography.bodySmall,
                    color = BColors.Muted,
                )
            }
            Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = if (open) "Hide list" else "Show list", tint = BColors.Muted)
        }
        if (open) {
            Column(Modifier.padding(start = 14.dp, end = 6.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                alerts.sortedByDescending { it.addedAt }.forEach { alert ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                            Text(alert.label, style = MaterialTheme.typography.titleSmall)
                            Text(alert.sample, style = MaterialTheme.typography.bodySmall, color = BColors.Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        TextButton(onClick = { onStopIgnoring(alert.fingerprint) }) { Text("Stop ignoring", color = BColors.Violet) }
                    }
                }
            }
        }
    }
}
