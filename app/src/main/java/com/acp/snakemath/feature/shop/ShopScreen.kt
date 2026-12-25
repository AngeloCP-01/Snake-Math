package com.acp.snakemath.feature.shop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.acp.snakemath.R
import com.acp.snakemath.core.model.SnakeSkin
import com.acp.snakemath.core.ui.components.*
import com.acp.snakemath.core.ui.drawing.BoardRect
import com.acp.snakemath.core.ui.drawing.GrassPicture
import com.acp.snakemath.core.ui.drawing.PictureCell
import com.acp.snakemath.core.ui.drawing.PictureScene
import com.acp.snakemath.core.ui.theme.GrassTokens
import com.acp.snakemath.core.ui.theme.SnakeMathTheme

/** The snake being looked at, the six cards and the one button for it. */
@Composable
fun ShopScreen(state: ShopUiState, onShow: (SnakeSkin) -> Unit, onBuy: (SnakeSkin) -> Unit,
    onUse: (SnakeSkin) -> Unit, onBackHome: () -> Unit, modifier: Modifier = Modifier) {
    val dims = SnakeMathTheme.dimens
    ForestBackground {
        BoxWithConstraints(modifier.fillMaxSize().safeDrawingPadding()) {
            val screenWidth = maxWidth
            val wide = maxWidth >= dims.modeWideBreakpoint
            // A short screen has no room for the large picture; the cards' own pictures show the snakes.
            val short = maxHeight < dims.modeTightHeight
            val gap = if (short) 8.dp else 12.dp
            val button: @Composable () -> Unit = {
                ShopButton(state.action, state.selected, onBuy, onUse,
                    Modifier.fillMaxWidth().height(if (short) 56.dp else 66.dp), if (short) 22 else 26)
            }
            Column(Modifier.fillMaxSize().padding(horizontal = dims.gutter, vertical = if (short) 12.dp else dims.gutter),
                verticalArrangement = Arrangement.spacedBy(gap)) {
                ShopHeader(state, onBackHome, screenWidth - dims.gutter * 2)
                if (wide) {
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(dims.gap)) {
                        ShopPreview(state.selected, widePreview, Modifier.weight(1f).fillMaxHeight())
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(gap)) {
                            ShopCards(state, onShow, Modifier.weight(1f).fillMaxWidth())
                            button()
                        }
                    }
                } else {
                    if (!short) ShopPreview(state.selected, tallPreview, Modifier.fillMaxWidth().height(150.dp))
                    ShopCards(state, onShow, Modifier.weight(1f).fillMaxWidth())
                    button()
                }
            }
        }
    }
}

/** Back, the title and the coins. With large text the title keeps its room and a long count shrinks. */
@Composable
private fun ShopHeader(state: ShopUiState, onBackHome: () -> Unit, width: Dp) {
    val dims = SnakeMathTheme.dimens
    val title = stringResource(R.string.shop)
    val measurer = rememberTextMeasurer()
    val titleWidth = with(LocalDensity.current) {
        measurer.measure(title, SnakeMathTheme.typography.modeName).size.width.toDp()
    }
    // What is left beside the back button and the two gaps.
    val room = width - dims.entryBackSize - 24.dp
    ScreenHeader(title, stringResource(R.string.back_home), onBackHome, heading = true) {
        WalletPill(state.coins, state.coinsLoading,
            Modifier.testTag("shop_coins").widthIn(max = room - min(titleWidth + 1.dp, room * .45f)), shrink = true)
    }
}

private fun cells(vararg at: Int) = List(at.size / 2) { PictureCell(at[it * 2], at[it * 2 + 1]) }

private val cardScene = PictureScene(BoardRect(0.0, -.45, 3.6, 1.35), cells(2, 0, 1, 0, 0, 0), cells(-1, 0, -2, 0), .15f)

private val tallPreview = PictureScene(BoardRect(0.0, -.45, 9.0, 3.35),
    cells(5, 0, 4, 0, 3, 0, 3, 1, 3, 2, 2, 2, 1, 2, 0, 2), cells(-1, 2, -2, 2), coin = PictureCell(7, 1))

private val widePreview = PictureScene(BoardRect(0.0, 0.0, 9.0, 11.5),
    cells(7, 3, 6, 3, 5, 3, 5, 4, 5, 5, 5, 6, 4, 6, 3, 6, 2, 6, 2, 5, 2, 4, 2, 3, 2, 2, 1, 2, 0, 2),
    cells(-1, 2, -2, 2), apple = PictureCell(3, 9), coin = PictureCell(7, 8))

@Composable
private fun ShopPreview(skin: SnakeSkin, scene: PictureScene, modifier: Modifier) {
    val shape = RoundedCornerShape(20.dp)
    GrassPicture(skin, scene, modifier.border(3.dp, androidx.compose.ui.graphics.Color(GrassTokens.FRAME), shape)
        .padding(3.dp).clip(RoundedCornerShape(17.dp)).testTag("shop_preview"), tag = "shop_preview")
}

@Composable
private fun skinName(skin: SnakeSkin) = stringResource(when (skin) {
    SnakeSkin.LEAFY -> R.string.shop_leafy
    SnakeSkin.BERRY -> R.string.shop_berry
    SnakeSkin.TIGER -> R.string.shop_tiger
    SnakeSkin.LOLLY -> R.string.shop_lolly
    SnakeSkin.CORAL -> R.string.shop_coral
    SnakeSkin.GALAXY -> R.string.shop_galaxy
})

/** Two cards across. They fill the height there is; with large text or little room the list scrolls. */
@Composable
private fun ShopCards(state: ShopUiState, onShow: (SnakeSkin) -> Unit, modifier: Modifier) {
    val type = SnakeMathTheme.typography
    val nameStyle = type.modeName.copy(fontSize = 15.sp, lineHeight = 20.sp,
        color = SnakeMathTheme.colors.cream)
    val statusStyle = type.modeName.copy(fontSize = 14.sp, lineHeight = 20.sp)
    val measurer = rememberTextMeasurer()
    val names = SnakeSkin.entries.map { skinName(it) }
    val statuses = listOf(stringResource(R.string.shop_in_use), stringResource(R.string.shop_owned))
    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        val spacing = 10.dp
        val inside = (maxWidth - spacing) / 2 - 12.dp
        // Name beside status where both fit, else under it.
        val widest = with(density) {
            names.maxOf { measurer.measure(it, nameStyle).size.width }.toDp() +
                statuses.maxOf { measurer.measure(it, statusStyle).size.width }.toDp()
        }
        val stacked = widest + 6.dp > inside
        val line = with(density) { measurer.measure(names.first(), nameStyle).size.height.toDp() }
        val label = max(28.dp, if (stacked) line * 2 else line)
        val least = 48.dp + label + 12.dp
        val height = max(least, (maxHeight - spacing * 2) / 3)
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(spacing)) {
            for (row in state.cards.chunked(2)) {
                Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                    for (card in row) {
                        ShopCardView(card, card.skin == state.selected, stacked, label, nameStyle, statusStyle,
                            { onShow(card.skin) }, Modifier.weight(1f).height(height))
                    }
                }
            }
        }
    }
}

@Composable
private fun ShopCardView(card: ShopCard, selected: Boolean, stacked: Boolean, labelHeight: Dp,
    nameStyle: TextStyle, statusStyle: TextStyle, onShow: () -> Unit, modifier: Modifier) {
    val colors = SnakeMathTheme.colors
    val shape = RoundedCornerShape(18.dp)
    val name = skinName(card.skin)
    val spoken = when (val status = card.status) {
        ShopStatus.InUse -> stringResource(R.string.shop_card_in_use, name)
        ShopStatus.Owned -> stringResource(R.string.shop_card_owned, name)
        is ShopStatus.Price -> pluralStringResource(R.plurals.shop_card_price, status.coins, name, status.coins)
    }
    Column(modifier.testTag("shop_card_${card.skin.id}").clip(shape)
        .background(if (selected) colors.shopSelected else colors.panel)
        .border(if (selected) 3.dp else 2.dp, if (selected) colors.lime else colors.border, shape)
        .selectable(selected, role = Role.RadioButton, onClick = withTapSound(onShow))
        .semantics { contentDescription = spoken }
        .padding(6.dp)) {
        GrassPicture(card.skin, cardScene, Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(12.dp)),
            tag = "shop_picture")
        val title: @Composable (Modifier) -> Unit = {
            BasicText(name, it, style = nameStyle, maxLines = 1, softWrap = false,
                autoSize = TextAutoSize.StepBased(8.sp, nameStyle.fontSize, .5.sp))
        }
        if (stacked) {
            Column(Modifier.fillMaxWidth().height(labelHeight), Arrangement.Center, Alignment.CenterHorizontally) {
                title(Modifier)
                CardStatus(card.status, statusStyle)
            }
        } else {
            Row(Modifier.fillMaxWidth().height(labelHeight).padding(horizontal = 2.dp),
                Arrangement.SpaceBetween, Alignment.CenterVertically) {
                title(Modifier)
                CardStatus(card.status, statusStyle)
            }
        }
    }
}

@Composable
private fun CardStatus(status: ShopStatus, style: TextStyle) {
    val colors = SnakeMathTheme.colors
    when (status) {
        ShopStatus.InUse -> BasicText(stringResource(R.string.shop_in_use), style = style.copy(color = colors.lime),
            maxLines = 1, softWrap = false)
        ShopStatus.Owned -> BasicText(stringResource(R.string.shop_owned),
            style = style.copy(color = colors.shopOwned), maxLines = 1, softWrap = false)
        is ShopStatus.Price -> Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            CoinIcon(18.dp)
            BasicText(status.coins.toString(), style = style.copy(color = colors.gold), maxLines = 1,
                softWrap = false)
        }
    }
}

private const val COIN = "coin"

@Composable
private fun ShopButton(action: ShopAction, skin: SnakeSkin, onBuy: (SnakeSkin) -> Unit,
    onUse: (SnakeSkin) -> Unit, modifier: Modifier, size: Int) {
    val name = skinName(skin)
    fun priced(before: String, after: String) = buildAnnotatedString {
        append(before)
        append(" ")
        appendInlineContent(COIN, " ")
        append(" ")
        append(after)
    }
    val label: AnnotatedString
    val spoken: String
    when (action) {
        is ShopAction.Buy, is ShopAction.Locked -> {
            val price = if (action is ShopAction.Buy) action.price else (action as ShopAction.Locked).price
            label = priced(stringResource(R.string.shop_buy), price.toString())
            spoken = pluralStringResource(R.plurals.shop_buy_spoken, price, name, price)
        }
        is ShopAction.Missing -> {
            label = priced(stringResource(R.string.shop_need), stringResource(R.string.shop_more, action.coins))
            spoken = pluralStringResource(R.plurals.shop_need_spoken, action.coins, name, action.coins)
        }
        ShopAction.Use -> {
            spoken = stringResource(R.string.shop_use, name)
            label = AnnotatedString(spoken)
        }
        ShopAction.InUse -> {
            spoken = stringResource(R.string.shop_in_use)
            label = AnnotatedString(spoken)
        }
    }
    val enabled = action is ShopAction.Buy || action == ShopAction.Use
    // The button names the snake it showed, so a second tap asks for the same one again.
    val press = { if (action is ShopAction.Buy) onBuy(skin) else onUse(skin) }
    val style = SnakeMathTheme.typography.modeAction.copy(fontSize = size.sp, lineHeight = (size + 6).sp,
        color = SnakeMathTheme.colors.onPrimary, textAlign = TextAlign.Center)
    PrimaryFace(press, modifier.testTag("shop_action").alpha(if (enabled) 1f else .55f)
        .semantics { contentDescription = spoken }, enabled) { face ->
        Box(face.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
            BasicText(label, style = style, maxLines = 1, softWrap = false,
                autoSize = TextAutoSize.StepBased(10.sp, size.sp, 1.sp),
                inlineContent = mapOf(COIN to InlineTextContent(
                    Placeholder(1.em, 1.em, PlaceholderVerticalAlign.TextCenter)) {
                    CoinIcon(48.dp)
                }))
        }
    }
}

@Preview(widthDp = 360, heightDp = 800)
@Preview(widthDp = 320, heightDp = 568, fontScale = 2f)
@Preview(widthDp = 1024, heightDp = 768)
@Composable
private fun ShopPreviewScreen() {
    val cards = SnakeSkin.entries.map {
        ShopCard(it, if (it == SnakeSkin.LEAFY) ShopStatus.InUse else ShopStatus.Price(it.price))
    }
    SnakeMathTheme { ShopScreen(ShopUiState(240, false, SnakeSkin.TIGER, cards, ShopAction.Buy(150)), {}, {}, {}, {}) }
}
