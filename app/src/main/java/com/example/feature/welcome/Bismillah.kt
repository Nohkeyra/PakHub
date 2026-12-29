package com.example.feature.welcome

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.WawasanTheme

/** The Basmalah in square Kufic, vectorised from the lettering Noh supplied, with its meaning below. */
@Composable
fun Bismillah(modifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.onBackground
    val allah = MaterialTheme.colorScheme.primary
    val art = remember(ink, allah) {
        ImageVector.Builder(
            defaultWidth = 304.dp,
            defaultHeight = 24.dp,
            viewportWidth = 1836f,
            viewportHeight = 146f,
        )
            .addPath(pathData = addPathNodes(BISMILLAH_REST), fill = SolidColor(ink))
            .addPath(pathData = addPathNodes(BISMILLAH_ALLAH), fill = SolidColor(allah))
            .build()
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Image(
            painter = rememberVectorPainter(art),
            contentDescription = stringResource(R.string.bismillah),
            modifier = Modifier.widthIn(max = 304.dp).fillMaxWidth().aspectRatio(1836f / 146f),
        )
        Text(
            stringResource(R.string.bismillah_meaning),
            style = MaterialTheme.typography.bodyMedium,
            color = WawasanTheme.colors.textMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 304.dp),
        )
    }
}

private const val BISMILLAH_REST =
    "M1233 0H1320V1H1233ZM1347 0H1377V1H1347ZM1405 0H1434V1H1405ZM1462 0H1492V1H1462ZM1 1H145V59H172V1H20" +
    "2V59H345V30H230V1H431V30H374V88H57V30H30V116H87V145H0V59H1ZM115 30H87V59H115ZM459 1H488V145H230V116H" +
    "402V59H431V116H459ZM516 1H545V145H516ZM574 1H603V59H689V1H718V59H745V1H833V59H1004V30H861V1H1090V30H" +
    "1033V88H574ZM631 1H660V30H631ZM803 30H774V59H803ZM1119 1H1147V145H574V116H1061V59H1090V116H1119ZM117" +
    "5 1H1205V145H1175ZM1520 1H1606V59H1635V1H1663V59H1691V1H1721V59H1749V1H1778V59H1807V1H1836V59H1835V8" +
    "8H1549V116H1778V145H1520ZM1578 30H1549V59H1578ZM115 116H145V145H115ZM172 116H202V145H172ZM1807 116H1" +
    "835V145H1807ZM1233 145H1434V146H1233ZM1462 145H1492V146H1462Z"

private const val BISMILLAH_ALLAH =
    "M1233 1H1320V116H1347V1H1377V116H1405V1H1434V145H1233V59H1290V30H1233ZM1462 1H1492V145H1462ZM1290 88" +
    "H1262V116H1290Z"
