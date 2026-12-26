package dev.mahit.tv;

/** Guest: where the apps are stays when the TV locks or the app starts again; the theme and everything else are forgotten. */
public final class GuestPrefsTest {
    public static void main(String[] a) {
        ProfileManager.MemoryPrefs disk = new ProfileManager.MemoryPrefs(null);
        ProfileManager.MemoryPrefs guest = new ProfileManager.MemoryPrefs(disk);
        guest.edit().putString("shelf", "netflix,live").putString("layout", "{}").putString("topButtons", "wifi")
                .putString("theme", "dark").putString("watchLog", "[]").apply();
        check("dark".equals(guest.getString("theme", "")), "the theme holds until the lock");
        check(disk.getAll().size() == 3, "only where things are is written down: " + disk.getAll().keySet());

        guest = new ProfileManager.MemoryPrefs(disk);   // locked, or a new process
        check("netflix,live".equals(guest.getString("shelf", null)) && "{}".equals(guest.getString("layout", null))
                && "wifi".equals(guest.getString("topButtons", null)), "moved apps went back");
        check(!guest.contains("theme") && !guest.contains("watchLog"), "the rest was kept");

        guest.edit().remove("shelf").apply();   // Undo of the first move
        check(!new ProfileManager.MemoryPrefs(disk).contains("shelf"), "an undone move came back");
        guest.edit().clear().apply();
        check(new ProfileManager.MemoryPrefs(disk).getAll().isEmpty(), "a reset leaves Guest's apps moved");
        System.out.println("GuestPrefsTest: passed");
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }
}
