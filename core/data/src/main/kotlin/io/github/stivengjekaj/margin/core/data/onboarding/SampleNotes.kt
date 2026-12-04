package io.github.stivengjekaj.margin.core.data.onboarding

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One note that onboarding can write into a new notes folder. */
data class SampleNote(val path: String, val text: String)

/**
 * The sample notes of onboarding. The dates are near [today], so that the calendar and the dashboard show them at once.
 * Albanian devices get Albanian notes. All other devices get English notes.
 */
object SampleNotes {
    fun forLocale(today: LocalDate, locale: Locale): List<SampleNote> = if (locale.language == "sq") albanian(today) else english(today)

    fun english(today: LocalDate): List<SampleNote> {
        val inFive = today.plusDays(5)
        val date = DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH)
        return listOf(
            SampleNote(
                "Welcome to Margin.md",
                """
                # Welcome to Margin

                Margin keeps each note as a plain Markdown file in the folder that you chose.
                Other apps, such as Obsidian, can open the same files.

                ## Dates make the calendar
                Write a date in a note, and the note shows in the calendar. Look at [[Plans]] for examples.
                A date in `code` stays out of the calendar.
                Margin finds words such as `tomorrow at 10`, `next Friday` and `${date.format(inFive)}`.
                Tap an entry in the calendar to confirm it, change it, or remove it. The note does not change.

                ## Tips
                - Type [[ to link to another note.
                - Type # to add a tag, such as #home.
                - Swipe the entries in the Inbox to confirm or dismiss them.

                You can delete these sample notes at any time.
                """.trimIndent() + "\n"
            ),
            SampleNote(
                "Plans.md",
                """
                # Plans

                - [ ] Call the dentist tomorrow at 10:00
                - [ ] Pay the rent on ${date.format(inFive)}
                - [ ] Team lunch next Friday at 13:00
                - [x] Buy a new notebook

                The book club meets every month. The next meeting is in two weeks.
                """.trimIndent() + "\n"
            ),
            SampleNote(
                "Ideas.md",
                """
                # Ideas

                Notes with no dates stay out of the calendar.
                Margin also skips dates in the past tense: the house was built in 1990.

                - A garden in the yard #home
                - Learn to bake bread
                """.trimIndent() + "\n"
            )
        )
    }

    fun albanian(today: LocalDate): List<SampleNote> {
        val inFive = today.plusDays(5)
        val months = listOf("janar", "shkurt", "mars", "prill", "maj", "qershor", "korrik", "gusht", "shtator", "tetor", "nëntor", "dhjetor")
        val date = "${inFive.dayOfMonth} ${months[inFive.monthValue - 1]}"
        return listOf(
            SampleNote(
                "Mirë se vjen në Margin.md",
                """
                # Mirë se vjen në Margin

                Margin e mban çdo shënim si skedar të thjeshtë Markdown në dosjen që zgjodhe.
                Aplikacione të tjera, si Obsidian, mund të hapin të njëjtët skedarë.

                ## Datat bëjnë kalendarin
                Shkruaj një datë në një shënim dhe shënimi del në kalendar. Shiko [[Plane]] për shembuj.
                Një datë në `kod` nuk del në kalendar.
                Margin gjen fjalë si `nesër në 10`, `të premten tjetër` dhe `$date`.
                Prek një hyrje në kalendar për ta konfirmuar, ndryshuar ose hequr. Shënimi nuk ndryshon.

                ## Këshilla
                - Shkruaj [[ për një lidhje me një shënim tjetër.
                - Shkruaj # për një etiketë, si #shtëpi.
                - Rrëshqit hyrjet në Kuti për t'i konfirmuar ose hedhur.

                Mund t'i fshish këto shënime shembull kur të duash.
                """.trimIndent() + "\n"
            ),
            SampleNote(
                "Plane.md",
                """
                # Plane

                - [ ] Telefono dentistin nesër në 10:00
                - [ ] Paguaj qiranë më $date
                - [ ] Drekë me ekipin të premten tjetër në 13:00
                - [x] Bli një fletore të re

                Klubi i librit takohet çdo muaj. Takimi tjetër është pas dy javësh.
                """.trimIndent() + "\n"
            ),
            SampleNote(
                "Ide.md",
                """
                # Ide

                Shënimet pa data nuk dalin në kalendar.

                - Një kopsht në oborr #shtëpi
                - Mëso të pjekësh bukë
                """.trimIndent() + "\n"
            )
        )
    }
}
