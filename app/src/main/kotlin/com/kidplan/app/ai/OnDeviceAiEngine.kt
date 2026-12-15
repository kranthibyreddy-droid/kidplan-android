package com.kidplan.app.ai

import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.kidplan.app.data.LcpsCalendarEvent
import com.kidplan.app.gmail.ParsedEmailResult
import com.kidplan.app.gmail.RawGmailMessage
import com.kidplan.app.gmail.SchoolEmailParser
import com.kidplan.app.model.KidProfile
import com.kidplan.app.model.ScheduleItem
import com.kidplan.app.model.WeeklyClass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.time.LocalDate

enum class OnDeviceAiStatus {
  CHECKING,
  READY,
  DOWNLOADABLE,
  DOWNLOADING,
  LOCAL_FALLBACK,
}

data class OnDeviceAiState(
  val status: OnDeviceAiStatus = OnDeviceAiStatus.CHECKING,
  val title: String = "Checking On-Device AI...",
  val detail: String = "Checking Android AICore / Gemini Nano availability locally.",
  val downloadedBytes: Long = 0L,
) {
  val isGeminiNanoReady: Boolean get() = status == OnDeviceAiStatus.READY
}

/**
 * 100% On-Device AI engine backed by Google's ML Kit GenAI Prompt API (Gemini Nano via Android AICore),
 * with automatic local fallback on devices that do not support AICore — zero Cloud API calls or API keys.
 */
class OnDeviceAiEngine {
  private val _aiState = MutableStateFlow(OnDeviceAiState())
  val aiState: StateFlow<OnDeviceAiState> = _aiState.asStateFlow()

  private var client: GenerativeModel? = null

  private fun getOrCreateClient(): GenerativeModel? {
    client?.let { return it }
    return runCatching {
      Generation.getClient().also { client = it }
    }.getOrNull()
  }

  suspend fun refreshStatus(): OnDeviceAiState = withContext(Dispatchers.Default) {
    val model = getOrCreateClient()
    if (model == null) {
      return@withContext updateState(
        OnDeviceAiState(
          status = OnDeviceAiStatus.LOCAL_FALLBACK,
          title = "On-Device Local Engine Active",
          detail = "AICore / Gemini Nano is not available on this device. Using KidPlan's built-in offline parser — zero cloud APIs.",
        ),
      )
    }

    val statusResult = runCatching { model.checkStatus() }
    val nextState = statusResult.fold(
      onSuccess = { featureStatus ->
        when (featureStatus) {
          FeatureStatus.AVAILABLE -> OnDeviceAiState(
            status = OnDeviceAiStatus.READY,
            title = "Gemini Nano Ready (On-Device)",
            detail = "Powered locally by Android AICore. All school notes and daily plans stay private on this device.",
          )
          FeatureStatus.DOWNLOADABLE -> OnDeviceAiState(
            status = OnDeviceAiStatus.DOWNLOADABLE,
            title = "Gemini Nano Ready to Download",
            detail = "This device supports on-device Gemini Nano. Tap Download Model to install locally via AICore.",
          )
          FeatureStatus.DOWNLOADING -> OnDeviceAiState(
            status = OnDeviceAiStatus.DOWNLOADING,
            title = "Downloading Gemini Nano...",
            detail = "Android AICore is downloading the on-device model locally.",
          )
          else -> OnDeviceAiState(
            status = OnDeviceAiStatus.LOCAL_FALLBACK,
            title = "On-Device Local Engine Active",
            detail = "Gemini Nano is unavailable on this hardware. Using KidPlan's offline smart parser — zero cloud APIs.",
          )
        }
      },
      onFailure = {
        OnDeviceAiState(
          status = OnDeviceAiStatus.LOCAL_FALLBACK,
          title = "On-Device Local Engine Active",
          detail = "Running completely offline with KidPlan's local school parser (Gemini Nano AICore not detected).",
        )
      },
    )
    updateState(nextState)
  }

  suspend fun downloadOnDeviceModel(): OnDeviceAiState = withContext(Dispatchers.Default) {
    val model = getOrCreateClient() ?: return@withContext refreshStatus()
    updateState(
      OnDeviceAiState(
        status = OnDeviceAiStatus.DOWNLOADING,
        title = "Downloading Gemini Nano...",
        detail = "Preparing on-device AI model via Android AICore...",
      ),
    )

    runCatching {
      model.download().collect { downloadStatus ->
        when (downloadStatus) {
          is DownloadStatus.DownloadStarted -> {
            updateState(
              OnDeviceAiState(
                status = OnDeviceAiStatus.DOWNLOADING,
                title = "Downloading Gemini Nano...",
                detail = "Model download started (${downloadStatus.bytesToDownload / (1024 * 1024)} MB).",
              ),
            )
          }
          is DownloadStatus.DownloadProgress -> {
            val mb = downloadStatus.totalBytesDownloaded / (1024 * 1024)
            updateState(
              OnDeviceAiState(
                status = OnDeviceAiStatus.DOWNLOADING,
                title = "Downloading Gemini Nano...",
                detail = "Downloaded $mb MB locally to device via AICore...",
                downloadedBytes = downloadStatus.totalBytesDownloaded,
              ),
            )
          }
          DownloadStatus.DownloadCompleted -> {
            updateState(
              OnDeviceAiState(
                status = OnDeviceAiStatus.READY,
                title = "Gemini Nano Ready (On-Device)",
                detail = "On-device Gemini Nano installed! All AI features run 100% locally with zero cloud APIs.",
              ),
            )
          }
          is DownloadStatus.DownloadFailed -> {
            updateState(
              OnDeviceAiState(
                status = OnDeviceAiStatus.LOCAL_FALLBACK,
                title = "On-Device Local Engine Active",
                detail = "Model download paused (${downloadStatus.e.localizedMessage ?: "unavailable"}). Offline smart parser remains active.",
              ),
            )
          }
        }
      }
    }.onFailure {
      refreshStatus()
    }
    _aiState.value
  }

  /**
   * Parses a pasted or shared school email/note using Gemini Nano on-device when available,
   * automatically falling back to (and merging with) the deterministic local SchoolEmailParser.
   */
  suspend fun parseSchoolMessage(
    message: RawGmailMessage,
    kids: List<KidProfile>,
    referenceDate: LocalDate,
    preferGeminiNano: Boolean,
    nowEpochMs: Long = System.currentTimeMillis(),
  ): ParsedEmailResult = withContext(Dispatchers.Default) {
    val ruleResult = SchoolEmailParser.parseEmail(
      message = message,
      kids = kids,
      nowEpochMs = nowEpochMs,
      fallbackDate = referenceDate,
    ).let { parsed ->
      parsed.copy(
        emailRecord = parsed.emailRecord.copy(parserSource = "On-Device Smart Parser"),
      )
    }

    if (!preferGeminiNano) return@withContext ruleResult

    val currentStatus = if (_aiState.value.status == OnDeviceAiStatus.CHECKING) {
      refreshStatus().status
    } else {
      _aiState.value.status
    }

    if (currentStatus != OnDeviceAiStatus.READY) {
      return@withContext ruleResult
    }

    val model = getOrCreateClient() ?: return@withContext ruleResult
    val prompt = OnDeviceAiParser.buildSchoolExtractionPrompt(
      message = message,
      kids = kids,
      referenceDate = referenceDate,
    )

    val aiOutputText = runCatching {
      val response = model.generateContent(prompt)
      response.candidates.firstOrNull()?.text.orEmpty()
    }.getOrNull()

    if (aiOutputText.isNullOrBlank()) {
      return@withContext ruleResult
    }

    val aiParsed = OnDeviceAiParser.parseAiExtractionJson(
      rawAiOutput = aiOutputText,
      message = message,
      kids = kids,
      referenceDate = referenceDate,
      nowEpochMs = nowEpochMs,
    ) ?: return@withContext ruleResult

    OnDeviceAiParser.mergeWithRuleFallback(aiParsed, ruleResult)
  }

  /**
   * Generates a kid-friendly on-device AI daily briefing and study plan for the selected date.
   */
  suspend fun generateDailyBrief(
    selectedDate: LocalDate,
    kidLabel: String,
    itemsForDay: List<ScheduleItem>,
    classesForDay: List<WeeklyClass>,
    lcpsEvent: LcpsCalendarEvent?,
    isSummerBreak: Boolean,
    preferGeminiNano: Boolean,
  ): DailyAiBriefResult = withContext(Dispatchers.Default) {
    val localFallback = OnDeviceAiParser.buildLocalDailyBrief(
      selectedDate = selectedDate,
      kidLabel = kidLabel,
      itemsForDay = itemsForDay,
      classesForDay = classesForDay,
      lcpsEvent = lcpsEvent,
      isSummerBreak = isSummerBreak,
    )

    if (!preferGeminiNano) return@withContext localFallback

    val currentStatus = if (_aiState.value.status == OnDeviceAiStatus.CHECKING) {
      refreshStatus().status
    } else {
      _aiState.value.status
    }
    if (currentStatus != OnDeviceAiStatus.READY) {
      return@withContext localFallback
    }

    val model = getOrCreateClient() ?: return@withContext localFallback
    val prompt = OnDeviceAiParser.buildDailyBriefPrompt(
      selectedDate = selectedDate,
      kidLabel = kidLabel,
      itemsForDay = itemsForDay,
      classesForDay = classesForDay,
      lcpsEvent = lcpsEvent,
      isSummerBreak = isSummerBreak,
    )

    val aiText = runCatching {
      val response = model.generateContent(prompt)
      response.candidates.firstOrNull()?.text.orEmpty()
    }.getOrNull()

    val bullets = aiText?.let { OnDeviceAiParser.parseBulletsFromAi(it) }.orEmpty()
    if (bullets.isEmpty()) {
      localFallback
    } else {
      DailyAiBriefResult(
        headline = "Gemini Nano Daily Brief • $kidLabel",
        bullets = bullets,
        sourceLabel = "Gemini Nano • On-Device",
        usedGeminiNano = true,
      )
    }
  }

  fun close() {
    runCatching { client?.close() }
    client = null
  }

  private fun updateState(newState: OnDeviceAiState): OnDeviceAiState {
    _aiState.value = newState
    return newState
  }
}
