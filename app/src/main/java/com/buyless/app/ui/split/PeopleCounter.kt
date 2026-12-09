package com.buyless.app.ui.split

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.buyless.app.split.PartySize
import com.buyless.app.ui.theme.BColors

/**
 * "How many people?" card on the check-items screen, right after a scan.
 *
 * It exists so the table is set before the drag-and-drop board opens: the board then shows the right
 * number of bubbles straight away, and the user only has to name them instead of adding each one
 * through the drawer. The count includes "Me".
 */
@Composable
internal fun PeopleCounter(count: Int, onMinus: () -> Unit, onPlus: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(BColors.Surface)
            .border(1.dp, BColors.Border, RoundedCornerShape(18.dp))
            .padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Splitting between", style = MaterialTheme.typography.titleMedium)
            Text(
                when (count) {
                    1 -> "Just you"
                    2 -> "You and 1 other. Name them on the next step."
                    else -> "You and ${count - 1} others. Name them on the next step."
                },
                style = MaterialTheme.typography.bodySmall,
                color = BColors.Muted,
            )
        }
        CounterButton(Icons.Rounded.Remove, "One less person", enabled = count > PartySize.MIN, onClick = onMinus)
        // The number slides up when it grows and down when it shrinks, so each tap feels counted.
        AnimatedContent(
            targetState = count,
            transitionSpec = {
                val up = targetState > initialState
                (slideInVertically { if (up) it else -it } + fadeIn()) togetherWith (slideOutVertically { if (up) -it else it } + fadeOut())
            },
            label = "partySize",
            modifier = Modifier
                .widthIn(min = 44.dp)
                .semantics { liveRegion = LiveRegionMode.Polite; contentDescription = "$count people" },
        ) { n ->
            Text(
                "$n",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        CounterButton(Icons.Rounded.Add, "One more person", enabled = count < PartySize.MAX, onClick = onPlus)
    }
}

/** Round minus or plus button. Kept separate so both sides look and feel identical. */
@Composable
private fun CounterButton(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    FilledIconButton(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        enabled = enabled,
        shape = CircleShape,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = BColors.VioletSoft,
            contentColor = BColors.Violet,
            disabledContainerColor = BColors.Divider,
            disabledContentColor = BColors.Faint,
        ),
        modifier = Modifier.size(44.dp),
    ) { Icon(icon, contentDescription = label) }
}
