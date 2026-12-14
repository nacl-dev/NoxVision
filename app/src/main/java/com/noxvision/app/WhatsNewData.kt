package com.noxvision.app

import androidx.annotation.StringRes

/** One entry of the "What's new" dialog, localised through string resources. */
data class ReleaseNote(@param:StringRes val title: Int, @param:StringRes val description: Int)

/** Highlights of 2.1.0, shown once after an update from an older version. */
object WhatsNewRepository {
    /**
     * versionCode the notes belong to. Patch releases keep it, so an update from 2.1.0 to 2.1.x
     * does not show the same notes again; raise it when the notes are rewritten.
     */
    const val NOTES_VERSION_CODE = 7

    val features = listOf(
        ReleaseNote(R.string.whatsnew_design_title, R.string.whatsnew_design_text),
        ReleaseNote(R.string.whatsnew_redlight_title, R.string.whatsnew_redlight_text),
        ReleaseNote(R.string.whatsnew_hunt_title, R.string.whatsnew_hunt_text),
        ReleaseNote(R.string.whatsnew_records_title, R.string.whatsnew_records_text),
        ReleaseNote(R.string.whatsnew_connection_title, R.string.whatsnew_connection_text),
        ReleaseNote(R.string.whatsnew_setup_title, R.string.whatsnew_setup_text)
    )
}
