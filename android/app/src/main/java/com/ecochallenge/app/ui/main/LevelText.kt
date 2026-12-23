package com.ecochallenge.app.ui.main

import android.content.Context
import com.ecochallenge.app.R
import com.ecochallenge.app.model.Progression
import com.ecochallenge.app.util.UiKit

/** Présentation commune du niveau. Le serveur fournit l'XP total et le seuil suivant, pas le seuil du niveau courant. */
object LevelText {
    /** Part de l'XP requis pour le prochain niveau déjà acquise ; 1 au niveau maximal. */
    fun fraction(p: Progression): Float =
        if (p.nextXp == null || p.nextXp <= 0) 1f else (p.xpTotal.toFloat() / p.nextXp).coerceIn(0f, 1f)

    fun title(context: Context, p: Progression): String =
        listOfNotNull(context.getString(R.string.level_number, p.level), p.title).joinToString(" · ")

    fun next(context: Context, p: Progression): String =
        if (p.nextXp == null) context.getString(R.string.home_no_next_level)
        else context.getString(
            R.string.level_next,
            UiKit.formatCount((p.nextXp - p.xpTotal).coerceAtLeast(0)),
            p.nextTitle ?: context.getString(R.string.next_level)
        )
}
