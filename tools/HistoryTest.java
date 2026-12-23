package dev.mahit.tv;

/** Imported watch history: what's kept, what Welly is told, what leaves the picks. */
public final class HistoryTest {
    private static int checks;

    private static void check(boolean value, String message) {
        checks++;
        if (!value) throw new AssertionError(message);
    }

    public static void main(String[] args) throws Exception {
        History.Taste t = new History.Taste();
        check(t.isEmpty() && History.prompt(t).isEmpty(), "nothing imported: nothing said");
        History.parse("{\"shows\":[{\"title\":\"Dark\",\"count\":9},{\"title\":\"Dark\"},{\"title\":\"\\u0007\"},{}],"
                + "\"movies\":[{\"title\":\"The Irishman\"}],\"channels\":[{\"title\":\"Veritasium\",\"count\":3}]}", t);
        check(t.shows.size() == 1 && t.shows.get(0).equals("Dark"), "one Dark, blanks and control characters dropped: " + t.shows);
        History.parse("{\"channels\":[{\"title\":\"Kurzgesagt\"}]}", t);
        check(t.channels.size() == 2 && t.movies.size() == 1, "a second service adds to the first");
        String p = History.prompt(t);
        check(p.contains("Veritasium; Kurzgesagt") && !p.contains("Dark") && !p.contains("Irishman"), "only the channels go to the brain: " + p);
        StringBuilder many = new StringBuilder("{\"shows\":[");
        for (int i = 0; i < 100; i++) many.append(i == 0 ? "" : ",").append("{\"title\":\"S").append(i).append("\"}");
        History.Taste big = new History.Taste();
        History.parse(many.append("]}").toString(), big);
        check(big.shows.size() == History.KEEP, "at most KEEP for the taste");
        java.util.List<SeenList.Title> all = History.all(many.toString(), 9);
        check(all.size() == 100 && all.get(0).kind.equals("tv") && all.get(0).first == 9 && all.get(0).last == 9 && all.get(0).imported, "every one for the seen list; no date: the day it came");
        all = History.all("{\"movies\":[{\"title\":\"Heat\",\"id\":949,\"first\":1700000000,\"last\":1710000000},{\"title\":\"\"}],\"channels\":[{\"title\":\"X\"}]}", 9);
        check(all.size() == 1 && all.get(0).tmdb == 949 && all.get(0).first == 1_700_000_000_000L && all.get(0).last == 1_710_000_000_000L, "with its number and days");
        System.out.println("HistoryTest: " + checks + " checks passed");
    }
}
