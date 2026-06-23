package eu.siacs.conversations.ui

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Process
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.security.keystore.UserNotAuthenticatedException
import android.util.Base64
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.widget.addTextChangedListener
import androidx.databinding.DataBindingUtil
import eu.siacs.conversations.R
import eu.siacs.conversations.databinding.ActivityDbPasswordBinding
import eu.siacs.conversations.medialib.extensions.beGone
import eu.siacs.conversations.medialib.extensions.beVisible
import eu.siacs.conversations.medialib.extensions.isGone
import eu.siacs.conversations.medialib.extensions.isVisible
import eu.siacs.conversations.persistance.DatabaseBackendProvider
import eu.siacs.conversations.persistance.DatabaseBackendProvider.DEFAULT_PASSPHRASE
import eu.siacs.conversations.persistance.DatabaseBackendProvider.KEYSTORE_ALIAS
import eu.siacs.conversations.utils.ThemeHelper
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey


abstract class DBPasswordBaseActivity : ActionBarActivity() {

    lateinit var binding: ActivityDbPasswordBinding

    private var mode: DBPasswordActivityMode = DBPasswordActivityMode.CHANGE_PASSWORD

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val pidToKill = intent.getIntExtra(EXTRA_PID_TO_KILL, 0)

        if (pidToKill != 0) {
            Process.killProcess(pidToKill);
        }

        if (!(getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager).isKeyguardSecure) {
            Toast.makeText(
                this,
                R.string.db_enable_keyguard,
                Toast.LENGTH_LONG
            )
                .show()

            finish()
        }

        setTheme(ThemeHelper.find(this))
        val override = ThemeHelper.findThemeOverrideStyle(this)
        if (override != null) {
            theme.applyStyle(override, true)
        }
        ThemeHelper.applyMaterialColors(this)

        intent.getStringExtra(EXTRA_MODE)?.let { mode ->
            DBPasswordActivityMode.values().forEach {
                if (it.name == mode) {
                    this.mode = it
                    return@let
                }
            }
        }

        this.binding = DataBindingUtil.setContentView(this, R.layout.activity_db_password)


        val prefs = getSharedPreferences(DatabaseBackendProvider.DB_PASSWORD_PREFERENCES, MODE_PRIVATE)

        binding.dbPasswordTimeout.setText(prefs.getInt(DatabaseBackendProvider.DB_PASSWORD_TIMEOUT, 3600).toString())

        if (mode == DBPasswordActivityMode.AUTHENTICATE_VIA_SYSTEM) {
            val cancellationSignal = CancellationSignal()
                .also {
                    it.setOnCancelListener {
                        finishPasswordFlow()
                    }
                }

            val callback = object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                    finish()
                }

                override fun onAuthenticationHelp(helpCode: Int, helpString: CharSequence?) {
                    Toast.makeText(
                        this@DBPasswordBaseActivity,
                        helpString,
                        Toast.LENGTH_LONG
                    )
                        .show()
                }

                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                    finishPasswordFlow()
                }

                override fun onAuthenticationFailed() {
                    finish()
                }
            }

            val promptInfo = BiometricPrompt.Builder(this)
                .setTitle(getString(R.string.db_password_title))
                .setSubtitle(getString(R.string.db_password_subtitle))
                .setAllowedAuthenticators(DEVICE_CREDENTIAL)
                .build()


            promptInfo.authenticate(cancellationSignal, ContextCompat.getMainExecutor(this), callback)
        }

        setSupportActionBar(binding.toolbarLayout.findViewById(R.id.toolbar))
        configureActionBar(supportActionBar)


        when (mode) {
            DBPasswordActivityMode.ENTER_PASSWORD -> {
                binding.dbNewPasswordLayout.beGone()
                binding.dbNewPasswordConfirmationLayout.beGone()
                binding.dbPasswordTimeoutLayout.beGone()
                binding.dbOldPasswordLayout.beVisible()
                binding.dbOldPasswordLayout.setHint(R.string.db_password)
            }
            DBPasswordActivityMode.CHANGE_PASSWORD -> {
                if (DatabaseBackendProvider.isPasswordCorrect(this, DEFAULT_PASSPHRASE)) {
                    binding.dbOldPasswordLayout.beGone()
                } else {
                    binding.dbOldPasswordLayout.beVisible()
                }

                binding.dbNewPasswordLayout.beVisible()
                binding.dbNewPasswordConfirmationLayout.beVisible()
                binding.dbPasswordTimeoutLayout.beVisible()
            }
            DBPasswordActivityMode.AUTHENTICATE_VIA_SYSTEM -> {
                binding.dbNewPasswordLayout.beGone()
                binding.dbNewPasswordConfirmationLayout.beGone()
                binding.dbPasswordTimeoutLayout.beGone()
                binding.dbOldPasswordLayout.beVisible()
            }
        }

        binding.dbOldPassword.addTextChangedListener {
            updateButton()
        }

        binding.dbNewPassword.addTextChangedListener {
            updateButton()
        }

        binding.dbNewPasswordConfirmation.addTextChangedListener {
            updateButton()
        }

        binding.buttonConfirm.setOnClickListener {
            val timeout = binding.dbPasswordTimeout.editableText.toString().ifEmpty { "0" }.toIntOrNull()
            if (timeout == null) {
                Toast.makeText(
                    this,
                    R.string.db_incorrect_password_timeout,
                    Toast.LENGTH_SHORT
                )
                    .show()

                return@setOnClickListener
            }

            when (mode) {
                DBPasswordActivityMode.ENTER_PASSWORD -> enterPassword(binding.dbOldPassword.editableText.toString(), timeout)
                DBPasswordActivityMode.CHANGE_PASSWORD -> changePassword(binding.dbOldPassword.editableText.toString(), binding.dbNewPassword.editableText.toString(), timeout)
                DBPasswordActivityMode.AUTHENTICATE_VIA_SYSTEM -> Unit
            }
        }

        updateButton()
    }

    private fun updateButton() {
        when (mode) {
            DBPasswordActivityMode.ENTER_PASSWORD -> {
                binding.buttonConfirm.beVisible()
                binding.buttonConfirm.isEnabled = binding.dbOldPassword.editableText.isNotBlank()
            }
            DBPasswordActivityMode.CHANGE_PASSWORD -> {
                binding.buttonConfirm.beVisible()
                binding.buttonConfirm.isEnabled = (binding.dbOldPasswordLayout.isGone() || binding.dbOldPassword.editableText.isNotBlank()) &&
                        (binding.dbOldPasswordLayout.isVisible() || binding.dbNewPassword.editableText.isNotBlank()) &&
                        binding.dbNewPassword.editableText.toString() == binding.dbNewPasswordConfirmation.editableText.toString()
            }
            DBPasswordActivityMode.AUTHENTICATE_VIA_SYSTEM -> binding.buttonConfirm.beGone()
        }
    }

    private fun enterPassword(password: String, timeout: Int) {
        if (!DatabaseBackendProvider.isPasswordCorrect(this, password)) {
            Toast.makeText(
                this,
                R.string.db_incorrect_password,
                Toast.LENGTH_SHORT
            )
                .show()
            return
        }

        if (storeEncryptedPassword(password, timeout)) {
            finishPasswordFlow()
        }
    }

    private fun changePassword(oldPassword: String, newPassword: String, timeout: Int) {
        if (!DatabaseBackendProvider.isPasswordCorrect(this, oldPassword)) {
            Toast.makeText(
                this,
                R.string.db_incorrect_password,
                Toast.LENGTH_SHORT
            )
                .show()
            return
        }


        DatabaseBackendProvider.updatePassword(this, oldPassword, newPassword)
        if (storeEncryptedPassword(newPassword, timeout)) {
            finishPasswordFlow()
        }
    }

    private fun getCipher(timeout: Int, timeoutChanged: Boolean): Cipher? {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply {
            load(null)
        }

        val secreteKeyEntry = keyStore.getEntry(KEYSTORE_ALIAS, null) as? KeyStore.SecretKeyEntry

        val secretKey: SecretKey

        if (secreteKeyEntry != null && !timeoutChanged) {
            secretKey = secreteKeyEntry.secretKey
        } else {
            if (secreteKeyEntry != null) {
                keyStore.deleteEntry(KEYSTORE_ALIAS)
            }

            val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");

            val builder = KeyGenParameterSpec.Builder(KEYSTORE_ALIAS,
                KeyProperties.PURPOSE_DECRYPT or KeyProperties.PURPOSE_ENCRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setUserAuthenticationRequired(true);

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                builder.setUserAuthenticationParameters(timeout, KeyProperties.AUTH_DEVICE_CREDENTIAL);
            } else {
                builder.setUserAuthenticationValidityDurationSeconds(timeout);
            }

            keyGenerator.init(builder.build());

            secretKey = keyGenerator.generateKey()
        }

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")

        try {
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        } catch (e: Exception) {
            if (e is UserNotAuthenticatedException) {
                val cancellationSignal = CancellationSignal()
                    .also {
                        it.setOnCancelListener {
                            finishPasswordFlow()
                        }
                    }

                val callback = object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        finish()
                    }

                    override fun onAuthenticationHelp(helpCode: Int, helpString: CharSequence?) {
                        Toast.makeText(
                            this@DBPasswordBaseActivity,
                            helpString,
                            Toast.LENGTH_LONG
                        )
                            .show()
                    }

                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        binding.buttonConfirm.performClick()
                    }

                    override fun onAuthenticationFailed() {
                        finish()
                    }
                }

                val promptInfo = BiometricPrompt.Builder(this)
                    .setTitle(getString(R.string.db_password_title))
                    .setSubtitle(getString(R.string.db_password_subtitle))
                    .setAllowedAuthenticators(DEVICE_CREDENTIAL)
                    .build()


                promptInfo.authenticate(cancellationSignal, ContextCompat.getMainExecutor(this), callback)

                return null
            }
        }

        return cipher
    }

    private fun storeEncryptedPassword(password: String, timeout: Int): Boolean {
        if (password.isEmpty()) {
            return true
        }

        val prefs = getSharedPreferences(DatabaseBackendProvider.DB_PASSWORD_PREFERENCES, MODE_PRIVATE)

        val timeoutChanged = prefs.getInt(DatabaseBackendProvider.DB_PASSWORD_TIMEOUT, 3600) != timeout

        val cipher = getCipher(timeout, timeoutChanged) ?: return false

        val iv = cipher.iv
        val encryptedPassword = cipher.doFinal(password.toByteArray())

        prefs.edit(commit = true) {
            putString(DatabaseBackendProvider.DB_PASSWORD_IV, Base64.encodeToString(iv, Base64.DEFAULT))
                .putString(DatabaseBackendProvider.DB_PASSWORD_ENCRYPTED, Base64.encodeToString(encryptedPassword, Base64.DEFAULT))
                .putInt(DatabaseBackendProvider.DB_PASSWORD_TIMEOUT, timeout)
        }

        return true
    }

    private fun finishPasswordFlow() {
        if (Process.myProcessName().contains("dbPassword")) {
            val pidToKill = intent.getIntExtra(EXTRA_PID_TO_KILL, 0)
            Process.killProcess(pidToKill);

            val intent = Intent(this, ConversationActivity::class.java)
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            startActivity(intent)

            Process.killProcess(Process.myPid())
        } else {
            finish()
        }
    }

    companion object {
        const val EXTRA_PID_TO_KILL = "pidToKill";
        const val EXTRA_MODE = "mode";
    }
}


enum class DBPasswordActivityMode {
    ENTER_PASSWORD,
    CHANGE_PASSWORD,
    AUTHENTICATE_VIA_SYSTEM
}