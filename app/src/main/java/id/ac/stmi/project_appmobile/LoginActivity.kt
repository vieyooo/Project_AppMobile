package id.ac.stmi.project_appmobile

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.util.Patterns
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.lifecycleScope
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class LoginActivity : AppCompatActivity() {

    private val auth by lazy { Firebase.auth }

    private lateinit var tilName: TextInputLayout
    private lateinit var tilPhone: TextInputLayout
    private lateinit var tilEmail: TextInputLayout
    private lateinit var tilPassword: TextInputLayout
    private lateinit var etName: TextInputEditText
    private lateinit var etPhone: TextInputEditText
    private lateinit var etEmail: TextInputEditText
    private lateinit var etPassword: TextInputEditText
    private lateinit var btnSubmit: MaterialButton
    private lateinit var btnGoogle: MaterialButton
    private lateinit var tvForgot: TextView
    private lateinit var tvToggleMode: TextView

    private var isRegister = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Sesi Firebase masih ada -> langsung ke katalog
        if (auth.currentUser != null) {
            goToCatalog()
            return
        }

        setContentView(R.layout.activity_login)
        applySystemBarInsets(findViewById(R.id.loginRoot))

        tilName = findViewById(R.id.tilName)
        tilPhone = findViewById(R.id.tilPhone)
        tilEmail = findViewById(R.id.tilEmail)
        tilPassword = findViewById(R.id.tilPassword)
        etName = findViewById(R.id.editTextText)
        etPhone = findViewById(R.id.editTextPhone)
        etEmail = findViewById(R.id.etEmail)
        etPassword = findViewById(R.id.etPassword)
        btnSubmit = findViewById(R.id.button)
        btnGoogle = findViewById(R.id.btnGoogle)
        tvForgot = findViewById(R.id.tvForgot)
        tvToggleMode = findViewById(R.id.tvToggleMode)

        isRegister = savedInstanceState?.getBoolean(STATE_REGISTER) ?: false
        renderMode()

        btnSubmit.setOnClickListener { submit() }
        btnGoogle.setOnClickListener { signInWithGoogle() }
        tvForgot.setOnClickListener { resetPassword() }
        tvToggleMode.setOnClickListener {
            isRegister = !isRegister
            clearErrors()
            renderMode()
        }
        etPassword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                if (btnSubmit.isEnabled) submit()
                true
            } else {
                false
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_REGISTER, isRegister)
    }

    /** Satu halaman untuk dua mode: Masuk dan Daftar. */
    private fun renderMode() {
        val registerOnly = if (isRegister) View.VISIBLE else View.GONE
        findViewById<View>(R.id.textView4).visibility = registerOnly
        findViewById<View>(R.id.textView5).visibility = registerOnly
        tilName.visibility = registerOnly
        tilPhone.visibility = registerOnly
        tvForgot.visibility = if (isRegister) View.GONE else View.VISIBLE

        btnSubmit.text = if (isRegister) "DAFTAR  ➔" else "MASUK  ➔"
        tvToggleMode.text =
            if (isRegister) "Sudah punya akun? Masuk" else "Belum punya akun? Daftar"
    }

    private fun clearErrors() {
        tilName.error = null
        tilPhone.error = null
        tilEmail.error = null
        tilPassword.error = null
    }

    private fun submit() {
        val name = etName.text.toString().trim()
        val phone = etPhone.text.toString().trim()
        val email = etEmail.text.toString().trim()
        val password = etPassword.text.toString()

        clearErrors()
        var valid = true

        if (isRegister) {
            if (name.isEmpty()) {
                tilName.error = "Nama customer wajib diisi"
                valid = false
            }
            if (!PHONE_REGEX.matches(phone)) {
                tilPhone.error = "Nomor HP tidak valid (contoh: 082213232393)"
                valid = false
            }
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            tilEmail.error = "Email tidak valid"
            valid = false
        }
        if (password.isEmpty() || (isRegister && password.length < 6)) {
            tilPassword.error = "Password minimal 6 karakter"
            valid = false
        }
        if (!valid) return

        setLoading(true)
        if (isRegister) register(name, phone, email, password) else login(email, password)
    }

    private fun register(name: String, phone: String, email: String, password: String) {
        auth.createUserWithEmailAndPassword(email, password)
            .addOnSuccessListener { result ->
                val user = result.user ?: return@addOnSuccessListener
                val profile = UserProfileChangeRequest.Builder()
                    .setDisplayName(name)
                    .build()
                // Akun sudah jadi; tetap lanjut walaupun simpan nama gagal
                user.updateProfile(profile).addOnCompleteListener {
                    onSignedIn(user, name, phone)
                }
            }
            .addOnFailureListener { showError(it) }
    }

    private fun login(email: String, password: String) {
        auth.signInWithEmailAndPassword(email, password)
            .addOnSuccessListener { result ->
                result.user?.let { onSignedIn(it) }
            }
            .addOnFailureListener { showError(it) }
    }

    /** Login/daftar Google: akun baru otomatis dibuat oleh Firebase. */
    private fun signInWithGoogle() {
        clearErrors()
        setLoading(true)

        // default_web_client_id dibuat otomatis dari google-services.json
        val option = GetSignInWithGoogleOption
            .Builder(getString(R.string.default_web_client_id))
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(option)
            .build()

        lifecycleScope.launch {
            try {
                val credential = CredentialManager.create(this@LoginActivity)
                    .getCredential(this@LoginActivity, request)
                    .credential

                if (credential is CustomCredential &&
                    credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                    firebaseAuthWithGoogle(idToken)
                } else {
                    setLoading(false)
                    toast("Jenis akun tidak didukung")
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w(TAG, "Login Google dibatalkan", e)
                setLoading(false)
            } catch (e: NoCredentialException) {
                Log.w(TAG, "Tidak ada akun Google", e)
                setLoading(false)
                toast("Tambahkan akun Google di perangkat ini dulu")
            } catch (e: GetCredentialException) {
                Log.e(TAG, "Login Google gagal", e)
                setLoading(false)
                toast("Login Google gagal: ${e.localizedMessage}")
            }
        }
    }

    private fun firebaseAuthWithGoogle(idToken: String) {
        auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null))
            .addOnSuccessListener { result ->
                result.user?.let { onSignedIn(it) }
            }
            .addOnFailureListener { showError(it) }
    }

    private fun resetPassword() {
        val email = etEmail.text.toString().trim()
        clearErrors()
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            tilEmail.error = "Isi email akun Anda dulu"
            return
        }
        auth.sendPasswordResetEmail(email)
            .addOnSuccessListener {
                toast("Jika email terdaftar, tautan reset password akan dikirim")
            }
            .addOnFailureListener { showError(it) }
    }

    /** Simpan data profil lokal supaya SessionManager tetap bisa dipakai halaman lain. */
    private fun onSignedIn(user: FirebaseUser, name: String? = null, phone: String? = null) {
        val displayName = name
            ?: user.displayName?.takeIf { it.isNotBlank() }
            ?: user.email?.substringBefore("@")
            ?: "Customer"

        getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_NAME, displayName)
            .putString(KEY_PHONE, phone)
            .apply()

        toast("Selamat datang, $displayName!")
        goToCatalog()
    }

    private fun showError(e: Exception) {
        setLoading(false)
        when (e) {
            // WeakPassword harus dicek sebelum InvalidCredentials (turunannya)
            is FirebaseAuthWeakPasswordException -> tilPassword.error = "Password terlalu lemah"
            is FirebaseAuthUserCollisionException -> tilEmail.error = "Email sudah terdaftar"
            is FirebaseAuthInvalidCredentialsException,
            is FirebaseAuthInvalidUserException -> tilPassword.error = "Email atau password salah"
            is FirebaseNetworkException -> toast("Tidak ada koneksi internet")
            is FirebaseTooManyRequestsException -> toast("Terlalu banyak percobaan, coba lagi nanti")
            else -> toast("Gagal: ${e.localizedMessage}")
        }
    }

    private fun setLoading(loading: Boolean) {
        btnSubmit.isEnabled = !loading
        btnGoogle.isEnabled = !loading
        tvToggleMode.isEnabled = !loading
        if (loading) btnSubmit.text = "MEMPROSES..." else renderMode()
    }

    private fun toast(message: String) =
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    private fun goToCatalog() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    companion object {
        const val PREF_NAME = "customer_session"
        const val KEY_NAME = "KEY_NAME"
        const val KEY_PHONE = "KEY_PHONE"

        private const val TAG = "LOGIN"
        private const val STATE_REGISTER = "STATE_REGISTER"

        // Format nomor HP Indonesia: diawali 08, total 10-13 digit
        private val PHONE_REGEX = Regex("^08\\d{8,11}$")
    }
}