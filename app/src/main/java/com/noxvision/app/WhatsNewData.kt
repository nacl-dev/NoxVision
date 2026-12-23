package com.noxvision.app

import androidx.annotation.StringRes

/** One entry of the "What's new" dialog, localised through string resources. */
data class ReleaseNote(@param:StringRes val title: Int, @param:StringRes val description: Int)

/** Highlights of 2.2.0, shown once after an update from an older version. */
object WhatsNewRepository {
    /**
     * versionCode the notes belong to. Patch releases keep it, so an update from 2.2.0 to 2.2.x
     * does not show the same notes again; raise it when the notes are rewritten.
     */
    const val NOTES_VERSION_CODE = 9

    val features = listOf(
        ReleaseNote(R.string.whatsnew_seasons_title, R.string.whatsnew_seasons_text),
        ReleaseNote(R.string.whatsnew_backup_title, R.string.whatsnew_backup_text),
        ReleaseNote(R.string.whatsnew_map_title, R.string.whatsnew_map_text),
        ReleaseNote(R.string.whatsnew_tracking_title, R.string.whatsnew_tracking_text),
        ReleaseNote(R.string.whatsnew_stream_title, R.string.whatsnew_stream_text)
    )
}
