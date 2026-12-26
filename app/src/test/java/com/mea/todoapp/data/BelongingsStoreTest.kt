package com.mea.todoapp.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mea.todoapp.domain.Decor
import com.mea.todoapp.domain.Outfit
import com.mea.todoapp.domain.Rank
import com.mea.todoapp.domain.Belongings
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BelongingsStoreTest {
    @get:Rule val folder = TemporaryFolder()

    private val preferences by lazy { PreferenceDataStoreFactory.create { File(folder.root, "test.preferences_pb") } }
    private val store by lazy { BelongingsStore(preferences) }
    private val today = LocalDate.of(2026, 7, 15)

    @Test
    fun `leaves once earned stay when a task is deleted`() = runBlocking {
        assertEquals(Belongings(), store.belongings.first())
        assertEquals(40, store.earn(40).leaves)
        assertEquals(40, store.earn(10).leaves)
        assertEquals(42, store.earn(42).leaves)
    }

    @Test
    fun `clothes cost leaves and take the place of what was there`() = runBlocking {
        store.earn(Outfit.FLOWER.price + 5)
        val after = store.buy(Outfit.FLOWER)
        assertEquals(5, after.leaves)
        assertEquals(setOf(Outfit.WHISTLE, Outfit.FLOWER), after.worn)
        // Neither twice nor on credit.
        assertEquals(after, store.buy(Outfit.FLOWER))
        assertEquals(after, store.buy(Outfit.CROWN))
        assertFalse(after.owns(Outfit.CROWN))
    }

    @Test
    fun `only what is owned can be worn, and everything can come off`() = runBlocking {
        assertEquals(Belongings.DEFAULT, store.toggle(Outfit.CROWN).worn)
        store.toggle(Outfit.HEADBAND)
        assertEquals(emptySet<Outfit>(), store.toggle(Outfit.WHISTLE).worn)
        assertEquals(emptySet<Outfit>(), store.belongings.first().worn)
        assertEquals(setOf(Outfit.HEADBAND), store.toggle(Outfit.HEADBAND).worn)
    }

    @Test
    fun `a meal costs a leaf, if there is one`() = runBlocking {
        assertEquals(0, store.feed(today).fed)
        store.earn(1)
        assertEquals(1, store.feed(today).fed)
        assertEquals(Belongings(earned = 1, spent = 1, fed = 1, fedOn = today), store.feed(today))
    }

    @Test
    fun `the rank follows what was earned, not what is left`() = runBlocking {
        store.earn(Rank.BRANCH.from)
        store.buy(Outfit.CAP)
        assertEquals(Rank.BRANCH, store.belongings.first().rank)
        assertEquals(Rank.TRAINEE, Rank.of(0))
        assertEquals(Rank.CHIEF, Rank.of(1_000_000))
        assertEquals(1f, Belongings(earned = 1_000_000).rankProgress)
        assertTrue(Belongings(earned = Rank.NAPPER.from).rankProgress == 0f)
    }

    @Test
    fun `a day counts as planned once, and only if there was something to plan`() = runBlocking {
        val plan = PlanStore(preferences)
        plan.setPlanned(today, decided = false)
        assertEquals(today, plan.plannedOn.first())
        assertEquals(0, plan.plans.first())
        plan.setPlanned(today, decided = true)
        plan.setPlanned(today, decided = true)
        assertEquals(1, plan.plans.first())
        plan.setPlanned(today.plusDays(1), decided = true)
        assertEquals(2, plan.plans.first())
    }

    @Test
    fun `what was put off comes back after a week`() = runBlocking {
        val plan = PlanStore(preferences)
        plan.putOff(1, today)
        plan.putOff(2, today.plusDays(3))
        assertEquals(mapOf(1L to today, 2L to today.plusDays(3)), plan.someday.first())
        plan.bringBack(2, today.plusDays(3))
        assertEquals(mapOf(1L to today), plan.someday.first())
        plan.putOff(3, today.plusDays(7))
        assertEquals(mapOf(3L to today.plusDays(7)), plan.someday.first())
    }

    @Test
    fun `one thing stands in each spot, and what is owned can be put away`() = runBlocking {
        store.earn(Decor.MUG.price + Decor.CLOCK.price)
        assertEquals(setOf(Decor.MUG), store.buy(Decor.MUG).shown)
        val both = store.buy(Decor.CLOCK)
        assertEquals(0, both.leaves)
        assertEquals(setOf(Decor.CLOCK), both.shown)
        assertEquals(setOf(Decor.MUG, Decor.CLOCK), both.furniture)
        assertEquals(emptySet<Decor>(), store.toggle(Decor.CLOCK).shown)
        assertEquals(setOf(Decor.MUG), store.toggle(Decor.MUG).shown)
        assertEquals(setOf(Decor.MUG), store.toggle(Decor.STATUE).shown)
    }

    @Test
    fun `a day off costs a permit, and there are never many of them`() = runBlocking {
        assertEquals(1, store.belongings.first().permits)
        assertEquals("On credit", 1, store.buyPermit().permits)
        store.earn(Belongings.PERMIT * 5)
        repeat(5) { store.buyPermit() }
        val stocked = store.belongings.first()
        assertEquals(Belongings.MOST_PERMITS, stocked.permits)
        assertEquals(Belongings.PERMIT * 2, stocked.spent)

        val yesterday = today.minusDays(1)
        assertEquals(setOf(yesterday), store.rest(listOf(yesterday)).rests)
        // The same day is not paid twice.
        assertEquals(2, store.rest(listOf(yesterday)).permits)
        assertEquals(0, store.rest(listOf(today, today.minusDays(2))).permits)
        assertEquals(3, store.rest(listOf(today.plusDays(1))).rests.size)
        assertEquals(1, store.cancelRest(today).permits)
        assertEquals(1, store.cancelRest(today).permits)
    }
}
