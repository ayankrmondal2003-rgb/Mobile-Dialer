package com.ayan.dialer.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ayan.dialer.ui.theme.DialerColors
import com.ayan.dialer.ui.theme.DialerType

/**
 * "Empty recents" / "Empty contacts": an emblem, a title and a line of explanation, centred in
 * the space it's given. Also used when access is off or a search finds nothing; any button
 * belongs to the screen (Figma puts "Add contact" above the tab bar).
 */
@Composable
fun EmptyState(@DrawableRes icon: Int, title: String, body: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(bottom = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        Emblem(icon)
        Spacer(Modifier.height(4.dp))
        DText(title, DialerType.Name, DialerColors.Text, Modifier.semantics { heading() }, maxLines = Int.MAX_VALUE, align = TextAlign.Center)
        DText(body, DialerType.Details, DialerColors.Secondary, maxLines = Int.MAX_VALUE, align = TextAlign.Center)
    }
}
