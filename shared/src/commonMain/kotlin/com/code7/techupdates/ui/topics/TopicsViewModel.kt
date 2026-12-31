package com.code7.techupdates.ui.topics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.code7.techupdates.AppGraph
import com.code7.techupdates.data.TopicSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Shows, hides, orders and deletes topics. Deleting and resetting ask first. */
class TopicsViewModel(
    private val settings: TopicSettings,
) : ViewModel() {
    private val deletingId = MutableStateFlow<String?>(null)
    private val confirmingReset = MutableStateFlow(false)

    val uiState: StateFlow<TopicsUiState> =
        combine(settings.topics, deletingId, confirmingReset) { topics, deleting, resetting ->
            TopicsUiState(
                isLoading = false,
                topics = topics,
                deleting = topics.firstOrNull { it.id == deleting },
                confirmingReset = resetting,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), TopicsUiState())

    fun setVisible(
        id: String,
        visible: Boolean,
    ) {
        viewModelScope.launch { settings.setVisible(id, visible) }
    }

    fun move(
        id: String,
        toIndex: Int,
    ) {
        viewModelScope.launch { settings.move(id, toIndex) }
    }

    fun requestDelete(id: String) {
        deletingId.value = id
    }

    fun confirmDelete() {
        val id = deletingId.value ?: return
        deletingId.value = null
        viewModelScope.launch { settings.delete(id) }
    }

    fun requestReset() {
        confirmingReset.value = true
    }

    fun confirmReset() {
        confirmingReset.value = false
        viewModelScope.launch { settings.reset() }
    }

    fun dismissDialog() {
        deletingId.value = null
        confirmingReset.value = false
    }

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L

        val Factory =
            viewModelFactory {
                initializer { TopicsViewModel(AppGraph.container.topicSettings) }
            }
    }
}
