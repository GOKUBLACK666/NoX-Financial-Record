package com.nox.financialrecord;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public class SecurityManager {

    private static final String PREFS = "nox_security";
    private static final String PIN_SALT = "pin_salt";
    private static final String PIN_HASH = "pin_hash";
    private static final String RECOVERY_SALT = "recovery_salt";
    private static final String RECOVERY_HASH = "recovery_hash";

    private static final int ITERATIONS = 120000;
    private static final int KEY_LENGTH = 256;
    private static final int SALT_LENGTH = 16;

    private final SharedPreferences preferences;
    private final SecureRandom random;

    public SecurityManager(Context context) {
        preferences = context.getSharedPreferences(
                PREFS, Context.MODE_PRIVATE
        );
        random = new SecureRandom();
    }

    public boolean isPinSet() {
        return preferences.contains(PIN_HASH);
    }

    public boolean isRecoveryPinSet() {
        return preferences.contains(RECOVERY_HASH);
    }

    public boolean setupCredentials(String pin, String recoveryPin) {
        if (!isValidPin(pin) || !isValidPin(recoveryPin)) {
            return false;
        }

        if (pin.equals(recoveryPin)) {
            return false;
        }

        String pinSalt = createSalt();
        String recoverySalt = createSalt();

        String pinHash = hash(pin, pinSalt);
        String recoveryHash = hash(recoveryPin, recoverySalt);

        if (pinHash == null || recoveryHash == null) {
            return false;
        }

        return preferences.edit()
                .putString(PIN_SALT, pinSalt)
                .putString(PIN_HASH, pinHash)
                .putString(RECOVERY_SALT, recoverySalt)
                .putString(RECOVERY_HASH, recoveryHash)
                .commit();
    }

    public boolean verifyPin(String pin) {
        return verify(pin, PIN_SALT, PIN_HASH);
    }

    public boolean verifyRecoveryPin(String pin) {
        return verify(pin, RECOVERY_SALT, RECOVERY_HASH);
    }

    public boolean resetPin(String recoveryPin, String newPin) {
        if (!isValidPin(newPin) || !verifyRecoveryPin(recoveryPin)) {
            return false;
        }

        if (newPin.equals(recoveryPin)) {
            return false;
        }

        String salt = createSalt();
        String newHash = hash(newPin, salt);

        if (newHash == null) {
            return false;
        }

        return preferences.edit()
                .putString(PIN_SALT, salt)
                .putString(PIN_HASH, newHash)
                .commit();
    }

    private boolean verify(
            String entered,
            String saltKey,
            String hashKey
    ) {
        if (!isValidPin(entered)) {
            return false;
        }

        String salt = preferences.getString(saltKey, null);
        String savedHash = preferences.getString(hashKey, null);

        if (salt == null || savedHash == null) {
            return false;
        }

        String enteredHash = hash(entered, salt);

        if (enteredHash == null) {
            return false;
        }

        try {
            byte[] expected = Base64.decode(savedHash, Base64.NO_WRAP);
            byte[] actual = Base64.decode(enteredHash, Base64.NO_WRAP);

            return MessageDigest.isEqual(expected, actual);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private boolean isValidPin(String pin) {
        return pin != null && pin.matches("[0-9]{4,8}");
    }

    private String createSalt() {
        byte[] salt = new byte[SALT_LENGTH];
        random.nextBytes(salt);
        return Base64.encodeToString(salt, Base64.NO_WRAP);
    }

    private String hash(String pin, String saltText) {
        PBEKeySpec spec = null;

        try {
            byte[] salt = Base64.decode(saltText, Base64.NO_WRAP);

            spec = new PBEKeySpec(
                    pin.toCharArray(),
                    salt,
                    ITERATIONS,
                    KEY_LENGTH
            );

            SecretKeyFactory factory =
                    SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1");

            byte[] result = factory.generateSecret(spec).getEncoded();

            return Base64.encodeToString(result, Base64.NO_WRAP);

        } catch (Exception e) {
            return null;
        } finally {
            if (spec != null) {
                spec.clearPassword();
            }
        }
    }
          }
