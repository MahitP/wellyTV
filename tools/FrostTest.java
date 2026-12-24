package dev.mahit.tv;

/** The aurora's noise: its hash is whole numbers only, so every GPU and the processor's copy (Frost) agree on it. */
public final class FrostTest {
    private static long mod(long v) { return Math.floorMod(v, 289L); }

    public static void main(String[] args) {
        int[] seen = new int[10];
        for (int x = -700; x <= 700; x += 3) {
            for (int y = -700; y <= 700; y++) {
                long a = mod(x), b = mod((34 * a + 1) * a) + mod(y);
                float want = mod((34 * b + 1) * b) / 289f, got = Frost.hash(x, y);
                if (want != got) throw new AssertionError("hash(" + x + ", " + y + ") is " + got + ", exactly " + want);
                seen[(int) (got * 10)]++;
            }
        }
        int all = 0;
        for (int n : seen) all += n;
        for (int n : seen) if (n < all / 20 || n > all / 5) throw new AssertionError("uneven: " + n + " of " + all);
        System.out.println("FrostTest: passed");
    }
}
