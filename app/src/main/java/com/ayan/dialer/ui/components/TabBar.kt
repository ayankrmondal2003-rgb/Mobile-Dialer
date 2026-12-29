package com.ayan.dialer.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.LayoutDirection
import com.ayan.dialer.ui.theme.LocalReducedMotion
import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ayan.dialer.ui.theme.DialerColors
import com.ayan.dialer.ui.theme.DialerType
import com.ayan.dialer.ui.theme.Dimens
import com.ayan.dialer.ui.theme.Glass
import com.ayan.dialer.ui.theme.Radii

private val TabGap = 8.dp

data class TabItem(val key: String, val label: String, @DrawableRes val icon: Int)

/**
 * "Tab bar": a 62 dp glass bar with three 48 dp tabs. The selected tab gets the green wash,
 * a green border and a green icon and label.
 */
@Composable
fun TabBar(items: List<TabItem>, selectedKey: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    // The green pill slides to the chosen tab. Read only while drawing, so nothing recomposes.
    val index = items.indexOfFirst { it.key == selectedKey }
    var last by remember { mutableIntStateOf(index.coerceAtLeast(0)) }
    if (index >= 0) last = index
    val reduced = LocalReducedMotion.current
    val pill = animateFloatAsState(last.toFloat(), if (reduced) snap() else spring(0.82f, Spring.StiffnessMediumLow), label = "tab")
    Row(
        modifier
            .fillMaxWidth()
            .glass(Radii.R28, Glass.Bar, DialerColors.BorderKey, Lift.Bar)
            .padding(Dimens.TabBarPadding)
            .drawBehind {
                val gap = TabGap.toPx()
                val width = (size.width - gap * (items.size - 1)) / items.size
                val at = if (layoutDirection == LayoutDirection.Rtl) items.size - 1 - pill.value else pill.value
                val line = 1.dp.toPx()
                translate(left = at * (width + gap)) {
                    drawOutline(Radii.R20.createOutline(Size(width, size.height), layoutDirection, this), Glass.TabSelected)
                    translate(line / 2, line / 2) {
                        drawOutline(Radii.R20.createOutline(Size(width - line, size.height - line), layoutDirection, this), DialerColors.TabSelectedBorder, style = Stroke(line))
                    }
                }
            }
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(TabGap),
    ) {
        items.forEach { item ->
            val selected = item.key == selectedKey
            val source = remember { MutableInteractionSource() }
            val color by animateColorAsState(if (selected) DialerColors.Call else DialerColors.Secondary, if (reduced) snap() else tween(200), label = "tabColor")
            Column(
                Modifier
                    .weight(1f)
                    .heightIn(min = Dimens.TabHeight)
                    .pressFeedback(source, 0.96f)
                    .clickable(source, indication = null, role = Role.Tab) { onSelect(item.key) }
                    .semantics { this.selected = selected }
                    .padding(vertical = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
            ) {
                DIcon(item.icon, color, 24.dp)
                // Shrinks at large font sizes rather than cutting "Contacts" short.
                DText(item.label, DialerType.Caption, color, Modifier.padding(horizontal = 2.dp), minSize = 7.sp)
            }
        }
    }
}
