package com.mea.todoapp.domain

/** Where in the mascot's place something goes. */
enum class Spot { SEAT, MIDDLE, END, TOP, SKY, VISITOR }

/** What the mascot's place can be furnished with, one thing per [spot]. Names are stored, so they must not change. */
enum class Decor(val spot: Spot, val price: Int) {
    CUSHION(Spot.SEAT, 40),
    MUG(Spot.MIDDLE, 60),
    PLANT(Spot.END, 80),
    BUNTING(Spot.TOP, 110),
    CLOCK(Spot.MIDDLE, 140),
    LANTERN(Spot.END, 180),
    KITE(Spot.SKY, 220),
    LIGHTS(Spot.TOP, 280),
    RADIO(Spot.MIDDLE, 340),
    BALLOON(Spot.SKY, 420),
    SNAIL(Spot.VISITOR, 550),
    STATUE(Spot.END, 900),
}

/** Puts [decor] in its spot in place of whatever else is there. */
@JvmName("withDecor")
fun Set<Decor>.with(decor: Decor): Set<Decor> = filterTo(mutableSetOf()) { it.spot != decor.spot } + decor
