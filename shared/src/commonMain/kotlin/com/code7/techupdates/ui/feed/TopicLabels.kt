package com.code7.techupdates.ui.feed

import androidx.compose.runtime.Composable
import com.code7.techupdates.domain.FeedTopic
import com.code7.techupdates.domain.Topic
import com.code7.techupdates.resources.Res
import com.code7.techupdates.resources.feed_tab_latest
import com.code7.techupdates.resources.feed_tab_this_week
import com.code7.techupdates.resources.feed_tab_top
import com.code7.techupdates.resources.topic_ai
import com.code7.techupdates.resources.topic_all
import com.code7.techupdates.resources.topic_hardware
import com.code7.techupdates.resources.topic_ml
import com.code7.techupdates.resources.topic_programming
import com.code7.techupdates.resources.topic_security
import com.code7.techupdates.resources.topic_space
import com.code7.techupdates.resources.topic_startups
import com.code7.techupdates.resources.topic_tag_ml
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Chip label (JS `t.label`), localisable. */
val Topic.labelRes: StringResource
    get() =
        when (this) {
            Topic.ALL -> Res.string.topic_all
            Topic.AI -> Res.string.topic_ai
            Topic.ML -> Res.string.topic_ml
            Topic.SECURITY -> Res.string.topic_security
            Topic.PROGRAMMING -> Res.string.topic_programming
            Topic.HARDWARE -> Res.string.topic_hardware
            Topic.SPACE -> Res.string.topic_space
            Topic.STARTUPS -> Res.string.topic_startups
        }

/** Card tag (JS `t.tag || t.label`). */
val Topic.tagRes: StringResource
    get() = if (this == Topic.ML) Res.string.topic_tag_ml else labelRes

val FeedTab.labelRes: StringResource
    get() =
        when (this) {
            FeedTab.TOP -> Res.string.feed_tab_top
            FeedTab.LATEST -> Res.string.feed_tab_latest
            FeedTab.WEEK -> Res.string.feed_tab_this_week
        }

/** The full name, on sidebar rows. */
@Composable
internal fun FeedTopic.rowLabel(): String = builtIn?.let { stringResource(it.labelRes) } ?: label

/** The short name on chips and story cards. */
@Composable
internal fun FeedTopic.tagLabel(): String = builtIn?.let { stringResource(it.tagRes) } ?: tag

/** The end of the chip's and row's test tag, `<screen>-topic-<this>`. */
internal val FeedTopic.testName: String get() = builtIn?.name?.lowercase() ?: id
