import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Generira zvukove alarma (WAV, 44.1 kHz, mono, 16-bit).
 *
 * Pravila za čist zvuk:
 *  - samo harmonijski tonovi (višekratnici osnovne frekvencije) -> melodično, ne "metalno"
 *  - meki početak svake note (5-15 ms) -> bez pucketanja
 *  - bez zasićenja/izobličenja, samo normalizacija na -1 dBFS -> bez krčanja
 *  - frekvencije 600-2000 Hz, gdje su zvučnici mobitela najglasniji
 * Repovi tonova se "omotavaju" na početak pa se petlja vrti bez šava.
 *
 * Pokretanje: java tools/SoundGen.java res/raw
 */
public class SoundGen {
    static final int SR = 44100;

    public static void main(String[] args) throws IOException {
        Path out = Paths.get(args.length > 0 ? args[0] : "res/raw");
        Files.createDirectories(out);
        write(out.resolve("zvono.wav"), chimes());
        write(out.resolve("mehanicka.wav"), ringRing());
        write(out.resolve("bip.wav"), beeps());
        write(out.resolve("marimba.wav"), marimba());
        write(out.resolve("jutro.wav"), morning());
        write(out.resolve("puls.wav"), pulse());
        // 1.0.2: glasni, prodorni tonovi (2-4 kHz, gdje je uho najosjetljivije)
        write(out.resolve("sirena.wav"), siren());
        write(out.resolve("digitalni.wav"), digitalWatch());
        write(out.resolve("protupozarni.wav"), fireAlarm());
        write(out.resolve("piezo.wav"), piezo());
        write(out.resolve("elektricno.wav"), electricBell());
        write(out.resolve("ubrzani.wav"), rising());
        write(out.resolve("radar.wav"), radar());
        write(out.resolve("zvizdaljka.wav"), whistle());
        write(out.resolve("dvoton.wav"), twoTone());
        write(out.resolve("zujalica.wav"), buzzer());
        System.out.println("Zvukovi spremljeni u " + out.toAbsolutePath());
    }

    static double[] buf(double sec) {
        return new double[(int) (sec * SR)];
    }

    static void add(double[] b, int i, double v) {
        int n = b.length;
        b[((i % n) + n) % n] += v;
    }

    /** Glatka ovojnica: kosinusni početak, eksponencijalno gašenje. */
    static double attack(double t, double a) {
        if (t >= a) return 1;
        return 0.5 - 0.5 * Math.cos(Math.PI * t / a);
    }

    /** Mekana "staklena" zvonca: čisti harmonijski ton koji polako zvoni. */
    static void chime(double[] b, double t0, double f, double amp, double decay) {
        double[] h = {1, 2, 3};
        double[] a = {1.0, 0.18, 0.05};
        int start = (int) (t0 * SR);
        int n = Math.min(b.length, (int) (decay * 5 * SR));
        for (int k = 0; k < h.length; k++) {
            double w = 2 * Math.PI * f * h[k] / SR;
            double dk = decay / (1 + k * 1.5);
            for (int i = 0; i < n; i++) {
                double t = (double) i / SR;
                add(b, start + i, amp * a[k] * attack(t, 0.006) * Math.exp(-t / dk) * Math.sin(w * i));
            }
        }
    }

    static double[] chimes() {
        double[] b = buf(2.4);
        // C6 E6 G6 C7, pa G6 C7 zajedno
        double[] up = {1046.5, 1318.5, 1568.0, 2093.0};
        for (int i = 0; i < 4; i++) chime(b, i * 0.18, up[i], 1.0, 0.55);
        chime(b, 0.95, 1568.0, 0.8, 0.6);
        chime(b, 1.13, 2093.0, 0.9, 0.7);
        chime(b, 1.13, 1046.5, 0.5, 0.7);
        return finish(b);
    }

    /** "Zvrrr-zvrrr" kao stari telefon/budilica, ali čistim tonom. */
    static double[] ringRing() {
        double[] b = buf(2.0);
        double f = 1400;
        for (int burst = 0; burst < 2; burst++) {
            double t0 = burst * 0.55;
            int len = (int) (0.42 * SR);
            int start = (int) (t0 * SR);
            for (int i = 0; i < len; i++) {
                double t = (double) i / SR;
                double trem = 0.55 + 0.45 * Math.sin(2 * Math.PI * 18 * t); // brzo "titranje"
                double env = attack(t, 0.012) * attack((double) (len - i) / SR, 0.02);
                double w = 2 * Math.PI * f * t;
                double v = Math.sin(w) + 0.22 * Math.sin(2 * w) + 0.06 * Math.sin(3 * w);
                add(b, start + i, env * trem * v);
            }
        }
        return finish(b);
    }

    static double[] beeps() {
        double[] b = buf(1.2);
        double f = 1760;
        for (int k = 0; k < 4; k++) {
            int start = (int) (k * 0.16 * SR);
            int len = (int) (0.10 * SR);
            for (int i = 0; i < len; i++) {
                double t = (double) i / SR;
                double env = attack(t, 0.008) * attack((double) (len - i) / SR, 0.012);
                double w = 2 * Math.PI * f * t;
                add(b, start + i, env * (Math.sin(w) + 0.15 * Math.sin(2 * w)));
            }
        }
        return finish(b);
    }

    static void marimbaNote(double[] b, double t0, double f, double amp) {
        int start = (int) (t0 * SR);
        int n = Math.min(b.length, (int) (1.4 * SR));
        for (int i = 0; i < n; i++) {
            double t = (double) i / SR;
            double v = Math.exp(-t / 0.35) * Math.sin(2 * Math.PI * f * t)
                    + 0.25 * Math.exp(-t / 0.06) * Math.sin(2 * Math.PI * 4 * f * t);
            add(b, start + i, amp * attack(t, 0.004) * v);
        }
    }

    static double[] marimba() {
        double[] b = buf(2.0);
        double[] seq = {784.0, 987.8, 1174.7, 1568.0, 1174.7, 1568.0, 1975.5, 1568.0};
        for (int i = 0; i < seq.length; i++) marimbaNote(b, i * 0.14, seq[i], i == 6 ? 1.0 : 0.85);
        return finish(b);
    }

    static void flute(double[] b, double t0, double dur, double f, double amp) {
        int start = (int) (t0 * SR);
        int n = (int) ((dur + 0.2) * SR);
        double phase = 0;
        for (int i = 0; i < n; i++) {
            double t = (double) i / SR;
            double env;
            if (t < dur) env = attack(t, 0.025) * (1 - 0.2 * Math.min(1, t / 0.2));
            else env = 0.8 * Math.exp(-(t - dur) / 0.06);
            double vib = 1 + 0.003 * Math.sin(2 * Math.PI * 5.5 * t);
            phase += 2 * Math.PI * f * vib / SR;
            double v = Math.sin(phase) + 0.25 * Math.sin(2 * phase) + 0.08 * Math.sin(3 * phase);
            add(b, start + i, amp * env * v);
        }
    }

    static double[] morning() {
        double[] b = buf(2.8);
        double[][] mel = {
                {784.0, 0.00, 0.18}, {987.8, 0.20, 0.18}, {1174.7, 0.40, 0.18}, {1568.0, 0.60, 0.36},
                {1480.0, 1.00, 0.18}, {1174.7, 1.20, 0.18}, {1318.5, 1.40, 0.18}, {1568.0, 1.60, 0.55},
        };
        for (double[] m : mel) flute(b, m[1], m[2], m[0], 1.0);
        return finish(b);
    }

    static double[] pulse() {
        double[] b = buf(1.4);
        double f = 1320;
        for (int k = 0; k < 6; k++) {
            int start = (int) (k * 0.14 * SR);
            int len = (int) (0.09 * SR);
            for (int i = 0; i < len; i++) {
                double t = (double) i / SR;
                double env = attack(t, 0.01) * attack((double) (len - i) / SR, 0.015);
                double w = 2 * Math.PI * f * t;
                add(b, start + i, env * (Math.sin(w) + 0.2 * Math.sin(2 * w)));
            }
        }
        return finish(b);
    }

    // ---------------- glasni tonovi (1.0.2) ----------------
    // Namjerno oštri: "kvadratni" val složen od neparnih harmonika, ali ograničen ispod
    // 16 kHz da ne nastane krčanje (aliasing). Svaki ton ima mekani početak i kraj bez klika.

    /** Kvadratni val ograničenog spektra za fazu ph (radijani) i trenutnu frekvenciju f. */
    static double square(double ph, double f) {
        double v = 0;
        for (int k = 1; k * f < 16000 && k <= 15; k += 2) {
            // harmonici blizu granice se postupno utišavaju, da kod klizanja visine ne "kucnu"
            double fade = Math.min(1, (16000 - k * f) / 2500);
            v += fade * Math.sin(k * ph) / k;
        }
        return v;
    }

    /** Ton stalne visine od t0 u trajanju dur sekundi. */
    static void beep(double[] b, double t0, double dur, double f, double amp) {
        int start = (int) (t0 * SR), len = (int) (dur * SR);
        double w = 2 * Math.PI * f / SR;
        for (int i = 0; i < len; i++) {
            double env = attack((double) i / SR, 0.003) * attack((double) (len - i) / SR, 0.004);
            add(b, start + i, amp * env * square(w * i, f));
        }
    }

    /** Ton kojem se visina mijenja po funkciji freq(t), t od 0 do dur. */
    interface Freq {
        double at(double t);
    }

    static void glide(double[] b, double t0, double dur, Freq fq, double amp) {
        int start = (int) (t0 * SR), len = (int) (dur * SR);
        double ph = 0;
        for (int i = 0; i < len; i++) {
            double t = (double) i / SR;
            double f = fq.at(t);
            ph += 2 * Math.PI * f / SR;
            double env = attack(t, 0.003) * attack((double) (len - i) / SR, 0.004);
            add(b, start + i, amp * env * square(ph, f));
        }
    }

    /** Brza policijska sirena ("yelp"): 1,4 - 3 kHz gore-dolje četiri puta u sekundi. */
    static double[] siren() {
        double[] b = buf(1.0);
        glide(b, 0, 1.0, t -> 2200 - 800 * Math.cos(2 * Math.PI * 4 * t), 1.0);
        return finish(b);
    }

    /** Digitalni ručni sat: četiri kratka piska na 4 kHz, pa stanka. */
    static double[] digitalWatch() {
        double[] b = buf(1.0);
        for (int k = 0; k < 4; k++) beep(b, k * 0.11, 0.06, 4000, 1.0);
        return finish(b);
    }

    /** Protupožarni alarm (uzorak "tri piska"): 3,1 kHz, 0,5 s ton / 0,5 s tišina, ×3, stanka. */
    static double[] fireAlarm() {
        double[] b = buf(4.0);
        for (int k = 0; k < 3; k++) beep(b, k * 1.0, 0.5, 3100, 1.0);
        return finish(b);
    }

    /** Piezo pištalica: duga, ravna 3,4 kHz pištanja. */
    static double[] piezo() {
        double[] b = buf(1.2);
        beep(b, 0, 0.8, 3400, 1.0);
        return finish(b);
    }

    /** Električno školsko zvono: brzo izmjenjivanje dva visoka tona (25 puta u sekundi). */
    static double[] electricBell() {
        double[] b = buf(1.6);
        double step = 0.02;
        for (int k = 0; k * step < 1.2; k++) beep(b, k * step, step, k % 2 == 0 ? 2600 : 3200, 1.0);
        return finish(b);
    }

    /** Pisci koji postaju sve brži i viši, kao alarm koji se "ljuti". */
    static double[] rising() {
        double[] b = buf(2.4);
        double t = 0;
        double gap = 0.22, f = 2000;
        while (t < 2.1) {
            beep(b, t, Math.min(0.08, gap * 0.6), f, 1.0);
            t += gap;
            gap = Math.max(0.07, gap * 0.86);
            f = Math.min(3800, f * 1.06);
        }
        return finish(b);
    }

    /** Radar: kratki pisci koji kližu naviše, 2 → 3,6 kHz. */
    static double[] radar() {
        double[] b = buf(1.2);
        for (int k = 0; k < 3; k++) glide(b, k * 0.2, 0.12, t -> 2000 + 1600 * t / 0.12, 1.0);
        return finish(b);
    }

    /** Sudačka zviždaljka: 3 kHz s brzim treperenjem (kuglica u zviždaljci). */
    static double[] whistle() {
        double[] b = buf(1.5);
        int len = (int) (1.1 * SR);
        double ph = 0;
        for (int i = 0; i < len; i++) {
            double t = (double) i / SR;
            double f = 3000 + 180 * Math.sin(2 * Math.PI * 32 * t);
            ph += 2 * Math.PI * f / SR;
            double trem = 0.75 + 0.25 * Math.sin(2 * Math.PI * 32 * t);
            double env = attack(t, 0.01) * attack((double) (len - i) / SR, 0.02);
            // zviždaljka je skoro čisti ton; malo drugog harmonika za oštrinu
            add(b, i, env * trem * (Math.sin(ph) + 0.3 * Math.sin(2 * ph)));
        }
        return finish(b);
    }

    /** Dvotonska sirena: 2 kHz i 2,7 kHz izmjenično po četvrt sekunde. */
    static double[] twoTone() {
        double[] b = buf(1.0);
        beep(b, 0, 0.25, 2000, 1.0);
        beep(b, 0.25, 0.25, 2700, 1.0);
        beep(b, 0.5, 0.25, 2000, 1.0);
        beep(b, 0.75, 0.25, 2700, 1.0);
        return finish(b);
    }

    /** Zujalica: hrapavi 2,4 kHz ton koji se pali i gasi 12 puta u sekundi. */
    static double[] buzzer() {
        double[] b = buf(1.0);
        double step = 1.0 / 12;
        for (int k = 0; k < 12; k++) beep(b, k * step, step * 0.6, 2400, 1.0);
        return finish(b);
    }

    /** Samo normalizacija na -1 dBFS, bez izobličenja. */
    static double[] finish(double[] b) {
        double peak = 1e-9;
        for (double v : b) peak = Math.max(peak, Math.abs(v));
        double g = 0.89 / peak;
        for (int i = 0; i < b.length; i++) b[i] *= g;
        return b;
    }

    static void write(Path p, double[] s) throws IOException {
        int dataLen = s.length * 2;
        ByteBuffer bb = ByteBuffer.allocate(44 + dataLen).order(ByteOrder.LITTLE_ENDIAN);
        bb.put("RIFF".getBytes()).putInt(36 + dataLen).put("WAVE".getBytes());
        bb.put("fmt ".getBytes()).putInt(16).putShort((short) 1).putShort((short) 1)
                .putInt(SR).putInt(SR * 2).putShort((short) 2).putShort((short) 16);
        bb.put("data".getBytes()).putInt(dataLen);
        for (double v : s) bb.putShort((short) Math.round(Math.max(-1, Math.min(1, v)) * 32767));
        Files.write(p, bb.array());
    }
}
