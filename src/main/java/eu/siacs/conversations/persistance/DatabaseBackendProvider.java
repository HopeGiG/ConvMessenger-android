package eu.siacs.conversations.persistance;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Process;
import android.security.keystore.UserNotAuthenticatedException;
import android.util.Base64;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.InvalidAlgorithmParameterException;
import java.security.InvalidKeyException;
import java.security.KeyStore;
import java.security.KeyStoreException;
import java.security.NoSuchAlgorithmException;
import java.security.UnrecoverableEntryException;
import java.security.cert.CertificateException;

import javax.crypto.BadPaddingException;
import javax.crypto.Cipher;
import javax.crypto.IllegalBlockSizeException;
import javax.crypto.NoSuchPaddingException;
import javax.crypto.spec.GCMParameterSpec;

import eu.siacs.conversations.ui.DBPasswordActivityMode;
import eu.siacs.conversations.ui.DBPasswordBaseActivity;
import eu.siacs.conversations.ui.DBPasswordNewProcessActivity;
import eu.siacs.conversations.utils.StringUtils;

public class DatabaseBackendProvider {
    private static final String DATABASE_NAME = "history";
    public static final String DEFAULT_PASSPHRASE = "anotherim";

    public static final String KEYSTORE_ALIAS = "dbPasswordKeyAno1234589120d3225d";
    public static final String DB_PASSWORD_PREFERENCES = "dbPasswordPreferences";
    public static final String DB_PASSWORD_ENCRYPTED = "dbPasswordEncrypted";
    public static final String DB_PASSWORD_IV = "dbPasswordIV";

    public static final String DB_PASSWORD_TIMEOUT = "dbPasswordTimeout";

    private static DatabaseBackend instance = null;

    public static synchronized boolean isPasswordCorrect(Context context, String password) {
        String pass = password;

        if (StringUtils.nullOnEmpty(password) == null) {
            pass = DEFAULT_PASSPHRASE;
        }

        return SQLCipherUtils.INSTANCE.getDatabaseState(context.getDatabasePath(DATABASE_NAME), pass) == SQLCipherUtils.State.ENCRYPTED_DEFAULT;
    }

    public static synchronized void updatePassword(Context context, String oldPassword, String newPassword) {
        String newPass = newPassword;

        if (StringUtils.nullOnEmpty(newPassword) == null) {
            newPass = DEFAULT_PASSPHRASE;
        }

        getInstance(context, oldPassword).getWritableDatabase().changePassword(newPass);
    }

    public static synchronized DatabaseBackend getInstance(Context context) {
        return getInstance(context, null);
    }

    private static synchronized DatabaseBackend getInstance(Context context, String externalPassword) {
        if (instance == null) {
            File dbFile = context.getDatabasePath(DATABASE_NAME);
            SQLCipherUtils.State state = SQLCipherUtils.INSTANCE.getDatabaseState(context.getDatabasePath(DATABASE_NAME), DEFAULT_PASSPHRASE);

            String password = DEFAULT_PASSPHRASE;

            if (state == SQLCipherUtils.State.UNENCRYPTED) {
                File dbTemp = context.getDatabasePath("_temp.db");

                dbTemp.delete();

                SQLCipherUtils.INSTANCE.encryptTo(dbFile, dbTemp, DEFAULT_PASSPHRASE);

                File dbBackup = context.getDatabasePath("_backup.db");

                if (dbFile.renameTo(dbBackup)) {
                    if (dbTemp.renameTo(dbFile)) {
                        dbBackup.delete();
                    } else {
                        dbBackup.renameTo(dbFile);
                        throw new RuntimeException(new IOException("Could not rename $dbTemp to $dbFile"));
                    }
                } else {
                    dbTemp.delete();
                    throw new RuntimeException(new IOException("Could not rename $dbFile to $dbBackup"));
                }
            } else if (state == SQLCipherUtils.State.ENCRYPTED) {
                if (externalPassword == null) {
                    SharedPreferences prefs = context.getSharedPreferences(DB_PASSWORD_PREFERENCES, Context.MODE_PRIVATE);

                    byte[] encryptedPassword = Base64.decode(prefs.getString(DB_PASSWORD_ENCRYPTED, ""), Base64.DEFAULT);
                    byte[] iv = Base64.decode(prefs.getString(DB_PASSWORD_IV, ""), Base64.DEFAULT);

                    if (encryptedPassword.length == 0 || iv.length == 0) {
                        fallbackToEnterDBPassword(context);
                        return instance;
                    }

                    KeyStore keyStore = null;
                    try {
                        keyStore = KeyStore.getInstance("AndroidKeyStore");
                    } catch (KeyStoreException e) {
                        fallbackToEnterDBPassword(context);
                        return instance;
                    }

                    try {
                        keyStore.load(null);
                    } catch (CertificateException | IOException | NoSuchAlgorithmException e) {
                        fallbackToEnterDBPassword(context);
                        return instance;
                    }

                    KeyStore.SecretKeyEntry secreteKeyEntry = null;
                    try {
                        secreteKeyEntry = (KeyStore.SecretKeyEntry) keyStore.getEntry(KEYSTORE_ALIAS, null);
                    } catch (KeyStoreException | NoSuchAlgorithmException |
                             UnrecoverableEntryException e) {
                        fallbackToEnterDBPassword(context);
                        return instance;
                    }

                    if (secreteKeyEntry == null) {
                        fallbackToEnterDBPassword(context);
                        return instance;
                    }

                    Cipher cipher = null;
                    try {
                        cipher = Cipher.getInstance("AES/GCM/NoPadding");
                    } catch (NoSuchAlgorithmException | NoSuchPaddingException e) {
                        fallbackToEnterDBPassword(context);
                        return instance;
                    }

                    GCMParameterSpec keySpec = new GCMParameterSpec(128, iv);
                    try {
                        cipher.init(Cipher.DECRYPT_MODE, secreteKeyEntry.getSecretKey(), keySpec);
                    } catch (InvalidAlgorithmParameterException e) {
                        fallbackToEnterDBPassword(context);
                        return instance;
                    } catch (InvalidKeyException e) {
                        if (e instanceof UserNotAuthenticatedException) {
                            fallbackToAuthenticateUser(context);
                        } else {
                            fallbackToEnterDBPassword(context);
                        }

                        return instance;
                    }

                    try {
                        password = new String(cipher.doFinal(encryptedPassword), StandardCharsets.UTF_8);
                    } catch (BadPaddingException | IllegalBlockSizeException e) {
                        throw new RuntimeException(e);
                    }
                } else {
                    password = externalPassword;
                }

            }

            instance = new DatabaseBackendImpl(context, password);
        }

        return instance;
    }

    private static void fallbackToAuthenticateUser(Context context) {
        instance = new DatabaseBackendStub();
        startActivityOrFallback(context, DBPasswordActivityMode.AUTHENTICATE_VIA_SYSTEM);
    }

    private static void fallbackToEnterDBPassword(Context context) {
        instance = new DatabaseBackendStub();
        startActivityOrFallback(context, DBPasswordActivityMode.ENTER_PASSWORD);
    }

    private static void startActivityOrFallback(Context context, DBPasswordActivityMode mode) {
        if (isForeground()) {
            Intent intent = new Intent(context, DBPasswordNewProcessActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            intent.putExtra(DBPasswordBaseActivity.EXTRA_PID_TO_KILL, Process.myPid());
            intent.putExtra(DBPasswordBaseActivity.EXTRA_MODE, mode.name());
            context.startActivity(intent);
            Process.killProcess(Process.myPid());
        } else {
            // TODO show notification
            Process.killProcess(Process.myPid());
        }
    }

    private static boolean isForeground() {
        ActivityManager.RunningAppProcessInfo processInfo = new  ActivityManager.RunningAppProcessInfo();
        ActivityManager.getMyMemoryState(processInfo);
        int importance = processInfo.importance;
        return importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND;
    }
}