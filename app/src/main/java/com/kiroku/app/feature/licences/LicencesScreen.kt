package com.kiroku.app.feature.licences

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kiroku.app.R
import com.kiroku.app.core.designsystem.DetailRow
import com.kiroku.app.core.designsystem.PageScaffold
import com.kiroku.app.core.designsystem.READABLE_WIDTH
import com.kiroku.app.core.designsystem.RowGroup
import com.kiroku.app.core.designsystem.ScreenTopBar
import com.kiroku.app.core.designsystem.Section
import com.kiroku.app.core.designsystem.SectionHeading
import com.kiroku.app.core.designsystem.pagePadding
import com.kiroku.app.core.designsystem.rememberLinkOpener
import com.kiroku.app.core.network.KIROKU_CONTACT_URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Under which terms Kiroku and the software in it may be used. The licences of that software ask for this page. */
@Composable
fun LicencesScreen(
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val apacheLicence = rememberApacheLicence()
    PageScaffold(
        modifier = modifier,
        topBar = {
            ScreenTopBar(
                title = stringResource(R.string.licences_title),
                onBack = onBack,
                scrollBehavior = scrollBehavior,
            )
        },
    ) { contentPadding ->
        LazyColumn(
            modifier =
            Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = pagePadding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "kiroku") { KirokuLicence() }
            item(key = "software") { IncludedSoftware(modifier = Modifier.padding(top = 12.dp)) }
            item(key = "apache") {
                SectionHeading(text = stringResource(R.string.licences_apache), modifier = Modifier.padding(top = 12.dp))
            }
            items(apacheLicence) { paragraph ->
                Text(
                    text = paragraph,
                    modifier = Modifier.widthIn(max = READABLE_WIDTH),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun KirokuLicence() {
    val openLink = rememberLinkOpener()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = stringResource(R.string.licences_kiroku),
            modifier = Modifier.widthIn(max = READABLE_WIDTH),
            style = MaterialTheme.typography.bodyLarge,
        )
        RowGroup {
            row { shapes ->
                DetailRow(
                    title = stringResource(R.string.licences_gpl),
                    shapes = shapes,
                    supportingText = stringResource(R.string.licences_gpl_owner),
                    leadingIconRes = R.drawable.ic_licence,
                    trailingIconRes = R.drawable.ic_open_in_new,
                    onClick = { openLink(KIROKU_LICENCE_URL) },
                )
            }
        }
    }
}

@Composable
private fun IncludedSoftware(modifier: Modifier = Modifier) {
    Section(title = stringResource(R.string.licences_software), modifier = modifier) {
        RowGroup {
            IncludedPart.entries.forEach { part ->
                row { shapes ->
                    DetailRow(
                        title = stringResource(part.nameRes),
                        shapes = shapes,
                        supportingText = stringResource(part.licenceRes),
                    )
                }
            }
        }
    }
}

/** What the app is built with. The page names every owner, and docs/DEPENDENCIES.md the single libraries. */
private enum class IncludedPart(
    @param:StringRes val nameRes: Int,
    @param:StringRes val licenceRes: Int,
) {
    JETPACK(R.string.licences_jetpack, R.string.licences_jetpack_owner),
    KOTLIN(R.string.licences_kotlin, R.string.licences_kotlin_owner),
    SQUARE(R.string.licences_square, R.string.licences_square_owner),
    COIL(R.string.licences_coil, R.string.licences_coil_owner),
    ICONS(R.string.licences_icons, R.string.licences_icons_owner),
    PUBLIC_SUFFIXES(R.string.licences_public_suffixes, R.string.licences_public_suffixes_owner),
}

@Composable
private fun rememberApacheLicence(): List<String> {
    val resources = LocalResources.current
    val paragraphs by produceState(initialValue = emptyList<String>(), resources) {
        value =
            withContext(Dispatchers.IO) {
                resources.openRawResource(R.raw.apache_license_2_0).bufferedReader().use { it.readText() }.toParagraphs()
            }
    }
    return paragraphs
}

/** The text of a licence comes with lines of a fixed length. Joined, every paragraph fills the width it is given. */
internal fun String.toParagraphs(): List<String> = split(blankLines)
    .map { paragraph -> paragraph.lines().joinToString(" ") { it.trim() }.trim() }
    .filter(String::isNotEmpty)

private val blankLines = Regex("""\n\s*\n""")

private const val KIROKU_LICENCE_URL = "$KIROKU_CONTACT_URL/blob/main/LICENSE"
