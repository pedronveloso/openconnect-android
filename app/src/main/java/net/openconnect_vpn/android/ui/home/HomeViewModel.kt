package net.openconnect_vpn.android.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import net.openconnect_vpn.android.R
import net.openconnect_vpn.android.data.ProfileRepository
import net.openconnect_vpn.android.data.Prompts
import net.openconnect_vpn.android.data.VpnRepository

class HomeViewModel(application: Application) : AndroidViewModel(application) {
    val vpn = VpnRepository()
    val profiles = ProfileRepository()

    private val stepNames = application.resources.getStringArray(R.array.connection_states).toList()

    val state: StateFlow<HomeUiState> =
        combine(vpn.snapshot, profiles.profiles, Prompts.current) { snapshot, list, prompt ->
            homeUiState(snapshot, list, stepNames).copy(prompt = prompt)
        }
            .stateIn(viewModelScope, SharingStarted.Eagerly, HomeUiState())
}
