package com.noxvision.app.ui.support

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.noxvision.app.R
import com.noxvision.app.billing.TipJarState
import com.noxvision.app.billing.TipTier
import com.noxvision.app.ui.LiveViewModel
import com.noxvision.app.ui.components.NoxCard
import com.noxvision.app.ui.components.SectionLabel
import com.noxvision.app.ui.components.StatusDot
import com.noxvision.app.ui.theme.NoxShapes
import com.noxvision.app.ui.theme.NoxSpacing
import com.noxvision.app.ui.theme.NoxTheme
import com.noxvision.app.util.findActivity

private const val ISSUES_URL = "https://github.com/nacl-dev/NoxVision/issues"

/**
 * Voluntary tips. Nothing is unlocked and nothing is promised; the page says plainly what the
 * money is used for. Reached only from "More" — the app never shows it unprompted.
 */
@Composable
fun SupportScreen(viewModel: LiveViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val colors = NoxTheme.colors
    val state by viewModel.tipJarState.collectAsState()
    val isSupporter by viewModel.isSupporter.collectAsState()

    LaunchedEffect(Unit) { viewModel.startTipJar() }

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(NoxSpacing.xs)) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), tint = colors.onSurface)
            }
            Text(stringResource(R.string.support_title), style = NoxTheme.type.title, color = colors.onBackground)
        }

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = NoxSpacing.l, vertical = NoxSpacing.s),
            verticalArrangement = Arrangement.spacedBy(NoxSpacing.l)
        ) {
            Text(stringResource(R.string.support_text), style = NoxTheme.type.body, color = colors.onSurface)

            if (isSupporter) {
                NoxCard(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.padding(NoxSpacing.l),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(NoxSpacing.m)
                    ) {
                        Icon(Icons.Filled.Favorite, contentDescription = null, tint = colors.primary)
                        Text(stringResource(R.string.support_supporter_thanks), style = NoxTheme.type.body, color = colors.onBackground)
                    }
                }
            }

            when (val s = state) {
                TipJarState.Loading -> Box(Modifier.fillMaxWidth().heightIn(min = 120.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.primary)
                }
                TipJarState.Unavailable -> Text(
                    stringResource(R.string.support_unavailable),
                    style = NoxTheme.type.bodySmall,
                    color = colors.onSurfaceMuted
                )
                is TipJarState.Ready -> Column(verticalArrangement = Arrangement.spacedBy(NoxSpacing.s)) {
                    s.offers.forEach { offer ->
                        TipButton(
                            label = stringResource(
                                when (offer.tier) {
                                    TipTier.SMALL -> R.string.support_tip_small
                                    TipTier.MEDIUM -> R.string.support_tip_medium
                                    TipTier.LARGE -> R.string.support_tip_large
                                }
                            ),
                            price = offer.formattedPrice,
                            onClick = { context.findActivity()?.let { viewModel.buyTip(it, offer) } }
                        )
                    }
                }
            }

            NoxCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(NoxSpacing.l), verticalArrangement = Arrangement.spacedBy(NoxSpacing.s)) {
                    SectionLabel(stringResource(R.string.support_uses_title))
                    listOf(
                        R.string.support_use_cameras,
                        R.string.support_use_models,
                        R.string.support_use_devices,
                        R.string.support_use_maintenance
                    ).forEach { res ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(NoxSpacing.m)) {
                            StatusDot(colors.primary)
                            Text(stringResource(res), style = NoxTheme.type.body, color = colors.onBackground)
                        }
                    }
                }
            }

            Text(stringResource(R.string.support_note_free), style = NoxTheme.type.bodySmall, color = colors.onSurfaceMuted)

            TextButton(onClick = {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, ISSUES_URL.toUri())) }
            }) {
                Text(stringResource(R.string.support_request_camera), color = colors.primary)
            }
            Spacer(Modifier.size(NoxSpacing.l))
        }
    }
}

@Composable
private fun TipButton(label: String, price: String, onClick: () -> Unit) {
    val colors = NoxTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(NoxShapes.medium)
            .background(colors.surface)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = NoxSpacing.l, vertical = NoxSpacing.m),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = NoxTheme.type.body, color = colors.onBackground, modifier = Modifier.weight(1f))
        Box(
            Modifier
                .clip(NoxShapes.pill)
                .background(colors.primary)
                .padding(horizontal = NoxSpacing.m, vertical = NoxSpacing.xs)
        ) {
            Text(price, style = NoxTheme.type.data, color = colors.onPrimary)
        }
    }
}
