package com.aaris.security;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.fail;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.Random;

import javax.crypto.AEADBadTagException;

public class BackupCryptoTest {
    private static final char[] PASS = "correct horse battery".toCharArray();
    private static final int ITER = 10_000; // keep tests fast; production uses 200,000
    private static final int CHUNK = 1024;

    private static byte[] encrypt(byte[] plain, char[] pass) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        BackupCrypto.encrypt(new ByteArrayInputStream(plain), out, pass, ITER, CHUNK);
        return out.toByteArray();
    }

    private static byte[] decrypt(byte[] data, char[] pass) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        BackupCrypto.decrypt(new ByteArrayInputStream(data), out, pass);
        return out.toByteArray();
    }

    @Test
    public void roundTripsVariousSizes() throws Exception {
        Random r = new Random(7);
        for (int size : new int[]{0, 1, CHUNK - 1, CHUNK, CHUNK + 1, CHUNK * 3, CHUNK * 3 + 17}) {
            byte[] plain = new byte[size];
            r.nextBytes(plain);
            assertArrayEquals("size " + size, plain, decrypt(encrypt(plain, PASS), PASS));
        }
    }

    @Test
    public void wrongPassphraseFails() throws Exception {
        byte[] enc = encrypt(new byte[2000], PASS);
        try {
            decrypt(enc, "wrong passphrase!".toCharArray());
            fail();
        } catch (AEADBadTagException expected) {
            // ok
        }
    }

    @Test
    public void tamperedByteFails() throws Exception {
        byte[] enc = encrypt(new byte[3000], PASS);
        enc[enc.length - 40] ^= 1;
        try {
            decrypt(enc, PASS);
            fail();
        } catch (GeneralSecurityException expected) {
            // ok
        }
    }

    @Test
    public void truncationIsDetected() throws Exception {
        byte[] enc = encrypt(new byte[CHUNK * 3], PASS);
        // Drop the final chunk entirely: the stream now ends on a non-final chunk.
        int lastChunk = 1 + 4 + CHUNK + 16;
        byte[] cut = Arrays.copyOf(enc, enc.length - lastChunk);
        try {
            decrypt(cut, PASS);
            fail();
        } catch (IOException expected) {
            // ok: "truncated"
        }
    }

    @Test
    public void flippedLastFlagFails() throws Exception {
        byte[] enc = encrypt(new byte[CHUNK * 2], PASS);
        int header = 8 + 4 + 16 + 8;
        enc[header] = 1; // claim the first chunk is the last one
        try {
            decrypt(enc, PASS);
            fail();
        } catch (GeneralSecurityException expected) {
            // ok: AAD binds the flag
        }
    }

    @Test
    public void rejectsForeignFiles() throws Exception {
        try {
            decrypt("PK\u0003\u0004 not a backup".getBytes("US-ASCII"), PASS);
            fail();
        } catch (IOException expected) {
            // ok
        }
    }
}
