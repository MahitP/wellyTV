package dev.mahit.tv;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/** Everything one profile has watched (SeenList): one question, "have they seen this?", over years of titles. */
public final class SeenListTest {
    private static int checks;

    private static void check(boolean ok, String what) {
        checks++;
        if (!ok) throw new AssertionError(what);
    }

    private static final long DAY = 86_400_000L;

    public static void main(String[] args) throws Exception {
        File f = File.createTempFile("seen", ".txt");
        check(f.delete(), "starts without a file");
        SeenList l = new SeenList(f);
        check(l.isNew() && l.match("movie", 1, "Dune") == null, "nothing yet");

        l.add("movie", 438631, "Dune", 10 * DAY, 10 * DAY, 1, false);
        check(l.match("movie", 438631, "Duna") != null, "by its number, whatever the language");
        check(l.match("tv", 438631, "Something Else") == null, "TMDB numbers films and shows apart");
        check(l.match("", 0, "dune") != null, "by its title when no number is known");
        check(l.match("movie", 841, "Dune") == null, "the 1984 one is another film");
        check(l.match("tv", 0, "Dune") == null, "a show of the same name is another title");
        check(l.match("movie", 693134, "Dune: Part Two") == null, "having seen the first isn't having seen the second");

        // Netflix's: shows by name only, films by number where the Mac was sure
        l.add("tv", 0, "Avatar", 20 * DAY, 30 * DAY, 1, true);
        check(l.match("tv", 82452, "Avatar: The Last Airbender") != null, "an imported show is cut at its first colon");
        check(l.match("movie", 76600, "Avatar: The Way of Water") == null, "but only for shows");
        l.add("movie", 0, "It’s a Wonderful Life", 5 * DAY, 5 * DAY, 1, true);
        check(l.match("movie", 1585, "It's a Wonderful Life") != null, "either apostrophe");

        // The same again: nothing new
        int n = l.size();
        check(!l.add("tv", 0, "Avatar", 20 * DAY, 30 * DAY, 1, true) && l.size() == n, "importing twice changes nothing");
        check(l.add("tv", 0, "Avatar", 15 * DAY, 40 * DAY, 1, true) && l.size() == n, "an older and a newer day widen it");
        SeenList.Title a = l.match("tv", 0, "Avatar");
        check(a.first == 15 * DAY && a.last == 40 * DAY && a.imported, "first and last day");
        check(l.add("tv", 246, "Avatar", 41 * DAY, 41 * DAY, 0.6f, false) && l.size() == n && a.tmdb == 246 && !a.imported && a.part == 1,
                "watched here too: its number is learned, and it's no longer only imported");

        // Kept, and read back the same; a title can't break the file
        l.add("movie", 7, "Tab\tand\nline", DAY, DAY, 0.55f, false);
        l.save();
        SeenList again = new SeenList(f);
        check(!again.isNew() && again.size() == l.size(), "read back: " + again.size());
        check(again.match("movie", 7, "x").title.equals("Tab and line") && Math.abs(again.match("movie", 7, "x").part - 0.55f) < 0.01f, "one line each");
        check(again.match("tv", 246, "x").first == 15 * DAY, "days kept");
        Files.write(f.toPath(), "junk\n\nmovie\tx\t1\nmovie\t9\t1\t2\t100\t0\tFine\n".getBytes(StandardCharsets.UTF_8));
        check(new SeenList(f).size() == 1, "a broken line is left out, the rest stays");

        // Taking back
        again.remove(again.match("movie", 7, "x"));
        check(again.match("movie", 7, "Tab and line") == null, "removed by number and by title");
        n = again.size();
        again.dropImported();
        check(again.match("movie", 1585, "It's a Wonderful Life") == null && again.match("tv", 246, "x") != null && again.size() == n - 1,
                "an import cleared: only what nobody watched here goes");
        again.clear();
        again.save();
        check(new SeenList(f).size() == 0 && !new SeenList(f).isNew(), "cleared stays cleared: the diary isn't copied in again");

        // 10,000 titles stay quick and small
        SeenList big = new SeenList(f);
        for (int i = 0; i < 10_000; i++) big.add("movie", i + 1, "A film with a usual name " + i, i * DAY, i * DAY, 1, true);
        big.save();
        check(f.length() < 1_500_000, "about 1 MB: " + f.length());
        long t = System.nanoTime();
        SeenList back = new SeenList(f);
        for (int i = 0; i < 10_000; i++) if (back.match("movie", 0, "A film with a usual name " + i) == null) throw new AssertionError("lost " + i);
        long ms = (System.nanoTime() - t) / 1_000_000;
        check(ms < 2_000, "read and asked 10,000 times in " + ms + " ms");
        SeenList guest = new SeenList(null);
        guest.add("movie", 1, "X", 1, 1, 1, false);
        guest.save();
        check(guest.match("movie", 1, "X") != null, "Guest's lives in memory");
        check(f.delete(), "tidy");
        System.out.println("SeenListTest: " + checks + " checks passed");
    }
}
