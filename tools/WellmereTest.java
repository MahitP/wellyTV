package dev.mahit.tv;

import java.util.Arrays;
import java.util.List;

/** Whose recent sites the Top Shelf shows: never one person's on another's home screen. And the questions it hands Welly. */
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
        ok("what's on tonight?".equals(Wellmere.question("  what's on\n tonight? ")), "a question, on one line");
        ok(Wellmere.question(" \n") == null && Wellmere.question(null) == null, "nothing to ask");
        ok(Wellmere.question(new String(new char[900]).replace('\0', 'a')).length() == 500, "not endless");
        System.out.println("WellmereTest: " + checks + " checks passed");
    }
}
