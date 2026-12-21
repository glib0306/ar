package com.aaris.security;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;

import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Streaming AES-256-GCM encryption for backup packages (SRS 12.5).
 *
 * The key comes from a user passphrase (PBKDF2-HMAC-SHA256), so a backup can be restored on
 * a replacement device. A Keystore-only key would be lost with the phone.
 *
 * File layout:
 *   "AARISBK1" | int iterations | salt[16] | noncePrefix[8] | chunk*
 *   chunk = byte lastFlag | int ciphertextLength | ciphertext (plaintext <= 1 MiB + 16-byte tag)
 * Each chunk's nonce is noncePrefix || counter and its AAD is counter || lastFlag, so
 * reordered, dropped, truncated or appended chunks all fail authentication.
 */
public final class BackupCrypto {
    private static final byte[] MAGIC = "AARISBK1".getBytes(StandardCharsets.US_ASCII);
    public static final int DEFAULT_ITERATIONS = 200_000;
    static final int CHUNK = 1 << 20;
    private static final int SALT = 16;
    private static final int PREFIX = 8;
    private static final int TAG_BITS = 128;

    private BackupCrypto() {
    }

    public static void encrypt(InputStream in, OutputStream out, char[] passphrase) throws IOException, GeneralSecurityException {
        encrypt(in, out, passphrase, DEFAULT_ITERATIONS, CHUNK);
    }

    static void encrypt(InputStream in, OutputStream out, char[] passphrase, int iterations, int chunkSize)
            throws IOException, GeneralSecurityException {
        SecureRandom random = new SecureRandom();
        byte[] salt = new byte[SALT];
        byte[] prefix = new byte[PREFIX];
        random.nextBytes(salt);
        random.nextBytes(prefix);
        SecretKey key = deriveKey(passphrase, salt, iterations);

        DataOutputStream dos = new DataOutputStream(out);
        dos.write(MAGIC);
        dos.writeInt(iterations);
        dos.write(salt);
        dos.write(prefix);

        int counter = 0;
        byte[] current = readChunk(in, chunkSize);
        while (true) {
            byte[] next = current.length == chunkSize ? readChunk(in, chunkSize) : new byte[0];
            boolean last = next.length == 0;
            byte[] ct = crypt(Cipher.ENCRYPT_MODE, key, prefix, counter, last, current);
            dos.writeByte(last ? 1 : 0);
            dos.writeInt(ct.length);
            dos.write(ct);
            counter++;
            if (last) {
                break;
            }
            current = next;
        }
        dos.flush();
    }

    /**
     * Decrypts and authenticates a backup. Throws {@link AEADBadTagException} for a wrong
     * passphrase or tampered data. Plaintext is written chunk by chunk, so callers must write
     * to a staging location and discard it if this method throws.
     */
    public static void decrypt(InputStream in, OutputStream out, char[] passphrase) throws IOException, GeneralSecurityException {
        DataInputStream dis = new DataInputStream(in);
        byte[] magic = new byte[MAGIC.length];
        dis.readFully(magic);
        if (!Arrays.equals(magic, MAGIC)) {
            throw new IOException("Not an AARIS backup file");
        }
        int iterations = dis.readInt();
        if (iterations < 10_000 || iterations > 10_000_000) {
            throw new IOException("Unsupported backup parameters");
        }
        byte[] salt = new byte[SALT];
        byte[] prefix = new byte[PREFIX];
        dis.readFully(salt);
        dis.readFully(prefix);
        SecretKey key = deriveKey(passphrase, salt, iterations);

        int counter = 0;
        while (true) {
            int flag;
            int len;
            try {
                flag = dis.readUnsignedByte();
                len = dis.readInt();
            } catch (EOFException e) {
                throw new IOException("Backup file is truncated");
            }
            if ((flag != 0 && flag != 1) || len < TAG_BITS / 8 || len > CHUNK + TAG_BITS / 8) {
                throw new IOException("Backup file is corrupted");
            }
            byte[] ct = new byte[len];
            try {
                dis.readFully(ct);
            } catch (EOFException e) {
                throw new IOException("Backup file is truncated");
            }
            boolean last = flag == 1;
            out.write(crypt(Cipher.DECRYPT_MODE, key, prefix, counter, last, ct));
            counter++;
            if (last) {
                if (dis.read() != -1) {
                    throw new IOException("Unexpected data after the end of the backup");
                }
                break;
            }
        }
        out.flush();
    }

    private static byte[] crypt(int mode, SecretKey key, byte[] prefix, int counter, boolean last, byte[] data)
            throws GeneralSecurityException {
        byte[] nonce = ByteBuffer.allocate(12).put(prefix).putInt(counter).array();
        byte[] aad = ByteBuffer.allocate(5).putInt(counter).put((byte) (last ? 1 : 0)).array();
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, key, new GCMParameterSpec(TAG_BITS, nonce));
        cipher.updateAAD(aad);
        return cipher.doFinal(data);
    }

    private static SecretKey deriveKey(char[] passphrase, byte[] salt, int iterations) throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(passphrase, salt, iterations, 256);
        try {
            byte[] raw = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            return new SecretKeySpec(raw, "AES");
        } finally {
            spec.clearPassword();
        }
    }

    private static byte[] readChunk(InputStream in, int size) throws IOException {
        byte[] buf = new byte[size];
        int total = 0;
        while (total < size) {
            int n = in.read(buf, total, size - total);
            if (n < 0) {
                break;
            }
            total += n;
        }
        return total == size ? buf : Arrays.copyOf(buf, total);
    }
}
