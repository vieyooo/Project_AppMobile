package id.ac.stmi.project_appmobile

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.exceptions.ClearCredentialException
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch


object SessionManager {

    private fun prefs(context: Context) =
        context.getSharedPreferences(LoginActivity.PREF_NAME, Context.MODE_PRIVATE)

    fun getName(context: Context): String =
        prefs(context).getString(LoginActivity.KEY_NAME, null) ?: "-"

    fun getPhone(context: Context): String =
        prefs(context).getString(LoginActivity.KEY_PHONE, null) ?: "-"

    /**
     * Hapus seluruh sesi lalu kembali ke LoginActivity.
     * Flag NEW_TASK + CLEAR_TASK membersihkan back stack, jadi tombol Back
     * di LoginActivity tidak akan membawa user kembali ke halaman katalog.
     */
    fun logout(activity: Activity) {
        Firebase.auth.signOut()

        // Lupakan akun Google yang dipilih, supaya login berikutnya bisa ganti akun
        val credentialManager = CredentialManager.create(activity.applicationContext)
        CoroutineScope(Dispatchers.Main).launch {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: ClearCredentialException) {
                android.util.Log.e("SESSION", "Gagal membersihkan kredensial", e)
            }
        }
        prefs(activity).edit().clear().apply()

        val intent = Intent(activity, LoginActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }
        activity.startActivity(intent)
        activity.finish()
    }
}