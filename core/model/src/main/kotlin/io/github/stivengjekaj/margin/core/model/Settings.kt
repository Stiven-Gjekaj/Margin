package io.github.stivengjekaj.margin.core.model

import kotlinx.serialization.Serializable

/** The order of day and month in a numeric date such as 03/04. */
@Serializable
enum class DateOrder { LOCALE, DAY_FIRST, MONTH_FIRST }

/** The hours that vague words such as "morning" mean. */
@Serializable
data class DayPartHours(
    val morning: Int = 9,
    val noon: Int = 12,
    val afternoon: Int = 15,
    val evening: Int = 19,
    val night: Int = 21
)

/** Settings for the date finder. */
@Serializable
data class ExtractionPrefs(
    val dateOrder: DateOrder = DateOrder.LOCALE,
    val dayParts: DayPartHours = DayPartHours(),
    val useMlKit: Boolean = true,
    val useOnDeviceLlm: Boolean = false,
    /** Candidates under this plan score show in the review inbox, not in the calendar. */
    val planThreshold: Float = 0.5f
)

/** Settings for daily notes. */
@Serializable
data class DailyNotePrefs(
    val folder: String = "Daily",
    /** A java.time pattern for the file name, without ".md". */
    val fileNamePattern: String = "yyyy-MM-dd"
)

/** Settings for reminders. */
@Serializable
data class ReminderPrefs(
    val defaultMinutesBefore: Int = 15,
    val morningDigest: Boolean = false,
    val digestHour: Int = 8,
    val remindAllTimedPlans: Boolean = false
)

/** All small settings of the app. The app keeps them in DataStore. */
@Serializable
data class AppSettings(
    val notesRootUri: String? = null,
    val onboardingDone: Boolean = false,
    val activeThemeId: String = "material_you_light",
    val followSystemDarkMode: Boolean = true,
    val darkThemeId: String = "material_you_dark",
    val layout: LayoutPrefs = LayoutPrefs(),
    val extraction: ExtractionPrefs = ExtractionPrefs(),
    val daily: DailyNotePrefs = DailyNotePrefs(),
    val reminders: ReminderPrefs = ReminderPrefs(),
    val showSystemCalendars: Boolean = false,
    val hiddenSystemCalendarIds: Set<Long> = emptySet(),
    val noteSort: NoteSort = NoteSort.NAME,
    val notesTreeView: Boolean = true,
    val widgetsFollowDynamicColor: Boolean = false,
    val appIconAlias: String = "default",
    /** The version of the date finder that made the mentions. A new version scans all notes again. */
    val extractionVersion: Int = 0,
    val dashboard: DashboardLayout = DashboardLayout(),
    /** How many days the agenda widget shows. */
    val widgetDays: Int = 3,
    /** True when the app asks GitHub for a newer release, at most once a day. */
    val updateCheck: Boolean = true,
    /** The time of the last automatic update check. */
    val lastUpdateCheck: Long = 0,
    /** A version that the user chose to skip. The app does not show it again on start. */
    val skippedUpdateVersion: String? = null
)
