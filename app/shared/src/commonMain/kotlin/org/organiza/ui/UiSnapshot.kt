package org.organiza.ui

import androidx.compose.runtime.Immutable
import org.organiza.ai.AiVendor
import org.organiza.ai.ChatTurn
import org.organiza.ai.CopilotAdvice
import org.organiza.ai.SuggestedBlock
import org.organiza.ai.WeeklyReview
import org.organiza.enforcement.ShortFormFeed
import org.organiza.presentation.Rank
import org.organiza.presentation.AgendaModel
import org.organiza.presentation.FocusWeek
import org.organiza.presentation.HomeModel
import org.organiza.presentation.ProgressionModel
import org.organiza.presentation.ChoicesModel
import org.organiza.presentation.FocusModel
import org.organiza.presentation.HabitMatrix
import org.organiza.presentation.Device
import org.organiza.presentation.Permission
import org.organiza.presentation.CalendarMonth
import org.organiza.presentation.Rpg
import org.organiza.storage.HabitPlan
import org.organiza.storage.RpgKind
import java.time.LocalDate
import org.organiza.sync.BackendKind

@Immutable
data class Upcoming(val label: String, val time: String, val length: String)

/** Full-screen status shown while signing in/up or when authentication fails. */
@Immutable
sealed interface AuthOverlay {
    @Immutable
    data class Loading(val title: String, val detail: String) : AuthOverlay

    @Immutable
    data class Error(val title: String, val detail: String) : AuthOverlay
}

/** The backend choice and account, for onboarding and Profile (ADR-0015). A null kind is local only. */
@Immutable
data class AccountView(
    val kind: BackendKind? = null,
    val url: String = "",
    val signedInAs: String? = null,
    val hostedAvailable: Boolean = false,
    val busy: Boolean = false,
    val devicesLinked: Boolean = false,
    val otherDevices: Int = 0,
    val deviceSync: String? = null,
    /** What the last sign-in or sign-up said, shown under the form; [authFailed] when it went wrong. */
    val authMessage: String? = null,
    val authFailed: Boolean = false,
    val authOverlay: AuthOverlay? = null,
)

enum class UsageSpan(val label: String) { DAY("Day"), WEEK("Week"), MONTH("Month"), RANGE("Range") }

/** The Metrics usage report (ADR-0031): the range shown, and whether other devices count. */
@Immutable
data class UsageView(
    val report: org.organiza.presentation.UsageReport = org.organiza.presentation.UsageReport("Today", "0m", emptyList(), emptyList(), emptyList()),
    val span: UsageSpan = UsageSpan.WEEK,
    val from: String = "",
    val to: String = "",
    val allDevices: Boolean = true,
    val linked: Boolean = false,
    val canGoForward: Boolean = false,
)

/** The Notes tab (ADR-0030): notes by day, the subject shown, and a fresh transcript for the composer. */
@Immutable
data class NotesView(
    val model: org.organiza.presentation.NotesModel = org.organiza.presentation.NotesModel(emptyList(), emptyList()),
    val subject: String? = null,
    val status: String? = null,
    val busy: Boolean = false,
    val dictated: String? = null,
    val dictatedAt: Long = 0,
    val transcribing: Boolean = false,
)

/** One app on the distraction hub: on the focus list or not, today's use and its daily limit. */
@Immutable
data class HubApp(
    val pkg: String,
    val label: String,
    val onList: Boolean,
    val usedMinutes: Long,
    val limitMinutes: Long?,
    val locked: Boolean,
    val category: String = "Other",
)

@Immutable
data class HubView(
    val apps: List<HubApp> = emptyList(),
    val sites: List<String> = emptyList(),
    val blockReels: Boolean = false,
    val blockShorts: Boolean = false,
    val usageAllowed: Boolean = false,
    val screenTime: String? = null,
    val blockFacebookReels: Boolean = false,
    val feedLimits: Map<ShortFormFeed, Int> = emptyMap(),
    val feedUsedMinutes: Map<ShortFormFeed, Int> = emptyMap(),
)

enum class CalendarMode { MONTH, WEEK, DAY }

/** A session on the chosen day. Only focus blocks not yet started can be edited. */
@Immutable
/** A focus block, or with [event] a calendar event (ADR-0040), which is removed rather than moved. */
data class CalendarBlock(val id: String, val label: String, val time: String, val startMinute: Int, val minutes: Int, val editable: Boolean, val event: Boolean = false)

/** The calendar (ADR-0019): a month, the chosen day's week and the chosen day itself. */
@Immutable
data class CalendarView(
    val mode: CalendarMode = CalendarMode.MONTH,
    val selected: LocalDate = LocalDate.EPOCH,
    val month: CalendarMonth? = null,
    val week: List<AgendaModel> = emptyList(),
    val day: AgendaModel? = null,
    val blocks: List<CalendarBlock> = emptyList(),
)

@Immutable
data class RpgTaskView(val id: String, val kind: RpgKind, val title: String, val done: Boolean, val reminderMinute: Int? = null)

/** The hero and the Habitica-style task lists (ADR-0019). */
@Immutable
data class RpgView(
    val hp: Int = Rpg.maxHp(1),
    val maxHp: Int = Rpg.maxHp(1),
    val badge: String = "Lvl 1 · Novice",
    val xpFraction: Double = 0.0,
    val xpCaption: String = "",
    val tasks: List<RpgTaskView> = emptyList(),
    val level: Int = 1,
    val rank: Rank = Rank.NOVICE,
    val rankLine: String = "",
)

/** The schedule import in progress: text read from a photo, a dictation or the keyboard, then blocks. */
@Immutable
data class ImportView(
    val source: String = "",
    val blocks: List<SuggestedBlock> = emptyList(),
    val busy: String? = null,
    val status: String? = null,
)

/** Today's minutes towards a habit's goal, with the linked app's name when one counts (ADR-0020). */
@Immutable
data class HabitProgressView(val goalMinutes: Int?, val minutes: Int, val linkedLabel: String?)

/** Voice dictation lifecycle shown to the user so they wait for transcription to finish. */
enum class VoicePhase { IDLE, LISTENING, TRANSCRIBING }

/** The copilot chat, persisted locally in encrypted settings. */
@Immutable
data class ChatView(
    val turns: List<ChatTurn> = emptyList(),
    val busy: Boolean = false,
    val voice: VoicePhase = VoicePhase.IDLE,
)

/** Inline Weekly Review card state on the Habits screen. */
@Immutable
data class WeeklyReviewView(
    val review: WeeklyReview? = null,
    val busy: Boolean = false,
    val error: String? = null,
)

/** The last monitor-only session: where the time went, and the AI's guilt-free take when asked. */
@Immutable
data class MonitorView(val minutes: Long, val apps: List<Pair<String, Long>>, val summary: String?, val busy: Boolean)

@Immutable
data class CopilotView(val advice: CopilotAdvice? = null, val ranOn: String? = null, val busy: Boolean = false)

/** Everything the screens show, built on the storage thread and swapped in whole. */
@Immutable
data class UiSnapshot(
    val onboarding: Boolean = false,
    val permissions: Set<Permission> = emptySet(),
    val device: Device = Device.PHONE,
    val focus: FocusModel? = null,
    val home: HomeModel? = null,
    val agendaToday: AgendaModel? = null,
    val agendaTomorrow: AgendaModel? = null,
    val progression: ProgressionModel? = null,
    val week: FocusWeek? = null,
    val hub: HubView = HubView(),
    val calendar: CalendarView = CalendarView(),
    val rpg: RpgView = RpgView(),
    val schedule: ImportView = ImportView(),
    val canStop: Boolean = false,
    val choices: ChoicesModel? = null,
    val copilot: CopilotView = CopilotView(),
    val habits: HabitMatrix? = null,
    val habitProgress: Map<String, HabitProgressView> = emptyMap(),
    val habitPlans: Map<String, HabitPlan> = emptyMap(),
    val chat: ChatView = ChatView(),
    val weeklyReview: WeeklyReviewView = WeeklyReviewView(),
    val commandVoice: VoicePhase = VoicePhase.IDLE,
    val monitor: MonitorView? = null,
    val monitoring: Boolean = false,
    val lockdown: Boolean = false,
    val upcoming: List<Upcoming> = emptyList(),
    /** What the home screen widgets show; null until storage is open. */
    val widget: org.organiza.presentation.HomeWidget? = null,
    val account: AccountView = AccountView(),
    val hasApiKey: Boolean = false,
    val aiVendor: AiVendor = AiVendor.GROQ,
    val voiceConsent: Boolean = false,
    val pendingCommand: String? = null,
    val message: String? = null,
    val notes: NotesView = NotesView(),
    val usage: UsageView = UsageView(),
    val lockout: Boolean = false,
    val aboutMe: String = "",
    val unlockReason: String? = null,
    val blockedApps: List<String> = emptyList(),
    val blockedSites: List<String> = emptyList(),
    val stored: List<Pair<String, String>> = emptyList(),
    /** The habit pause showing now (ADR-0043), and whether it is turned on. */
    val nudge: org.organiza.presentation.HabitNudgeView? = null,
    val habitNudges: Boolean = false,
)
