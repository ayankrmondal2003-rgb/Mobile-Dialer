package com.ayan.dialer.ui.components

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.lerp
import com.ayan.dialer.ui.theme.animateOn
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ayan.dialer.R
import com.ayan.dialer.ui.theme.DialerColors
import com.ayan.dialer.ui.theme.DialerType
import com.ayan.dialer.ui.theme.Dimens
import com.ayan.dialer.ui.theme.Glass
import com.ayan.dialer.ui.theme.Radii

/** The same colour, [by] times as opaque. */
private fun Color.fade(by: Float) = copy(alpha = alpha * by)

/** How a button is drawn: fill, border, shadow, shape, minimum height and content colour. */
class ButtonLook(
    val fill: Brush,
    val border: Color,
    val lift: Lift,
    val shape: Shape,
    val height: Dp,
    val content: Color,
    val iconTint: Color = content,
    val iconSize: Dp = 22.dp,
)

object ButtonLooks {
    private val full = RoundedCornerShape(percent = 50)

    /** Keypad "Call", details "Call": green pill. */
    val Call = ButtonLook(SolidColor(DialerColors.Call), DialerColors.BorderAction, Lift.Action, Radii.R28, Dimens.CallButtonHeight, DialerColors.OnAction)

    /** Details "Message": blue pill. */
    val Message = ButtonLook(SolidColor(DialerColors.Message), DialerColors.BorderAction, Lift.Action, Radii.R28, Dimens.CallButtonHeight, DialerColors.OnAction)

    /** "End call": full-width salmon pill. */
    val End = ButtonLook(SolidColor(DialerColors.End), DialerColors.BorderStrong, Lift.Call, full, Dimens.EndHeight, DialerColors.OnAction)

    /** "Answer" when Settings > Incoming call gesture is "Single tap". */
    val Answer = ButtonLook(SolidColor(DialerColors.Call), DialerColors.BorderStrong, Lift.Call, full, Dimens.EndHeight, DialerColors.OnAction)

    /** "Add contact", "Allow access": raised glass. */
    val Raised = ButtonLook(Glass.Raised, DialerColors.BorderCard, Lift.Raised, Radii.R28, Dimens.CallButtonHeight, DialerColors.Text, iconSize = 20.dp)

    /** Incoming "Quick reply", "Silence", "Block", "Save". */
    val Utility = ButtonLook(Glass.Bar, DialerColors.BorderRim, Lift.Call, Radii.R16, Dimens.UtilityHeight, DialerColors.Text, DialerColors.Secondary, 19.dp)
}

/**
 * A labelled button: icon + text centred in a [ButtonLook]. Disabled buttons (features that come
 * in a later phase) are dimmed, and TalkBack reads them as unavailable.
 */
@Composable
fun ActionButton(
    label: String,
    @DrawableRes icon: Int?,
    look: ButtonLook,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val source = remember { MutableInteractionSource() }
    Row(
        modifier
            .heightIn(min = look.height)
            .pressFeedback(source, 0.97f)
            .alpha(if (enabled) 1f else 0.45f)
            .glass(look.shape, look.fill, look.border, look.lift)
            .clickable(source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) DIcon(icon, look.iconTint, look.iconSize)
        // A one-word label shrinks rather than break mid-word ("Ans|wer"); longer ones may wrap.
        DText(label, DialerType.Action, look.content, Modifier.weight(1f, fill = false), maxLines = if (' ' in label.trim()) 2 else 1, minSize = 10.sp)
    }
}

/** An [ActionButton] that needs a second tap within 3 seconds, when it reads [confirm]. */
@Composable
fun ConfirmButton(
    label: String,
    confirm: String,
    @DrawableRes icon: Int?,
    look: ButtonLook,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var asking by remember { mutableStateOf(false) }
    if (asking) LaunchedEffect(Unit) {
        delay(3_000)
        asking = false
    }
    ActionButton(if (asking) confirm else label, icon, look, { if (asking) { asking = false; onClick() } else asking = true }, modifier, enabled)
}

enum class RoundStyle { Raised, Call, Message, Header }

/**
 * A 48 dp icon button: [RoundStyle.Raised] (delete, back), the green and blue row buttons, and
 * the in-call header's "Hide keypad".
 */
@Composable
fun RoundIconButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: RoundStyle = RoundStyle.Raised,
    onLongClick: (() -> Unit)? = null,
) {
    val source = remember { MutableInteractionSource() }
    val look = when (style) {
        RoundStyle.Raised -> Modifier.glass(Radii.Round, Glass.Raised, DialerColors.BorderCard, Lift.Raised)
        RoundStyle.Call -> Modifier.glass(Radii.R20, SolidColor(DialerColors.CallButtonFill), DialerColors.CallButtonBorder, Lift.Key)
        RoundStyle.Message -> Modifier.glass(Radii.R20, SolidColor(DialerColors.MessageButtonFill), DialerColors.MessageButtonBorder, Lift.Key)
        RoundStyle.Header -> Modifier.glass(Radii.R16, Glass.Bar, DialerColors.BorderRim, Lift.Call)
    }
    val (tint, iconSize) = when (style) {
        RoundStyle.Raised -> DialerColors.Text to 21.dp
        RoundStyle.Call -> DialerColors.Call to Dimens.RowIcon
        RoundStyle.Message -> DialerColors.Message to Dimens.RowIcon
        RoundStyle.Header -> DialerColors.Text to 23.dp
    }
    Box(
        modifier
            .sizeIn(minWidth = Dimens.MinTouch, minHeight = Dimens.MinTouch)
            .pressFeedback(source, 0.92f)
            .then(look)
            .combinedClickableNoRipple(source, onClick, onLongClick, Role.Button)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) { DIcon(icon, tint, iconSize) }
}

/**
 * Active-call control (Mute, Keypad, Speaker, Hold, Add call, More): a 70 dp glass key with an
 * icon over a caption. When [checked] it turns light with dark content, like the selected SIM
 * segment in Figma, so on/off never depends on colour alone; TalkBack hears "On" / "Off".
 */
@Composable
fun CallControl(
    label: String,
    @DrawableRes icon: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    checked: Boolean? = null,
    onState: String = "",
    offState: String = "",
    enabled: Boolean = true,
) {
    val source = remember { MutableInteractionSource() }
    val on = checked == true
    val fill by animateOn(on)
    val content = lerp(DialerColors.Text, DialerColors.OnAction, fill)
    Column(
        modifier
            .heightIn(min = Dimens.ControlHeight)
            .pressFeedback(source, 0.95f)
            .alpha(if (enabled) 1f else 0.45f)
            .lift(Radii.R20, Lift.Key)
            .background(Glass.Surface, Radii.R20, alpha = 1f - fill)
            .background(DialerColors.Text.copy(alpha = fill), Radii.R20)
            .border(1.dp, DialerColors.BorderKey.fade(1f - fill), Radii.R20)
            .clickable(source, indication = null, enabled = enabled, role = if (checked != null) Role.Switch else Role.Button, onClick = onClick)
            .semantics { if (checked != null) stateDescription = if (on) onState else offState }
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
    ) {
        DIcon(icon, content, 24.dp)
        // Large font sizes: shrink, then wrap, rather than cut a label like "Bluetooth" short.
        DText(label, DialerType.Caption, content, Modifier.padding(horizontal = 4.dp), minSize = 7.sp, align = TextAlign.Center)
    }
}

/** Recents "All" / "Missed": 104 × 48 glass; selected is green-washed with green text. */
@Composable
fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit, selectedState: String, modifier: Modifier = Modifier) {
    val source = remember { MutableInteractionSource() }
    val on by animateOn(selected)
    Box(
        modifier
            .widthIn(min = Dimens.ChipWidth)
            .heightIn(min = Dimens.MinTouch)
            .pressFeedback(source)
            .lift(Radii.Chip, Lift.Key)
            .background(Glass.Surface, Radii.Chip, alpha = 1f - on)
            .background(Glass.GreenWash, Radii.Chip, alpha = on)
            .background(Glass.ChipGlass, Radii.Chip, alpha = on)
            .border(1.dp, DialerColors.BorderKey, Radii.Chip)
            .clickable(source, indication = null, role = Role.Tab, onClick = onClick)
            .semantics { stateDescription = if (selected) selectedState else "" }
            // The chip's minimum width sets its size; small side padding leaves room for large text.
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        // One-word labels shrink at large font sizes instead of breaking.
        DText(label, DialerType.Action, lerp(DialerColors.Text, DialerColors.Call, on), maxLines = 1, minSize = 9.sp)
    }
}

/** A small green-washed button for inline actions ("Allow", "Set"), in a 48 dp touch area. */
@Composable
fun SmallButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val source = remember { MutableInteractionSource() }
    Box(
        modifier.heightIn(min = Dimens.MinTouch).clickable(source, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .heightIn(min = 36.dp)
                .pressFeedback(source)
                .background(Glass.GreenWash, Radii.R20)
                .background(Glass.ChipGlass, Radii.R20)
                .border(1.dp, DialerColors.BorderKey, Radii.R20)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) { DText(label, DialerType.Action, DialerColors.Call, minSize = 10.sp) }
    }
}

/** [SmallButton]'s look with an icon instead of a word (48 dp touch target, 36 dp drawn). */
@Composable
fun SmallIconButton(@DrawableRes icon: Int, contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val source = remember { MutableInteractionSource() }
    Box(
        modifier.size(Dimens.MinTouch)
            .clickable(source, indication = null, role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(36.dp)
                .pressFeedback(source)
                .background(Glass.GreenWash, Radii.R20)
                .background(Glass.ChipGlass, Radii.R20)
                .border(1.dp, DialerColors.BorderKey, Radii.R20),
            contentAlignment = Alignment.Center,
        ) { DIcon(icon, DialerColors.Call, 18.dp) }
    }
}

/** "→ Swipe right to call … Swipe left to message ←" above the contact list. */
@Composable
fun SwipeGuide(callLabel: String, messageLabel: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            DIcon(R.drawable.ic_arrow_right, DialerColors.Call, 14.dp)
            DText(callLabel, DialerType.Caption, DialerColors.Call, Modifier.weight(1f, fill = false), maxLines = 2)
        }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
            DText(messageLabel, DialerType.Caption, DialerColors.Secondary, Modifier.weight(1f, fill = false), maxLines = 2, align = TextAlign.End)
            DIcon(R.drawable.ic_arrow_left, DialerColors.Message, 14.dp)
        }
    }
}

/** "Search contacts" field shell; the text field goes in [content]. */
@Composable
fun SearchField(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Row(
        modifier.fillMaxWidth().heightIn(min = Dimens.SearchHeight)
            .glass(Radii.Search, border = DialerColors.BorderCard, lift = Lift.Card)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DIcon(R.drawable.ic_search, DialerColors.Secondary, 21.dp)
        Box(Modifier.weight(1f)) { content() }
    }
}

/**
 * "SIM choice" on Contact details: a 64 dp glass track holding equal 48 dp segments; the chosen
 * one is filled with the text colour. Tapping the chosen one again clears the choice. [perRow]
 * puts the segments on more than one line (many options at large font sizes).
 */
@Composable
fun SegmentedChoice(
    options: List<Pair<String, String>>,
    selectedId: String?,
    onSelect: (String?) -> Unit,
    selectedState: String,
    modifier: Modifier = Modifier,
    perRow: Int = options.size,
) {
    Column(
        modifier.fillMaxWidth().heightIn(min = 64.dp)
            .glass(Radii.R22, border = DialerColors.BorderCard, lift = Lift.Card)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.chunked(perRow.coerceAtLeast(1)).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                SegmentRow(row, selectedId, onSelect, selectedState)
            }
        }
    }
}

@Composable
private fun RowScope.SegmentRow(options: List<Pair<String, String>>, selectedId: String?, onSelect: (String?) -> Unit, selectedState: String) {
    options.forEach { (id, label) ->
        val selected = id == selectedId
        val on by animateOn(selected)
        val source = remember { MutableInteractionSource() }
        Box(
            Modifier.weight(1f).heightIn(min = Dimens.MinTouch)
                .pressFeedback(source)
                .background(DialerColors.Text.copy(alpha = on), Radii.R20)
                .border(1.dp, DialerColors.BorderSegment.fade(1f - on), Radii.R20)
                .clickable(source, indication = null, role = Role.RadioButton) { onSelect(if (selected) null else id) }
                .semantics { stateDescription = if (selected) selectedState else "" },
            contentAlignment = Alignment.Center,
        ) {
            DText(label, DialerType.Action, lerp(DialerColors.Text, DialerColors.OnAction, on), maxLines = 1, minSize = 9.sp)
        }
    }
}
