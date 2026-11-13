package com.tvguide.app.ui.notice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tvguide.app.domain.network.MobileDataNotice
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Connects the "Using mobile data" strip to [MobileDataNotice]: whether it shows, and its two buttons. */
@HiltViewModel
class MobileDataNoticeViewModel @Inject constructor(private val notice: MobileDataNotice) : ViewModel() {
    /** True while the strip should be on screen. Collecting this keeps the dismissal bookkeeping running. */
    val visible: StateFlow<Boolean> = notice.visible
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), false)

    /** The X: hide the strip until Wi-Fi availability changes. */
    fun dismiss() {
        viewModelScope.launch { notice.dismiss() }
    }

    /** "Turn off": switch the mobile-data setting off. */
    fun turnOff() {
        viewModelScope.launch { notice.turnOff() }
    }

    /** "Undo" after [turnOff]. */
    fun undoTurnOff() {
        viewModelScope.launch { notice.undoTurnOff() }
    }

    private companion object {
        /** Keeps the state alive over a rotation. */
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
