// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Lucas04-nhr

package io.github.local.esimh4ui

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.ECard
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.toImageVector

/** Miuix symbols as image vectors: 28 dp with the glass appearance, 24 dp without it. */
object AppIcons {
    private class SizedIcon(symbol: VariableSymbol) {
        private val glass by lazy { symbol.toImageVector(defaultSize = 28.dp) }
        private val original by lazy { symbol.toImageVector(defaultSize = 24.dp) }

        fun select(): ImageVector = if (ThemeConfig.useGlass()) glass else original
    }

    private val back = SizedIcon(MiuixIcons.Symbol.Back)
    private val chevronBackward = SizedIcon(MiuixIcons.Symbol.ChevronBackward)

    val Back: ImageVector
        get() = back.select()

    val ChevronBackward: ImageVector
        get() = chevronBackward.select()

    // Miuix calls this symbol ECard since 0.9.5-rc03. It is 28 dp with both appearances.
    val Edashcard: ImageVector by lazy { MiuixIcons.Symbol.ECard.toImageVector(defaultSize = 28.dp) }
}
