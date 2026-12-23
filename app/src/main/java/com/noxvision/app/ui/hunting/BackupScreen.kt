package com.noxvision.app.ui.hunting

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.noxvision.app.R
import com.noxvision.app.hunting.backup.HuntBackup
import com.noxvision.app.hunting.database.HuntingDatabase
import com.noxvision.app.ui.NightColors
import com.noxvision.app.ui.components.NoxButton
import com.noxvision.app.ui.theme.NoxTheme
import com.noxvision.app.util.AppLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Saves the hunting data to a file the user chooses, and reads it back. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val backup = remember { HuntBackup(context.applicationContext, HuntingDatabase.getDatabase(context)) }

    var busy by remember { mutableStateOf(false) }
    // Text and whether it reports a failure.
    var message by remember { mutableStateOf<Pair<String, Boolean>?>(null) }

    fun run(failureRes: Int, action: suspend () -> String) {
        busy = true
        message = null
        scope.launch {
            message = try {
                action() to false
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLogger.log("Backup: ${e.message}", AppLogger.LogType.ERROR)
                resources.getString(failureRes) to true
            }
            busy = false
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(HuntBackup.MIME_TYPE)
    ) { uri ->
        if (uri != null) run(R.string.backup_export_failed) {
            // "wt": replacing a longer file must not leave its old end behind.
            val output = context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("No output")
            val result = backup.export(output)
            val saved = resources.getString(R.string.backup_export_done, result.records, result.stands)
            if (result.missingPhotos == 0) {
                saved
            } else {
                saved + " " + resources.getString(R.string.backup_missing_photos, result.missingPhotos)
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) run(R.string.backup_import_failed) {
            val input = context.contentResolver.openInputStream(uri) ?: throw IOException("No input")
            val result = backup.import(input)
            resources.getString(
                R.string.backup_import_done, result.records, result.stands, result.waypoints, result.skipped
            )
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.backup), color = NightColors.onSurface) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                            tint = NightColors.onSurface
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = NightColors.background)
            )
        },
        containerColor = NightColors.background
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                stringResource(R.string.backup_text),
                style = NoxTheme.type.body,
                color = NightColors.onSurface
            )
            NoxButton(
                text = stringResource(R.string.backup_export),
                icon = Icons.Filled.FileUpload,
                enabled = !busy,
                loading = busy,
                onClick = {
                    val date = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())
                    exportLauncher.launch("noxvision-backup-$date.zip")
                },
                modifier = Modifier.fillMaxWidth()
            )
            NoxButton(
                text = stringResource(R.string.backup_import),
                icon = Icons.Filled.FileDownload,
                enabled = !busy,
                secondary = true,
                // File managers report zip files with different types.
                onClick = { importLauncher.launch(arrayOf("application/zip", "application/octet-stream", "application/x-zip-compressed")) },
                modifier = Modifier.fillMaxWidth()
            )
            message?.let { (text, failed) ->
                Text(
                    text,
                    style = NoxTheme.type.body,
                    color = if (failed) NightColors.error else NightColors.success
                )
            }
            Text(
                stringResource(R.string.backup_privacy_note),
                style = NoxTheme.type.bodySmall,
                color = NightColors.onBackground
            )
        }
    }
}
