package app.budilica;

import java.util.Random;

final class Quiz {
    final String text;
    final int answer;

    private Quiz(String text, int answer) {
        this.text = text;
        this.answer = answer;
    }

    static String[] levels() {
        return new String[]{L.t(R.string.level_easy), L.t(R.string.level_medium), L.t(R.string.level_hard)};
    }

    static String example(int diff) {
        switch (diff) {
            case 1: return L.t(R.string.example_medium);
            case 2: return L.t(R.string.example_hard);
            default: return L.t(R.string.example_easy);
        }
    }

    private static int r(Random rnd, int lo, int hi) {
        return lo + rnd.nextInt(hi - lo + 1);
    }

    static Quiz make(int diff, Random rnd) {
        int a, b;
        switch (diff) {
            case 1: {
                int t = rnd.nextInt(3);
                if (t == 0) { a = r(rnd, 11, 49); b = r(rnd, 3, 9); return new Quiz(a + " + " + b, a + b); }
                if (t == 1) { a = r(rnd, 20, 60); b = r(rnd, 3, 19); return new Quiz(a + " − " + b, a - b); }
                a = r(rnd, 2, 9); b = r(rnd, 2, 9); return new Quiz(a + " × " + b, a * b);
            }
            case 2: {
                int t = rnd.nextInt(3);
                if (t == 0) { a = r(rnd, 15, 99); b = r(rnd, 15, 99); return new Quiz(a + " + " + b, a + b); }
                if (t == 1) { a = r(rnd, 50, 99); b = r(rnd, 11, 49); return new Quiz(a + " − " + b, a - b); }
                a = r(rnd, 3, 12); b = r(rnd, 3, 12); return new Quiz(a + " × " + b, a * b);
            }
            default: {
                if (rnd.nextBoolean()) { a = r(rnd, 1, 9); b = r(rnd, 1, 9); return new Quiz(a + " + " + b, a + b); }
                a = r(rnd, 3, 9); b = r(rnd, 1, a); return new Quiz(a + " − " + b, a - b);
            }
        }
    }
}
