package com.code7.techupdates.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.code7.techupdates.ui.components.SegmentedControl
import com.code7.techupdates.ui.components.riseIn
import com.code7.techupdates.ui.theme.Code7Theme
import com.code7.techupdates.ui.theme.tag

private val CardShape = RoundedCornerShape(16.dp)
private val CardPadding = 14.dp
private val BlockPadding = 11.dp

/** SegmentedControl's touch target already extends this far above and below its visible track. */
private val TrackInset = 5.dp

/** Right-pointing chevron. */
internal val ChevronIcon: ImageVector =
    ImageVector
        .Builder(
            name = "Chevron",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
            autoMirror = true,
        ).path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(9f, 6f)
            lineToRelative(6f, 6f)
            lineToRelative(-6f, 6f)
        }.build()

/** Uppercase on screen; TalkBack reads [text] as written, as a heading. */
@Composable
internal fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.tag.copy(fontSize = 10.5.sp, letterSpacing = 1.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier =
            Modifier
                .padding(start = 2.dp, end = 2.dp, top = 12.dp, bottom = 6.dp)
                .clearAndSetSemantics {
                    this.text = AnnotatedString(text)
                    heading()
                },
    )
}

/** A group of settings; [index] staggers its entrance. */
@Composable
internal fun SettingsCard(
    index: Int,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.riseIn(index).fillMaxWidth(),
        shape = CardShape,
        color = colors.surfaceContainerLow,
        contentColor = colors.onSurface,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Column(content = content)
    }
}

@Composable
internal fun CardDivider() {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

/** A titled segmented choice, with room for [extra] content under it. */
@Composable
internal fun ChoiceBlock(
    title: String,
    items: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    testIds: List<String> = emptyList(),
    extra: @Composable () -> Unit = {},
) {
    Column(
        Modifier.padding(
            start = CardPadding,
            end = CardPadding,
            top = BlockPadding,
            bottom = BlockPadding - TrackInset,
        ),
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        SegmentedControl(
            items,
            selected,
            onSelect,
            Modifier.padding(top = 8.dp - TrackInset),
            testIds = testIds,
        )
        extra()
    }
}

/** A row at least one touch target high; [modifier] carries its click or toggle. */
@Composable
internal fun SettingsRow(
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    trailing: @Composable () -> Unit,
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(horizontal = CardPadding, vertical = BlockPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (summary != null) {
                Text(
                    summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        trailing()
    }
}

/** A [SettingsRow] with a switch; the whole row toggles it. */
@Composable
internal fun SwitchRow(
    title: String,
    summary: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    SettingsRow(
        title = title,
        summary = summary,
        modifier =
            modifier.toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onChange,
            ),
    ) {
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

/** Decorative: the row says what it does. */
@Composable
internal fun RowIcon(painter: Painter) {
    Icon(
        painter,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(16.dp),
    )
}

@Preview
@Composable
private fun SettingsCardPreview() {
    Code7Theme(dynamicColor = false) {
        Surface {
            Column(Modifier.padding(16.dp)) {
                SectionLabel("Appearance")
                SettingsCard(index = 0) {
                    ChoiceBlock("Theme", listOf("System", "Light", "Dark"), selected = 1, onSelect = {})
                }
            }
        }
    }
}
