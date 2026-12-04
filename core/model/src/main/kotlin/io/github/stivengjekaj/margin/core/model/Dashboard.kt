package io.github.stivengjekaj.margin.core.model

import kotlinx.serialization.Serializable

/** The kinds of card on the home screen. */
@Serializable
enum class CardType { TODAY, UPCOMING, INBOX, RECENT_NOTES, PINNED_NOTES, QUICK_CAPTURE, MINI_MONTH, TAG_CLOUD, LAST_YEAR }

/** One card. A wide card takes both columns. */
@Serializable
data class CardConfig(val type: CardType, val wide: Boolean = false)

/** The cards of the home screen, in order. The app keeps them as JSON in the settings. */
@Serializable
data class DashboardLayout(
    val cards: List<CardConfig> = listOf(
        CardConfig(CardType.QUICK_CAPTURE, wide = true),
        CardConfig(CardType.TODAY, wide = true),
        CardConfig(CardType.INBOX),
        CardConfig(CardType.MINI_MONTH),
        CardConfig(CardType.UPCOMING, wide = true),
        CardConfig(CardType.PINNED_NOTES),
        CardConfig(CardType.RECENT_NOTES),
        CardConfig(CardType.TAG_CLOUD, wide = true),
        CardConfig(CardType.LAST_YEAR, wide = true),
    ),
) {
    fun move(from: Int, to: Int): DashboardLayout {
        if (from !in cards.indices || to !in cards.indices || from == to) return this
        val l = cards.toMutableList()
        l.add(to, l.removeAt(from))
        return copy(cards = l)
    }

    fun toggleWide(index: Int) = copy(cards = cards.mapIndexed { i, c -> if (i == index) c.copy(wide = !c.wide) else c })

    fun remove(index: Int) = copy(cards = cards.filterIndexed { i, _ -> i != index })

    fun add(type: CardType) = if (cards.any { it.type == type }) this else copy(cards = cards + CardConfig(type))

    /** The card types that are not on the screen. */
    val missing: List<CardType> get() = CardType.entries.filter { t -> cards.none { it.type == t } }
}
