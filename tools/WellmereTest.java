package dev.mahit.tv;

import java.util.Arrays;
import java.util.List;

/** Whose recent sites the Top Shelf shows: never one person's on another's home screen. */
public final class WellmereTest {
    private static int checks;

    private static void ok(boolean v, String m) {
        if (!v) throw new AssertionError(m);
        checks++;
    }

    public static void main(String[] args) {
        List<String> people = Arrays.asList("Ana", "Ben", "Guest");
        ok(Wellmere.theirs("Ana", "Ana", true, people), "your own");
        ok(Wellmere.theirs("ben", "Ben", false, people), "your own, whatever the capitals");
        ok(!Wellmere.theirs("Ben", "Ana", true, people), "not another person's, even for a manager");
        ok(!Wellmere.theirs("Ana", "Guest", false, people), "not a guest's to see");
        ok(Wellmere.theirs("Personal", "Ana", true, people), "nobody's name: the manager's");
        ok(!Wellmere.theirs("Personal", "Ben", false, people), "nobody's name: nobody else's");
        ok(!Wellmere.theirs(null, "Ana", true, people), "no name at all: not shown");
        System.out.println("WellmereTest: " + checks + " checks passed");
    }
}
