package net.openconnect_vpn.android.data

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** A text box of the server's login form. */
data class LoginField(
    val id: String,
    val label: String,
    val value: String,
    val secret: Boolean,
    val numeric: Boolean = false,
    /** The server's name for it, such as "username". */
    val name: String = "",
)

/** A drop-down of the server's login form, such as the group. */
data class LoginSelect(
    val id: String,
    val label: String,
    val choices: List<String>,
    val selected: Int,
)

/** What the user can do with a login form. */
interface LoginResponder {
    fun edit(id: String, value: String)

    fun choose(id: String, index: Int)

    fun setSavePassword(save: Boolean)

    fun submit()

    fun cancel()
}

interface CertificateResponder {
    fun reject()

    fun acceptOnce()

    fun acceptAlways()
}

/** Something the connection is waiting for the user to answer. */
@Immutable
sealed interface Prompt {
    data class Login(
        val profileName: String,
        val fields: List<LoginField>,
        val selects: List<LoginSelect>,
        /** Null when there is no password to save. */
        val savePassword: Boolean?,
        val banner: String? = null,
        val message: String? = null,
        val error: String? = null,
        val responder: LoginResponder,
    ) : Prompt

    data class Certificate(
        val host: String,
        val reason: String,
        val sha1: String,
        val responder: CertificateResponder,
    ) : Prompt
}

/**
 * The prompt on screen. The service asks its dialogs to show themselves while an
 * activity is in front, and they do so by publishing here.
 */
object Prompts {
    private val mutablePrompt = MutableStateFlow<Prompt?>(null)
    val current: StateFlow<Prompt?> = mutablePrompt.asStateFlow()

    @JvmStatic
    fun show(prompt: Prompt) {
        mutablePrompt.value = prompt
    }

    @JvmStatic
    fun clear() {
        mutablePrompt.value = null
    }
}
