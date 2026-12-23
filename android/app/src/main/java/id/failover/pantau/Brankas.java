package id.failover.pantau;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;

import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Mengunci kunci SSH dengan Android Keystore, jadi filenya tidak berguna di luar HP ini. */
final class Brankas {
    private static final String ALIAS = "pantau";
    private static final String CARA = "AES/GCM/NoPadding";

    private Brankas() { }

    private static SecretKey rahasia() throws GeneralSecurityException, java.io.IOException {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        SecretKey k = (SecretKey) ks.getKey(ALIAS, null);
        if (k != null) return k;
        KeyGenerator g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder(ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build());
        return g.generateKey();
    }

    static byte[] kunci(byte[] isi) throws GeneralSecurityException, java.io.IOException {
        Cipher c = Cipher.getInstance(CARA);
        c.init(Cipher.ENCRYPT_MODE, rahasia());
        byte[] iv = c.getIV(), acak = c.doFinal(isi);
        byte[] hasil = new byte[1 + iv.length + acak.length];
        hasil[0] = (byte) iv.length;
        System.arraycopy(iv, 0, hasil, 1, iv.length);
        System.arraycopy(acak, 0, hasil, 1 + iv.length, acak.length);
        return hasil;
    }

    static byte[] buka(byte[] data) throws GeneralSecurityException, java.io.IOException {
        Cipher c = Cipher.getInstance(CARA);
        c.init(Cipher.DECRYPT_MODE, rahasia(),
                new GCMParameterSpec(128, Arrays.copyOfRange(data, 1, 1 + data[0])));
        return c.doFinal(data, 1 + data[0], data.length - 1 - data[0]);
    }
}
