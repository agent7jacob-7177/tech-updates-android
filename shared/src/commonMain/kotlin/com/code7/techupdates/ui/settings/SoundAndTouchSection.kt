package com.code7.techupdates.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.settings_section_sound_touch
import com.code7.techupdates.resources.settings_sounds
import com.code7.techupdates.resources.settings_sounds_summary
import com.code7.techupdates.resources.settings_vibration
import com.code7.techupdates.resources.settings_vibration_summary
import com.code7.techupdates.ui.feedback.FeedbackEvent
import com.code7.techupdates.ui.feedback.LocalFeedbackSwitches
import com.code7.techupdates.ui.feedback.LocalTouchFeedback
import com.code7.techupdates.ui.feedback.deviceHasHaptics
import org.jetbrains.compose.resources.stringResource

/**
 * "Sound and touch" card. Switching one on plays SELECT with the new value already applied (the stored value
 * comes back later); switching off plays nothing. No "Vibration" row on a device without haptics.
 */
@Composable
internal fun SoundAndTouchSection(
    state: SettingsUiState,
    actions: SettingsActions,
) {
    val feedback = LocalTouchFeedback.current
    val switches = LocalFeedbackSwitches.current
    SectionLabel(stringResource(Res.string.settings_section_sound_touch))
    SettingsCard(CardIndex.SOUND_AND_TOUCH) {
        SwitchRow(
            title = stringResource(Res.string.settings_sounds),
            summary = stringResource(Res.string.settings_sounds_summary),
            checked = state.soundsOn,
            onChange = { on ->
                switches.sounds = on
                actions.onSoundsChange(on)
                if (on) feedback.play(FeedbackEvent.SELECT)
            },
            modifier = Modifier.testTag("settings-sounds"),
        )
        if (deviceHasHaptics()) {
            CardDivider()
            SwitchRow(
                title = stringResource(Res.string.settings_vibration),
                summary = stringResource(Res.string.settings_vibration_summary),
                checked = state.vibrationOn,
                onChange = { on ->
                    switches.vibration = on
                    actions.onVibrationChange(on)
                    if (on) feedback.play(FeedbackEvent.SELECT)
                },
                modifier = Modifier.testTag("settings-vibration"),
            )
        }
    }
}
