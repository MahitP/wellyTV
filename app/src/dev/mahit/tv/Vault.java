package dev.mahit.tv;

import android.content.Context;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Locked backups of a profile's Welly (its memory and what it saw), one key a profile. The person sees the recovery code once;
 * the TV keeps only the key made from it (files/backup/<profile>.key), so nobody can read the code there later. Nothing locked
 * is kept on the TV: the file is made when the computer asks for it (PhotoInbox, tools/backup.py), under an id that says nothing
 * about whose it is. An id in `gone` tells the computer to delete its copies.
 * A file: "WLB1" | salt(16) | nonce(12) | AES-256-GCM(key, when, memory, seen), with the first 20 bytes authenticated too.
 */
final class Vault {
    static final int MAX_BYTES = 8 * 1024 * 1024;
    private static final String LETTERS = "0123456789ABCDEFGHJKMNPQRSTVWXYZ";   // no I, L, O or U: 5 bits each, 80 in all
    private static final byte[] MAGIC = "WLB1".getBytes(StandardCharsets.US_ASCII);
    private static final int SALT = 16, NONCE = 12, HEAD = 4 + SALT, ROUNDS = 100_000;
    private static final SecureRandom RANDOM = new SecureRandom();

    private Vault() {}

    static final class Opened {
        final long at;
        final byte[] memory, seen;
        Opened(long at, byte[] memory, byte[] seen) { this.at = at; this.memory = memory; this.seen = seen; }
    }

    static File dir(Context c) {
        return new File(c.getFilesDir(), "backup");
    }

    /** Backups the computer sent to be put back (PhotoInbox), for a day. */
    static File[] waiting(Context c) {
        File[] all = new File(dir(c), "in").listFiles((d, name) -> !name.startsWith("."));
        List<File> out = new ArrayList<>();
        if (all != null) for (File f : all) {
            if (System.currentTimeMillis() - f.lastModified() < 24 * 60 * 60_000L) out.add(f);
            else if (!f.delete()) AppLog.w("backup: an old one stays");
        }
        return out.toArray(new File[0]);
    }

    static byte[] bytes(File f) {
        try {
            return f.length() > MAX_BYTES ? new byte[0] : Files.readAllBytes(f.toPath());
        } catch (IOException e) {
            return new byte[0];
        }
    }

    // MARK: - The recovery code

    static String newCode() {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 16; i++) {
            if (i > 0 && i % 4 == 0) b.append('-');
            b.append(LETTERS.charAt(RANDOM.nextInt(32)));
        }
        return b.toString();
    }

    /** The code as it was made, without its dashes, or "" when what was typed isn't one. */
    static String clean(String typed) {
        String s = typed == null ? "" : typed.toUpperCase(Locale.ROOT).replaceAll("[\\s-]", "").replace('O', '0').replace('I', '1').replace('L', '1');
        return s.matches("[" + LETTERS + "]{16}") ? s : "";
    }

    /** Slow on purpose (about a second on a TV): off the UI thread. */
    private static byte[] key(String code, byte[] salt) throws GeneralSecurityException {
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(new PBEKeySpec(clean(code).toCharArray(), salt, ROUNDS, 256)).getEncoded();
    }

    // MARK: - Which profiles have one

    private static File keyFile(File dir, String profile) {
        return new File(dir, profile.replaceAll("[^A-Za-z0-9_-]", "_") + ".key");
    }

    static boolean on(File dir, String profile) {
        return keyFile(dir, profile).exists();
    }

    /** Off the UI thread. */
    static synchronized boolean turnOn(File dir, String profile, String code) {
        try {
            byte[] salt = random(SALT);
            return clean(code).length() == 16 && write(dir, profile, Seal.hex(random(8)), Seal.hex(salt), Seal.hex(key(code, salt)));
        } catch (GeneralSecurityException e) {
            AppLog.w("backup: can't turn on (" + e.getClass().getSimpleName() + ")");
            return false;
        }
    }

    /** Off, and the computer's copies go the next time it connects. */
    static synchronized void turnOff(File dir, String profile) {
        String[] k = read(keyFile(dir, profile));
        if (k != null && bury(dir, k[0])) //noinspection ResultOfMethodCallIgnored
            keyFile(dir, profile).delete();
    }

    /** The memory was cleared: the copies made before go too; later ones open with the same code. */
    static synchronized void forget(File dir, String profile) {
        String[] k = read(keyFile(dir, profile));
        if (k != null && bury(dir, k[0])) write(dir, profile, Seal.hex(random(8)), k[1], k[2]);
    }

    /** {id, "ready" or "gone"} for every backup there is or was. */
    static synchronized List<String[]> list(File dir) {
        List<String[]> out = new ArrayList<>();
        for (File f : keys(dir)) {
            String[] k = read(f);
            if (k != null) out.add(new String[] {k[0], "ready"});
        }
        for (String id : lines(new File(dir, "gone"))) if (id.matches("[0-9a-f]{16}")) out.add(new String[] {id, "gone"});
        return out;
    }

    private static File[] keys(File dir) {
        File[] f = dir.listFiles((d, name) -> name.endsWith(".key"));
        return f == null ? new File[0] : f;
    }

    private static boolean bury(File dir, String id) {
        try {
            Files.write(new File(dir, "gone").toPath(), (id + "\n").getBytes(StandardCharsets.US_ASCII), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            return true;
        } catch (IOException e) {
            AppLog.w("backup: can't note that one is gone");
            return false;
        }
    }

    private static String[] read(File f) {
        List<String> l = lines(f);
        return l.size() >= 3 && l.get(0).matches("[0-9a-f]{16}") && l.get(1).length() == SALT * 2 && l.get(2).length() == 64 ? l.toArray(new String[0]) : null;
    }

    private static List<String> lines(File f) {
        try {
            return f.exists() ? Files.readAllLines(f.toPath(), StandardCharsets.US_ASCII) : new ArrayList<>();
        } catch (IOException e) {
            return new ArrayList<>();
        }
    }

    private static boolean write(File dir, String profile, String id, String salt, String key) {
        File done = keyFile(dir, profile), part = new File(done.getPath() + ".part");
        if (!dir.isDirectory() && !dir.mkdirs()) return false;
        try {
            Files.write(part.toPath(), (id + "\n" + salt + "\n" + key + "\n").getBytes(StandardCharsets.US_ASCII));
            return part.renameTo(done);
        } catch (IOException e) {
            AppLog.w("backup: key not kept");
            return false;
        }
    }

    // MARK: - The locked file

    /** The backup `id` as it is now, from `welly` (WellyMemory's folder); null when there's none. */
    static byte[] lock(File dir, File welly, String id, long now) {
        for (File f : keys(dir)) {
            String[] k = read(f);
            if (k == null || !k[0].equals(id)) continue;
            String name = f.getName().substring(0, f.getName().length() - 4);
            File memory = new File(welly, name + ".json"), seen = new File(welly, name + ".seen");
            if (!memory.exists()) return null;
            try {
                ByteArrayOutputStream plain = new ByteArrayOutputStream();
                DataOutputStream d = new DataOutputStream(plain);
                d.writeLong(now);
                for (File one : new File[] {memory, seen}) {
                    byte[] b = one.exists() ? Files.readAllBytes(one.toPath()) : new byte[0];
                    d.writeInt(b.length);
                    d.write(b);
                }
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                out.write(MAGIC);
                out.write(Seal.hex(k[1]));
                byte[] head = out.toByteArray(), nonce = random(NONCE);
                out.write(nonce);
                out.write(Seal.cipher(Cipher.ENCRYPT_MODE, Seal.hex(k[2]), nonce, head).doFinal(plain.toByteArray()));
                return out.toByteArray();
            } catch (IOException | GeneralSecurityException e) {
                AppLog.w("backup: not made (" + e.getClass().getSimpleName() + ")");
                return null;
            }
        }
        return null;
    }

    static boolean isLocked(byte[] file) {
        return file.length > HEAD + NONCE + 16 && Arrays.equals(Arrays.copyOf(file, 4), MAGIC);
    }

    /** What's inside, or null: another code, or a file that isn't whole. Off the UI thread. */
    static Opened open(String code, byte[] file) {
        if (!isLocked(file) || clean(code).isEmpty()) return null;
        try {
            byte[] head = Arrays.copyOf(file, HEAD), nonce = Arrays.copyOfRange(file, HEAD, HEAD + NONCE);
            byte[] plain = Seal.cipher(Cipher.DECRYPT_MODE, key(code, Arrays.copyOfRange(file, 4, HEAD)), nonce, head).doFinal(file, HEAD + NONCE, file.length - HEAD - NONCE);
            DataInputStream d = new DataInputStream(new ByteArrayInputStream(plain));
            long at = d.readLong();
            byte[] memory = new byte[d.readInt()];
            d.readFully(memory);
            byte[] seen = new byte[d.readInt()];
            d.readFully(seen);
            return new Opened(at, memory, seen);
        } catch (IOException | GeneralSecurityException e) {
            return null;
        }
    }

    private static byte[] random(int n) {
        byte[] b = new byte[n];
        RANDOM.nextBytes(b);
        return b;
    }
}
