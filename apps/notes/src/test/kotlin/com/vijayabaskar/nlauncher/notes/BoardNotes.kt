package com.vijayabaskar.nlauncher.notes

import java.util.concurrent.TimeUnit

/** The invented notes of the board the pad was picked from, for its screenshots. */
internal object BoardNotes {
    /** A Friday, at noon. */
    const val NOW = 1_800_014_400_000L

    fun ago(days: Int): Long = NOW - TimeUnit.DAYS.toMillis(days.toLong())

    private fun note(id: String, days: Int, text: String) = Note(id, text, ago(days), openedAt = ago(days))

    val Trip = Note(
        "trip",
        "# Weekend trip\n- [x] Book the train\n- [x] Tell the neighbours about the plants and the spare key under the pot\n- [ ] Pack\n" +
            "    - [x] Rain jackets\n    - [ ] Charge the camera\n\nThe hotel keeps bags after noon.",
        NOW, pinned = true,
    )
    val Bread = Note(
        "bread",
        "# Bread that worked\n500 g flour, 350 g water, 10 g salt, a long night in the fridge and a **very hot** oven.\n### Next time\n" +
            "- Less salt\n- Steam\n    - A tray of water on the bottom",
        NOW - 60_000,
    )
    val Plumber = note("plumber", 1, "Call the plumber")
    val Shelf = note("shelf", 4, "# Shelf\n82 by 24 cm, oak, two brackets\nScrews are in the blue tin.")
    val Books = note("books", 15, "# Books to read\n- [x] The Design of Everyday Things\n- [ ] Grid Systems\n- [ ] A Pattern Language")
    val Mix = Note(
        "mix",
        "# Moving house\nKeys on **Friday**, van on *Saturday*, ~~sofa~~ sold, deposit ==due Monday==. Read the [checklist](https://example.org/moving).\n" +
            "## Boxes\n1. Kitchen\n2. Books\n    - Heavy ones last\n3. Lamps\n> Label the side, not the top.\n![Floor plan](images/plan-600x280)\n```\ngate 4482\nmeter 00917\n```",
        NOW,
    )
    val Long = Note(
        "long",
        "# Garden log\n" + listOf(
            "March" to "Cut back the roses and fed the soil. The fern by the wall came through the frost.",
            "April" to "Tomato seeds on the window sill, two to a pot. Moved the fern out of the sun.",
            "May" to "Planted the tomatoes out. Slugs found the lettuce first.",
            "June" to "Watered before eight. The fern doubled in size.",
            "July" to "Picked the first tomatoes. Saved seed from the best plant.",
        ).withIndex().joinToString("\n") { (index, month) ->
            "## ${month.first}\n${month.second}\n- Rain: ${listOf(42, 38, 51, 12, 9)[index]} mm\n- Sunny days: ${listOf(9, 12, 15, 21, 24)[index]}"
        },
        NOW,
    )
    val Wordy = note(
        "wordy", 155,
        "# Everything the electrician said about the fuse box, the hall light and the cooker\n" +
            "Donaudampfschifffahrtselektrizitätenhauptbetriebswerkbauunterbeamtengesellschaft\n" +
            "- [ ] Ask whether the hall light and the cooker can share a circuit without tripping when the oven is on",
    )
    private val Small = listOf(
        "Gifts" to "A lamp, a map, a good pen", "Films" to "Playtime, Stalker", "Bike" to "New inner tube, 28 inch", "Paint" to "Hall: warm white, matt",
        "Soup" to "Leek, potato, a little cream", "Songs" to "The one from the ferry", "Wi-Fi at the cabin" to "Ask Sam for the new password",
    )
    val Party = note("party", 40, "# Party list\nIce, candles, two long tables").copy(tornAt = ago(8))
    val Keys = note("keys", 90, "# Spare keys\nBlue tag is the shed").copy(tornAt = ago(65))

    val Few = listOf(Trip, Bread, Plumber, Shelf, Books)

    /** The board keeps the wordy note before the small ones, so those are older than on the board. */
    val Many = Few + Wordy + Small.mapIndexed { index, (title, text) -> note("s$index", 160 + 31 * index, "# $title\n$text") }

    /** [note] on top of the few. Nothing is pinned, or it would not be on top. */
    fun front(note: Note) = listOf(note.copy(openedAt = NOW)) + Few.map { it.copy(pinned = false, openedAt = it.openedAt - 1) }
}
