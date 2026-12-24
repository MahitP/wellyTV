package dev.mahit.tv;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;

/** Vault: a locked backup opens with its code only, has nothing readable in it, and goes when the person's memory does. */
public final class VaultTest {
    private static int checks;

    private static void check(boolean value, String message) {
        checks++;
        if (!value) throw new AssertionError(message);
    }

    private static byte[] b(String s) {
        return s.getBytes(StandardCharsets.UTF_8);
    }

    public static void main(String[] args) throws Exception {
        // The code: 16 letters and digits nobody mixes up, however they're typed back.
        String code = Vault.newCode();
        check(code.matches("[0-9A-HJKMNP-TV-Z]{4}(-[0-9A-HJKMNP-TV-Z]{4}){3}") && !code.equals(Vault.newCode()), "a new code each time: " + code.length());
        check(Vault.clean(" abcd efgh-jkmn 0i2o ").equals("ABCDEFGHJKMN0120"), "O is 0, I and L are 1, spaces and dashes don't matter");
        check(Vault.clean("abcd").isEmpty() && Vault.clean("ABCD-EFGH-JKMN-PQR!").isEmpty() && Vault.clean(null).isEmpty(), "not a code");

        File root = Files.createTempDirectory("vault").toFile(), welly = new File(root, "welly");
        check(welly.mkdirs(), "a folder");
        Files.write(new File(welly, "alex.json").toPath(), b("{\"told\":[\"The Secret Garden\"]}"));
        Files.write(new File(welly, "alex.seen").toPath(), b("movie\t11236\t1\t2\t100\t0\tThe Secret Garden\n"));
        File dir = new File(root, "backup");

        // Off until someone turns it on; then the Mac sees an id that says nothing about them.
        check(!Vault.on(dir, "alex") && Vault.list(dir).isEmpty(), "off at first");
        check(Vault.turnOn(dir, "alex", code), "turned on");
        String[] row = Vault.list(dir).get(0);
        check(Vault.on(dir, "alex") && Vault.list(dir).size() == 1 && row[0].matches("[0-9a-f]{16}") && row[1].equals("ready"), "one ready backup");

        byte[] file = Vault.lock(dir, welly, row[0], 1234L);
        String raw = new String(file, StandardCharsets.ISO_8859_1);
        check(file.length > 60 && !raw.contains("Secret") && !raw.contains("alex") && !raw.contains("told"), "nothing readable");
        check(!Arrays.equals(file, Vault.lock(dir, welly, row[0], 1234L)), "never the same bytes twice");
        for (File f : dir.listFiles()) check(!new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8).contains(Vault.clean(code)), "the code itself is not kept");

        Vault.Opened o = Vault.open(code.toLowerCase(java.util.Locale.ROOT), file);
        check(o != null && o.at == 1234L && new String(o.memory, StandardCharsets.UTF_8).contains("Secret Garden") && new String(o.seen, StandardCharsets.UTF_8).startsWith("movie\t11236"), "the code opens it");
        check(Vault.open(Vault.newCode(), file) == null, "another code doesn't");
        byte[] bent = file.clone();
        bent[bent.length - 3] ^= 1;
        check(Vault.open(code, bent) == null && Vault.open(code, Arrays.copyOf(file, 40)) == null && Vault.open(code, new byte[0]) == null && Vault.open(code, b("not a backup at all, only words")) == null, "a broken file doesn't");
        check(Vault.isLocked(file) && !Vault.isLocked(b("{\"told\":[]}")), "only locked files are taken in");

        // No seen list yet: still a backup. No memory: none.
        check(new File(welly, "alex.seen").delete() && Vault.open(code, Vault.lock(dir, welly, row[0], 5L)).seen.length == 0, "without a seen list");
        check(Vault.lock(dir, welly, "0123456789abcdef", 5L) == null && Vault.lock(dir, welly, "../welly/alex", 5L) == null, "an id that isn't there");

        // Forgetting: the old id is gone (the Mac deletes its copies), a new one goes on with the same code.
        Vault.forget(dir, "alex");
        String fresh = "";
        boolean gone = false;
        for (String[] r : Vault.list(dir)) if (r[1].equals("ready")) fresh = r[0]; else if (r[0].equals(row[0]) && r[1].equals("gone")) gone = true;
        check(gone && !fresh.isEmpty() && !fresh.equals(row[0]), "the old copies are to go");
        check(Vault.lock(dir, welly, row[0], 5L) == null && Vault.open(code, Vault.lock(dir, welly, fresh, 6L)).at == 6L, "the same code for the new ones");
        Vault.forget(dir, "nobody");
        check(Vault.list(dir).size() == 2, "nobody's memory changes nothing");
        Vault.turnOff(dir, "alex");
        check(!Vault.on(dir, "alex") && Vault.list(dir).size() == 2 && Vault.list(dir).get(0)[1].equals("gone") && Vault.list(dir).get(1)[1].equals("gone"), "off: all copies are to go");
        System.out.println("VaultTest: " + checks + " checks passed");
    }
}
