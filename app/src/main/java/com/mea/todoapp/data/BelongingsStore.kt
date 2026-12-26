package com.mea.todoapp.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.mea.todoapp.domain.Belongings
import com.mea.todoapp.domain.Decor
import com.mea.todoapp.domain.Outfit
import com.mea.todoapp.domain.Rank
import com.mea.todoapp.domain.with
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Keeps the leaves and what they were spent on. Leaves that were earned stay, even if the task behind them is deleted. */
@Singleton
class BelongingsStore @Inject constructor(private val store: DataStore<Preferences>) {
    val belongings: Flow<Belongings> = store.data.map(::read).distinctUntilChanged()

    /** [total] is all that was ever earned, as far as it can still be seen. */
    suspend fun earn(total: Int): Belongings = change { it.copy(earned = maxOf(it.earned, total)) }

    suspend fun announce(rank: Rank): Belongings = change { it.copy(announced = rank) }

    /** Buys [outfit] and puts it on. Does nothing without enough leaves. */
    suspend fun buy(outfit: Outfit): Belongings = change {
        if (it.owns(outfit) || it.leaves < outfit.price) it
        else it.copy(spent = it.spent + outfit.price, bought = it.bought + outfit, worn = it.worn.with(outfit))
    }

    suspend fun buy(decor: Decor): Belongings = change {
        if (decor in it.furniture || it.leaves < decor.price) it
        else it.copy(spent = it.spent + decor.price, furniture = it.furniture + decor, shown = it.shown.with(decor))
    }

    /** Puts [decor] in its place, or away if it is there. */
    suspend fun toggle(decor: Decor): Belongings = change {
        when (decor) {
            !in it.furniture -> it
            in it.shown -> it.copy(shown = it.shown - decor)
            else -> it.copy(shown = it.shown.with(decor))
        }
    }

    suspend fun feed(day: LocalDate): Belongings = change {
        if (it.leaves < Belongings.MEAL) it else it.copy(spent = it.spent + Belongings.MEAL, fed = it.fed + 1, fedOn = day)
    }

    suspend fun buyPermit(): Belongings = change {
        if (it.leaves < Belongings.PERMIT || it.permits >= Belongings.MOST_PERMITS) it
        else it.copy(spent = it.spent + Belongings.PERMIT, permits = it.permits + 1)
    }

    /** Takes [days] off, one permit each. Does nothing if there are too few of them. */
    suspend fun rest(days: Collection<LocalDate>): Belongings = change {
        val new = days.toSet() - it.rests
        if (new.size > it.permits) it else it.copy(permits = it.permits - new.size, rests = it.rests + new)
    }

    /** Gives the permit for [day] back. */
    suspend fun cancelRest(day: LocalDate): Belongings = change {
        if (day in it.rests) it.copy(permits = it.permits + 1, rests = it.rests - day) else it
    }

    /** Puts [outfit] on, or takes it off if it is on. */
    suspend fun toggle(outfit: Outfit): Belongings = change {
        when {
            !it.owns(outfit) -> it
            outfit in it.worn -> it.copy(worn = it.worn - outfit)
            else -> it.copy(worn = it.worn.with(outfit))
        }
    }

    suspend fun restore(belongings: Belongings): Belongings = change { belongings }

    private suspend fun change(transform: (Belongings) -> Belongings): Belongings =
        read(store.edit { p -> write(p, transform(read(p))) })

    private fun read(p: Preferences) = Belongings(
        earned = p[EARNED] ?: 0,
        spent = p[SPENT] ?: 0,
        fed = p[FED] ?: 0,
        fedOn = p[FED_ON]?.let(LocalDate::ofEpochDay),
        bought = p[BOUGHT].orEmpty().toOutfits(),
        worn = p[WORN]?.toOutfits() ?: Belongings.DEFAULT,
        furniture = p[FURNITURE].orEmpty().toDecor(),
        shown = p[SHOWN].orEmpty().toDecor(),
        permits = p[PERMITS] ?: Belongings().permits,
        rests = p[RESTS].orEmpty().mapNotNull { it.toLongOrNull()?.let(LocalDate::ofEpochDay) }.toSet(),
        announced = Rank.entries.firstOrNull { it.name == p[RANK] },
    )

    private fun write(p: MutablePreferences, belongings: Belongings) {
        p[EARNED] = belongings.earned
        p[SPENT] = belongings.spent
        p[FED] = belongings.fed
        belongings.fedOn?.let { p[FED_ON] = it.toEpochDay() }
        p[BOUGHT] = belongings.bought.map { it.name }.toSet()
        p[WORN] = belongings.worn.map { it.name }.toSet()
        p[FURNITURE] = belongings.furniture.map { it.name }.toSet()
        p[SHOWN] = belongings.shown.map { it.name }.toSet()
        p[PERMITS] = belongings.permits
        p[RESTS] = belongings.rests.map { it.toEpochDay().toString() }.toSet()
        belongings.announced?.let { p[RANK] = it.name }
    }

    private companion object {
        val EARNED = intPreferencesKey("leaves_earned")
        val SPENT = intPreferencesKey("leaves_spent")
        val FED = intPreferencesKey("mascot_fed")
        val BOUGHT = stringSetPreferencesKey("outfits_bought")
        val WORN = stringSetPreferencesKey("outfits_worn")
        val FED_ON = longPreferencesKey("mascot_fed_on")
        val FURNITURE = stringSetPreferencesKey("decor_bought")
        val SHOWN = stringSetPreferencesKey("decor_shown")
        val PERMITS = intPreferencesKey("rest_permits")
        val RESTS = stringSetPreferencesKey("rest_days")
        val RANK = stringPreferencesKey("mascot_rank")
    }
}

/** Names that are not known, such as those from a newer version, are left out. */
internal fun Collection<String>.toOutfits(): Set<Outfit> = mapNotNull { name -> Outfit.entries.firstOrNull { it.name == name } }.toSet()

internal fun Collection<String>.toDecor(): Set<Decor> = mapNotNull { name -> Decor.entries.firstOrNull { it.name == name } }.toSet()
