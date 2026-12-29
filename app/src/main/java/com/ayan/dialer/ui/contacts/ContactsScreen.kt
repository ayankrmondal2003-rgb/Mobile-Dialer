package com.ayan.dialer.ui.contacts

import androidx.compose.ui.unit.Dp
import com.ayan.dialer.ui.components.FloatingHeader
import com.ayan.dialer.ui.components.fadingEdges
import com.ayan.dialer.ui.theme.glide
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ayan.dialer.R
import com.ayan.dialer.data.sample.SampleData
import com.ayan.dialer.domain.Grouping
import com.ayan.dialer.model.Contact
import com.ayan.dialer.ui.ListStatus
import com.ayan.dialer.ui.components.ActionButton
import com.ayan.dialer.ui.components.Avatar
import com.ayan.dialer.ui.components.ButtonLooks
import com.ayan.dialer.ui.components.ContactRow
import com.ayan.dialer.ui.components.DText
import com.ayan.dialer.ui.components.EmptyState
import com.ayan.dialer.ui.components.LetterHeading
import com.ayan.dialer.ui.components.Lift
import com.ayan.dialer.ui.components.ScreenTitle
import com.ayan.dialer.ui.components.SearchField
import com.ayan.dialer.ui.components.SectionLabel
import com.ayan.dialer.ui.components.SwipeGuide
import com.ayan.dialer.ui.components.glass
import com.ayan.dialer.ui.components.pressFeedback
import com.ayan.dialer.ui.components.rememberRowLabels
import com.ayan.dialer.ui.theme.DialerColors
import com.ayan.dialer.ui.theme.DialerType
import com.ayan.dialer.ui.theme.Dimens
import com.ayan.dialer.ui.theme.Radii
import com.ayan.dialer.ui.theme.ScreenPreview

/** Figma "03 Contacts" and "11 Contacts · Empty". */
@Composable
fun ContactsScreen(
    state: ContactsUiState,
    onQuery: (String) -> Unit,
    onCall: (Contact) -> Unit,
    onMessage: (Contact) -> Unit,
    onOpen: (Contact) -> Unit,
    onAdd: () -> Unit,
    showSwipeGuide: Boolean,
    modifier: Modifier = Modifier,
    onSwiped: () -> Unit = {},
    /** Asks for the contacts permission (or opens Settings when Android won't ask again). */
    onAllow: () -> Unit = {},
    accessBlocked: Boolean = false,
    /** Opens Settings (the gear beside the title). */
    onSettings: (() -> Unit)? = null,
    /** Height of the floating tab bar over the bottom of this screen. */
    bottomBar: Dp = 0.dp,
) {
    val searchState = rememberTextFieldState(state.query)
    LaunchedEffect(searchState) { snapshotFlow { searchState.text.toString() }.collect(onQuery) }
    val sides = modifier.fillMaxSize().padding(start = Dimens.ScreenH, end = Dimens.ScreenH, top = Dimens.ScreenTop)
    if (state.status != ListStatus.Ready) {
        Column(sides.padding(bottom = bottomBar)) {
            ScreenTitle(stringResource(R.string.tab_contacts), onSettings = onSettings)
            Spacer(Modifier.height(Dimens.BelowTitle))
            if (state.status == ListStatus.NoAccess) {
                EmptyState(
                    R.drawable.ic_contacts_large,
                    stringResource(R.string.contacts_noaccess_title),
                    stringResource(if (accessBlocked) R.string.contacts_blocked_body else R.string.contacts_noaccess_body),
                    Modifier.weight(1f),
                )
                BottomButton(stringResource(if (accessBlocked) R.string.action_open_settings else R.string.action_allow_access), null, onAllow)
            }
        }
        return
    }
    FloatingHeader(
        sides,
        header = {
            Column {
                ScreenTitle(stringResource(R.string.tab_contacts), onSettings = onSettings)
                Spacer(Modifier.height(Dimens.BelowTitle))
                Search(searchState)
            }
        },
    ) { headerHeight ->
        if (state.total == 0) {
            Column(Modifier.fillMaxSize().padding(top = headerHeight, bottom = bottomBar)) {
                EmptyState(
                    R.drawable.ic_contacts_large,
                    stringResource(R.string.contacts_empty_title),
                    stringResource(R.string.contacts_empty_body),
                    Modifier.weight(1f),
                )
                BottomButton(stringResource(R.string.action_add_contact), R.drawable.ic_plus, onAdd)
            }
        } else {
            ContactList(state, showSwipeGuide, onCall, onMessage, onOpen, onSwiped, headerHeight, bottomBar)
        }
    }
}

@Composable
private fun ColumnScope.BottomButton(label: String, icon: Int?, onClick: () -> Unit) {
    Spacer(Modifier.height(4.dp))
    ActionButton(label, icon, ButtonLooks.Raised, onClick, Modifier.fillMaxWidth())
    Spacer(Modifier.height(Dimens.AboveTabBar))
}

@Composable
private fun Search(searchState: TextFieldState) {
    val focus = LocalFocusManager.current
    val hint = stringResource(R.string.contacts_search_hint)
    SearchField {
        BasicTextField(
            state = searchState,
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = DialerType.Details.copy(color = DialerColors.Text),
            cursorBrush = SolidColor(DialerColors.Call),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            onKeyboardAction = { focus.clearFocus() },
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = hint },
            decorator = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (searchState.text.isEmpty()) DText(hint, DialerType.Details, DialerColors.Secondary)
                    inner()
                }
            },
        )
    }
}

@Composable
private fun ContactList(
    state: ContactsUiState,
    showSwipeGuide: Boolean,
    onCall: (Contact) -> Unit,
    onMessage: (Contact) -> Unit,
    onOpen: (Contact) -> Unit,
    onSwiped: () -> Unit,
    headerHeight: Dp,
    bottomBar: Dp,
) {
    val labels = rememberRowLabels()
    LazyColumn(
        Modifier.fillMaxSize().fadingEdges(headerHeight, bottomBar),
        contentPadding = PaddingValues(top = headerHeight + 13.dp, bottom = bottomBar + Dimens.AboveTabBar),
    ) {
        if (state.favourites.isNotEmpty()) {
            item(key = "favourites") {
                Column(Modifier.glide(this)) {
                    SectionLabel(stringResource(R.string.contacts_favourites), Modifier.padding(bottom = 8.dp))
                    Favourites(state.favourites, onOpen)
                    Spacer(Modifier.height(13.dp))
                }
            }
        }
        if (showSwipeGuide && state.groups.isNotEmpty()) {
            item(key = "guide") {
                SwipeGuide(stringResource(R.string.swipe_right_to_call), stringResource(R.string.swipe_left_to_message), Modifier.glide(this).padding(bottom = 8.dp))
            }
        }
        if (state.groups.isEmpty()) {
            item(key = "nomatch") {
                EmptyState(
                    R.drawable.ic_search,
                    stringResource(R.string.contacts_nomatch_title),
                    stringResource(R.string.contacts_nomatch_body, state.query.trim()),
                    Modifier.glide(this).padding(top = 48.dp),
                )
            }
        }
        state.groups.forEach { (letter, people) ->
            item(key = "letter-$letter") { LetterHeading(letter.toString(), Modifier.glide(this).padding(top = 8.dp, bottom = 8.dp)) }
            items(people, key = { it.id }) { contact ->
                ContactRow(
                    name = contact.name,
                    detail = contact.label,
                    onCall = { onCall(contact) },
                    onMessage = { onMessage(contact) },
                    labels = labels.forPerson(contact.name),
                    modifier = Modifier.glide(this).fillMaxWidth().padding(bottom = Dimens.RowGap),
                    onClick = { onOpen(contact) },
                    onSwiped = onSwiped,
                    detailCanWrap = false,
                    photoUri = contact.photoUri,
                )
            }
        }
    }
}

/** "Favourites": three tiles across; more scroll sideways. Tap opens the contact. */
@Composable
private fun Favourites(people: List<Contact>, onOpen: (Contact) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val tile = (maxWidth - 16.dp) / 3
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            people.forEach { c ->
                val source = remember { MutableInteractionSource() }
                val open = stringResource(R.string.cd_open_contact, c.name)
                Column(
                    Modifier
                        .width(tile)
                        .heightIn(min = 88.dp)
                        .pressFeedback(source, 0.96f)
                        .glass(Radii.R20, border = DialerColors.BorderCard, lift = Lift.Card)
                        .clickable(source, indication = null, role = Role.Button, onClickLabel = open) { onOpen(c) }
                        .semantics { contentDescription = c.name }
                        .padding(vertical = 10.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Avatar(c.name, Dimens.FavouriteAvatar, photoUri = c.photoUri)
                    DText(c.name.substringBefore(' '), DialerType.Caption, DialerColors.Text)
                }
            }
        }
    }
}

@Preview(widthDp = 384, heightDp = 760)
@Composable
private fun ContactsPreview() = ScreenPreview {
    ContactsScreen(
        state = ContactsUiState(
            status = ListStatus.Ready, total = 6,
            groups = Grouping.byLetter(SampleData.contacts) { it.name },
            favourites = SampleData.contacts.filter { it.starred },
        ),
        onQuery = {}, onCall = {}, onMessage = {}, onOpen = {}, onAdd = {}, showSwipeGuide = true,
    )
}

@Preview(widthDp = 384, heightDp = 760)
@Composable
private fun ContactsEmptyPreview() = ScreenPreview {
    ContactsScreen(
        state = ContactsUiState(status = ListStatus.Ready),
        onQuery = {}, onCall = {}, onMessage = {}, onOpen = {}, onAdd = {}, showSwipeGuide = false,
    )
}
