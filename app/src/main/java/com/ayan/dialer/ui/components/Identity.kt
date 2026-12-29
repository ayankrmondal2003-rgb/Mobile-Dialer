package com.ayan.dialer.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ayan.dialer.R
import com.ayan.dialer.ui.theme.DialerColors
import com.ayan.dialer.ui.theme.DialerType
import com.ayan.dialer.ui.theme.Dimens
import com.ayan.dialer.ui.theme.Glass
import com.ayan.dialer.ui.theme.Radii
import kotlin.math.abs

enum class PillTone { Neutral, Green }

/** "● INCOMING CALL", "● CALLING…" (neutral) and "● ACTIVE CALL" (green). */
@Composable
fun StatusPill(text: String, modifier: Modifier = Modifier, tone: PillTone = PillTone.Neutral) {
    val color = if (tone == PillTone.Green) DialerColors.Call else DialerColors.Secondary
    Row(
        modifier
            .widthIn(min = Dimens.PillMinWidth)
            .heightIn(min = Dimens.PillHeight)
            .lift(Radii.R24, Lift.Key)
            .then(
                if (tone == PillTone.Green) Modifier.background(Glass.GreenPillWash, Radii.R24).background(Glass.ChipGlass, Radii.R24)
                else Modifier.background(Glass.Surface, Radii.R24),
            )
            .border(1.dp, DialerColors.BorderKey, Radii.R24)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(6.dp).background(color, Radii.Round))
        DText(text.uppercase(), DialerType.Caption, color)
    }
}

/**
 * A person's avatar: the contact photo when there is one, otherwise initials on one of three
 * dark tints, or a phone for unknown numbers. Decorative: rows say the name. [border] is the
 * hairline ring Figma draws around list avatars.
 */
@Composable
fun Avatar(name: String?, size: Dp, modifier: Modifier = Modifier, photoUri: String? = null, border: Color? = DialerColors.BorderAvatar) {
    val ring = if (border != null) Modifier.border(1.dp, border, Radii.Round) else Modifier
    val photo = rememberContactPhoto(photoUri, with(LocalDensity.current) { size.roundToPx() })
    if (photo != null) {
        Image(
            photo, contentDescription = null, contentScale = ContentScale.Crop,
            modifier = modifier.size(size).clip(Radii.Round).then(ring).clearAndSetSemantics { },
        )
        return
    }
    Box(
        modifier
            .size(size)
            .background(Glass.AvatarTints[abs((name ?: "").hashCode()) % Glass.AvatarTints.size], Radii.Round)
            .then(ring)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        val initials = initialsOf(name)
        if (initials.isEmpty()) {
            DIcon(R.drawable.ic_call, DialerColors.Secondary, size * 0.45f)
        } else {
            // The avatar is a picture: its initials keep their size when the font size grows.
            // Figma: 12 sp Caption in a 44 dp avatar.
            val initialsSize = with(LocalDensity.current) { (size * (12f / 44f)).toSp() }
            DText(initials, DialerType.Caption.copy(fontSize = initialsSize, lineHeight = initialsSize * 1.33f, letterSpacing = 0.sp), DialerColors.Text)
        }
    }
}

internal fun initialsOf(name: String?): String {
    if (name.isNullOrBlank()) return ""
    val words = name.trim().split(Regex("\\s+")).filter { it.first().isLetter() }
    return when {
        words.isEmpty() -> ""
        words.size == 1 -> words[0].take(1).uppercase()
        else -> (words.first().take(1) + words.last().take(1)).uppercase()
    }
}

/** "Portrait rim": the glass ring around the caller on the calling and active-call screens. */
@Composable
fun PortraitRim(name: String?, outer: Dp, modifier: Modifier = Modifier, photoUri: String? = null) {
    Box(
        modifier.size(outer).glass(Radii.Round, Glass.Rim, DialerColors.BorderRim, Lift.Call),
        contentAlignment = Alignment.Center,
    ) { Avatar(name, outer - 10.dp, photoUri = photoUri, border = null) }
}

/** "Unknown caller medallion": a glass circle with a phone. */
@Composable
fun CallerMedallion(modifier: Modifier = Modifier) {
    Box(
        modifier.size(108.dp).glass(Radii.Round, Glass.Bar, DialerColors.BorderRim, Lift.Call),
        contentAlignment = Alignment.Center,
    ) { DIcon(R.drawable.ic_phone_large, DialerColors.Secondary, 39.dp) }
}

/** "Empty state emblem": a 76 dp raised glass tile with a 34 dp icon. */
@Composable
fun Emblem(@DrawableRes icon: Int, modifier: Modifier = Modifier) {
    Box(
        modifier.size(Dimens.Emblem).glass(Radii.R28, Glass.Raised, DialerColors.BorderCard, Lift.Raised),
        contentAlignment = Alignment.Center,
    ) { DIcon(icon, DialerColors.Secondary, Dimens.EmblemIcon) }
}

/** Accessibility label for a person: name, or the number when unknown. */
fun Modifier.describe(text: String): Modifier = clearAndSetSemantics { contentDescription = text }
