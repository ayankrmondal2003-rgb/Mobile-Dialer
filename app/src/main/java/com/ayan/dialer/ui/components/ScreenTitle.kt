package com.ayan.dialer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ayan.dialer.R
import com.ayan.dialer.ui.theme.DialerColors
import com.ayan.dialer.ui.theme.DialerType

/**
 * The big title at the top of each tab ("Phone glass/Title"). It shrinks to fit (down to 28 sp)
 * rather than clipping at large font sizes. [onSettings] adds the Settings button beside it;
 * [onLongPress] is used only by debug tools.
 */
@Composable
fun ScreenTitle(title: String, modifier: Modifier = Modifier, onLongPress: (() -> Unit)? = null, onSettings: (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        TitleText(title, onLongPress, Modifier.weight(1f))
        if (onSettings != null) RoundIconButton(R.drawable.ic_settings, stringResource(R.string.settings_title), onSettings)
    }
}

@Composable
private fun TitleText(title: String, onLongPress: (() -> Unit)?, modifier: Modifier) {
    val source = remember { MutableInteractionSource() }
    DText(
        title, DialerType.Title, DialerColors.Text,
        modifier
            .then(if (onLongPress != null) Modifier.combinedClickableNoRipple(source, onClick = {}, onLongClick = onLongPress) else Modifier)
            .semantics { heading() },
        minSize = 28.sp,
    )
}

/** "Profile navigation": a raised round Back button and a small label ("Contact details"). */
@Composable
fun BackHeader(label: String, onBack: () -> Unit, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        RoundIconButton(R.drawable.ic_back, stringResource(R.string.cd_back), onBack)
        DText(label, DialerType.Action, DialerColors.Secondary, Modifier.weight(1f).semantics { heading() }, maxLines = 2)
        trailing?.invoke()
    }
}

/** A section label: "Today", "Favourites", "Recent calls". */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    DText(text, DialerType.Action, DialerColors.Secondary, modifier.semantics { heading() }, maxLines = 2)
}

private val LetterLine = Brush.horizontalGradient(listOf(DialerColors.BorderKey, Color.Transparent))

/** The letter above each group in Contacts: "A" and a hairline that fades out to the right. */
@Composable
fun LetterHeading(letter: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        DText(letter, DialerType.Name, DialerColors.Text, Modifier.semantics { heading() })
        Box(Modifier.weight(1f).height(1.dp).background(LetterLine))
    }
}
