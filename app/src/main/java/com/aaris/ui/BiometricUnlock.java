package com.aaris.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyPermanentlyInvalidatedException;

import androidx.annotation.NonNull;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.FragmentActivity;

import com.aaris.security.KeystoreHelper;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import javax.crypto.Cipher;

/**
 * Biometric unlock. The user id is encrypted with a Keystore key that only works after a
 * strong biometric match, so the stored token is useless without the enrolled finger or face.
 */
public final class BiometricUnlock {
    private static final String PREFS = "aaris_biometric";
    private static final int STRONG = BiometricManager.Authenticators.BIOMETRIC_STRONG;

    public interface Callback<T> {
        void accept(T value);
    }

    private BiometricUnlock() {
    }

    public static boolean available(Context c) {
        return BiometricManager.from(c).canAuthenticate(STRONG) == BiometricManager.BIOMETRIC_SUCCESS;
    }

    public static boolean hasToken(Context c) {
        return prefs(c).contains("token");
    }

    public static String username(Context c) {
        return prefs(c).getString("username", null);
    }

    public static void clear(Context c) {
        prefs(c).edit().clear().apply();
        KeystoreHelper.deleteKey();
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static BiometricPrompt.PromptInfo info(String title) {
        return new BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle("AARIS")
                .setNegativeButtonText("Cancel")
                .setAllowedAuthenticators(STRONG)
                .build();
    }

    public static void enable(FragmentActivity a, long userId, String username, Runnable onDone, Callback<String> onError) {
        Cipher cipher;
        try {
            KeystoreHelper.deleteKey();
            cipher = KeystoreHelper.encryptCipher();
        } catch (Exception e) {
            onError.accept("This device cannot create a secure biometric key.");
            return;
        }
        new BiometricPrompt(a, ContextCompat.getMainExecutor(a), new BiometricPrompt.AuthenticationCallback() {
            @Override
            public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult result) {
                try {
                    Cipher c = result.getCryptoObject().getCipher();
                    byte[] ct = c.doFinal(String.valueOf(userId).getBytes(StandardCharsets.UTF_8));
                    Base64.Encoder b64 = Base64.getEncoder();
                    prefs(a).edit()
                            .putString("token", b64.encodeToString(c.getIV()) + ":" + b64.encodeToString(ct))
                            .putString("username", username)
                            .apply();
                    onDone.run();
                } catch (Exception e) {
                    onError.accept("Could not save the biometric token.");
                }
            }

            @Override
            public void onAuthenticationError(int code, @NonNull CharSequence msg) {
                onError.accept(msg.toString());
            }
        }).authenticate(info("Confirm to enable biometric unlock"), new BiometricPrompt.CryptoObject(cipher));
    }

    public static void unlock(FragmentActivity a, Callback<Long> onUserId, Callback<String> onError) {
        String token = prefs(a).getString("token", null);
        if (token == null || !token.contains(":")) {
            onError.accept("Biometric unlock is not set up.");
            return;
        }
        String[] parts = token.split(":");
        Cipher cipher;
        try {
            cipher = KeystoreHelper.decryptCipher(Base64.getDecoder().decode(parts[0]));
        } catch (KeyPermanentlyInvalidatedException e) {
            clear(a);
            onError.accept("Biometrics changed on this device. Log in with your password and enable biometric unlock again.");
            return;
        } catch (Exception e) {
            clear(a);
            onError.accept("Biometric unlock is no longer available. Log in with your password.");
            return;
        }
        new BiometricPrompt(a, ContextCompat.getMainExecutor(a), new BiometricPrompt.AuthenticationCallback() {
            @Override
            public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult result) {
                try {
                    byte[] plain = result.getCryptoObject().getCipher().doFinal(Base64.getDecoder().decode(parts[1]));
                    onUserId.accept(Long.parseLong(new String(plain, StandardCharsets.UTF_8)));
                } catch (Exception e) {
                    onError.accept("Biometric token could not be read.");
                }
            }

            @Override
            public void onAuthenticationError(int code, @NonNull CharSequence msg) {
                onError.accept(msg.toString());
            }
        }).authenticate(info("Unlock AARIS"), new BiometricPrompt.CryptoObject(cipher));
    }
}
