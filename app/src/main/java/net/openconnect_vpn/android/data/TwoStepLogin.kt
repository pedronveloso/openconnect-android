package net.openconnect_vpn.android.data

import org.infradead.libopenconnect.LibOpenConnect
import org.infradead.libopenconnect.LibOpenConnect.AuthForm
import org.infradead.libopenconnect.LibOpenConnect.FormOpt

/**
 * Some servers ask for the username and then, in a second form, the password.
 * Both are asked for at once, and the password is kept here for the second step.
 */
class TwoStepLogin {
    var heldPassword: String? = null
        private set
    var heldSave: Boolean = false
        private set

    fun hold(password: String, save: Boolean) {
        heldPassword = password
        heldSave = save
    }

    /** The password goes to one form at most, whatever that form turns out to be. */
    fun forget() {
        heldPassword = null
    }

    companion object {
        private val AuthForm.inputs: List<FormOpt>
            get() = opts.filter {
                (it.flags and LibOpenConnect.OC_FORM_OPT_IGNORE.toLong()) == 0L &&
                    (it.type == LibOpenConnect.OC_FORM_OPT_TEXT || it.type == LibOpenConnect.OC_FORM_OPT_PASSWORD)
            }

        /**
         * Where a password-only form saved its password before the app noted the key:
         * the one saved form holding a single value beside its "save password" flag.
         * Null when there is none, or more than one and no way to tell them apart.
         */
        @JvmStatic
        fun savedPasswordKey(prefs: Map<String, *>): String? = prefs.keys
            .filter { it.startsWith("FORMDATA-") && it.endsWith(SAVE_FLAG) }
            .mapNotNull { flag ->
                val prefix = flag.removeSuffix(SAVE_FLAG)
                prefs.keys.singleOrNull { it.startsWith(prefix) && it != flag }
            }
            .singleOrNull()

        private const val SAVE_FLAG = "savePass"

        /** A first step: the username and nothing else to type. */
        @JvmStatic
        fun asksOnlyForUsername(form: AuthForm): Boolean {
            val only = form.inputs.singleOrNull() ?: return false
            return only.type == LibOpenConnect.OC_FORM_OPT_TEXT && only.name == "username"
        }

        /**
         * A second step the held password may answer: nothing but the password, and
         * no complaint. A one-time code or a challenge goes to the user instead.
         */
        @JvmStatic
        fun asksOnlyForPassword(form: AuthForm): Boolean {
            val only = form.inputs.singleOrNull() ?: return false
            return only.type == LibOpenConnect.OC_FORM_OPT_PASSWORD && only.name == "password" &&
                form.error.isNullOrEmpty()
        }
    }
}
