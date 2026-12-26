package voice.app

import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.json.JSONObject

internal data class HubBook(
    val id: String,
    val title: String,
    val author: String,
    val cover: File?,
    val progress: Int,
    val totalMinutes: Long,
    val positionMinutes: Long,
    val finished: Boolean,
    val started: Boolean,
)

internal data class HubRecord(
    val id: String,
    val kind: String,
    val title: String,
    val notes: String,
    val progress: Int,
    val minutes: Int,
    val url: String,
    val dueDate: String,
    val status: String,
    val createdAt: String,
    val updatedAt: String,
) {
    val known: Boolean get() = status == "known"
    val studyDay: LocalDate? get() = runCatching {
        Instant.parse(createdAt.ifBlank { updatedAt }).atZone(ZoneId.systemDefault()).toLocalDate()
    }.getOrNull()

    companion object {
        fun fromJson(r: JSONObject) = HubRecord(
            id = r.optString("id"),
            kind = r.optString("kind"),
            title = r.optString("title", "Untitled"),
            notes = r.optString("notes"),
            progress = r.optInt("progress").coerceIn(0,100),
            minutes = r.optInt("minutes").coerceIn(0,1440),
            url = r.optString("url"),
            dueDate = r.optString("dueDate"),
            status = r.optString("status"),
            createdAt = r.optString("createdAt"),
            updatedAt = r.optString("updatedAt"),
        )
    }
}

internal data class HubDraft(
    val id: String?,
    val kind: String,
    val title: String,
    val notes: String,
    val progress: Int?,
    val minutes: Int?,
    val url: String,
    val dueDate: String,
)
