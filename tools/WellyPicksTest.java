package dev.mahit.tv;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** WellyPicks: what's left out, what comes first, the mix, and why. */
public final class WellyPicksTest {
    private static int checks;
    private static final java.util.Set<Integer> COOL = Collections.emptySet();

    private static void check(boolean value, String message) {
        checks++;
        if (!value) throw new AssertionError(message);
    }

    private static WellyPicks.Pick p(long id, double rating, int rank, Integer... genres) {
        return new WellyPicks.Pick(id, "T" + id, new ArrayList<>(Arrays.asList(genres)), rating, rank);
    }

    private static List<Long> ids(List<WellyPicks.Pick> l) {
        List<Long> out = new ArrayList<>();
        for (WellyPicks.Pick x : l) out.add(x.id);
        return out;
    }

    public static void main(String[] args) {
        List<Integer> none = Collections.emptyList();
        // Seen ones leave; what was asked for beats popularity.
        List<WellyPicks.Pick> all = new ArrayList<>(Arrays.asList(p(1, 7, 0, 18), p(2, 7, 1, 35), p(3, 7, 2, 18)));
        all.get(2).seen = true;
        List<WellyPicks.Pick> out = WellyPicks.order(all, 35, none, 0, COOL, 1);
        check(ids(out).equals(Arrays.asList(2L, 1L)), "asked-for first, seen gone: " + ids(out));
        check(out.get(0).why.get(0).equals("asked:35"), "why: " + out.get(0).why);
        check(WellyPicks.english(out.get(0).why).contains("you asked for comedy"), WellyPicks.english(out.get(0).why));
        // Taste lifts a title; a rating of 8 says so.
        out = WellyPicks.order(new ArrayList<>(Arrays.asList(p(1, 6.5, 0, 28), p(2, 8.2, 3, 80))), 0, Arrays.asList(80), 0, COOL, 1);
        check(out.get(0).id == 2 && out.get(0).why.contains("taste:80") && out.get(0).why.contains("rated:8.2"), "taste and rating: " + out.get(0).why);
        check(WellyPicks.english(out.get(1).why).equals("popular on your apps now"), "plain popular: " + out.get(1).why);
        // Today's pattern counts, but less than taste.
        out = WellyPicks.order(new ArrayList<>(Arrays.asList(p(1, 7, 0, 99), p(2, 7, 0, 27))), 0, none, 27, COOL, 1);
        check(out.get(0).id == 2 && out.get(0).why.contains("today:27"), "today: " + out.get(0).why);
        // No three alike in a row.
        all = new ArrayList<>();
        for (int i = 0; i < 4; i++) all.add(p(i, 8, i, 35));
        all.add(p(9, 6, 9, 18));
        out = WellyPicks.order(all, 0, none, 0, COOL, 1);
        check(out.get(2).id == 9, "the third isn't a third comedy: " + ids(out));
        // One of the first three outside their usual.
        all = new ArrayList<>();
        for (int i = 0; i < 4; i++) all.add(p(i, 7, i, i % 2 == 0 ? 80 : 53));
        all.add(p(9, 6, 9, 99));
        out = WellyPicks.order(all, 0, Arrays.asList(80, 53), 0, COOL, 1);
        check(out.get(2).id == 9 && out.get(2).why.get(0).equals("different"), "a different one third: " + ids(out));
        check(WellyPicks.english(out.get(2).why).startsWith("a bit different"), WellyPicks.english(out.get(2).why));
        // Without a taste, nothing is moved for being different.
        out = WellyPicks.order(all, 0, none, 0, COOL, 1);
        check(!out.get(2).why.contains("different"), "no taste, no different: " + out.get(2).why);
        // The surprise is the same all day, and differs on another.
        List<Long> a = ids(WellyPicks.order(flat(), 0, none, 0, COOL, 7)), b = ids(WellyPicks.order(flat(), 0, none, 0, COOL, 7));
        check(a.equals(b), "same day, same order");
        boolean differs = false;
        for (long d = 8; d < 20 && !differs; d++) differs = !ids(WellyPicks.order(flat(), 0, none, 0, COOL, d)).equals(a);
        check(differs, "another day can change it");
        check(WellyPicks.order(new ArrayList<WellyPicks.Pick>(), 0, none, 0, COOL, 1).isEmpty(), "nothing in, nothing out");
        out = WellyPicks.order(new ArrayList<>(Arrays.asList(p(1, 7, 0, 28), p(2, 7, 1, 99))), 0, none, 0, Collections.singleton(28), 1);
        check(ids(out).equals(Arrays.asList(2L, 1L)), "one they seem not to like comes last");
        List<WellyPicks.Pick> front = Arrays.asList(p(9, 7, 0, 27)), rest = Arrays.asList(p(1, 7, 0, 18), p(9, 7, 1, 27));
        check(ids(WellyPicks.lead(front, rest)).equals(Arrays.asList(9L, 1L)), "the seasonal one first, once");
        check(WellyPicks.english(Arrays.asList("season:christmas", "taste:27")).equals("it's for Christmas; you watch a lot of horror"), "why");
        // The words and the cards are about the same titles: {titles the search found}, the first `n` of them on cards.
        List<String> found = Arrays.asList("Proxies", "Ray Gunn", "Knives Out", "Up", "Frozen", "Frozen II");
        check(WellyPicks.shown("Ray Gunn is on Netflix.", found, 1).equals(Arrays.asList(1)), "the one it names, not the first found");
        check(WellyPicks.shown("Try Proxies.", found, 1).equals(Arrays.asList(0)), "the first is named: as it was");
        check(WellyPicks.shown("Knives Out, or Proxies if you're tired.", found, 1).equals(Arrays.asList(2, 0)), "both it names, in its order");
        check(WellyPicks.shown("KNIVES OUT it is", found, 3).equals(Arrays.asList(2, 0, 1)), "named first, then the rest of the three");
        check(WellyPicks.shown("Here's what I found. Up to you.", found, 3).equals(Arrays.asList(0, 1, 2)), "none named (a short title is an ordinary word)");
        check(WellyPicks.shown("Frozen II is the better one.", found, 1).equals(Arrays.asList(5)), "the longer title isn't the shorter one too");
        check(WellyPicks.shown("Frozenness, reproxies.", found, 1).equals(Arrays.asList(0)), "whole words only");
        check(WellyPicks.shown("Don’t Look Up is on Netflix", Arrays.asList("A", "Don't Look Up"), 1).equals(Arrays.asList(1)), "either apostrophe");
        check(WellyPicks.shown("Deadpool and Wolverine is on.", Arrays.asList("A", "Deadpool & Wolverine"), 1).equals(Arrays.asList(1)), "and for &");
        check(WellyPicks.shown("Hello", new ArrayList<String>(), 3).isEmpty(), "no titles");
        System.out.println("WellyPicksTest: " + checks + " checks passed");
    }

    private static List<WellyPicks.Pick> flat() {
        List<WellyPicks.Pick> l = new ArrayList<>();
        for (int i = 0; i < 8; i++) l.add(p(i, 7, 0, 10 + i));
        return l;
    }
}
