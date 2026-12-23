package com.noxvision.app.ui.hunting

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noxvision.app.hunting.maps.MapSource

/** Source line the map licences require on every map view. Dark on light like the map itself. */
@Composable
internal fun MapAttribution(source: MapSource, modifier: Modifier = Modifier) {
    val text = remember(source) {
        val linkStyle = TextLinkStyles(SpanStyle(textDecoration = TextDecoration.Underline))
        buildAnnotatedString {
            source.attribution().forEach { (part, url) ->
                if (url == null) append(part) else withLink(LinkAnnotation.Url(url, linkStyle)) { append(part) }
            }
        }
    }
    Text(
        text = text,
        color = Color.Black,
        fontSize = 11.sp,
        modifier = modifier
            .background(Color.White.copy(alpha = 0.75f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}
