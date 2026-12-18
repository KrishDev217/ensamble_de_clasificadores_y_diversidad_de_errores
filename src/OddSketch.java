import java.util.Arrays;

// Odd Sketch (Mitzenmacher, Pagh y Pham, 2014) construido sobre firmas MinHash.
//
// Las funciones MinHash son hashes de mezcla (SplitMix64) con una sal por funcion; un hash lineal
// a*x+b mod p sesga la estimacion cuando los ids son consecutivos.
//
// Idea: la firma MinHash de un conjunto S es el conjunto de pares (i, minhash_i(S)), i = 0..k-1.
// El odd sketch de S es un vector de nBits bits: cada par de la firma voltea (XOR) un bit elegido
// por hashing. Si dos conjuntos coinciden en la posicion i, ambos voltean el mismo bit y el XOR
// de los sketches lo cancela. Cada posicion donde difieren aporta dos pares distintos.
// Con z = bits activos de (sketch(A) XOR sketch(B)) se estima el tamano de la diferencia
// simetrica de las firmas:   delta = -(nBits / 2) * ln(1 - 2z / nBits)
// y como Pr[minhash_i(A) = minhash_i(B)] = J(A,B), hay k(1-J) posiciones distintas y delta = 2k(1-J):
//                              J_estimado = 1 - delta / (2k)
// Condiciones de validez: z < nBits/2 (si no, el logaritmo no existe) y delta pequeno frente a nBits.
public class OddSketch {

    private static final long GAMMA = 0x9E3779B97F4A7C15L;

    // Mezcla de 64 bits (finalizador de SplitMix64), determinista e independiente de la plataforma
    static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    // Configuracion compartida: ambos sketches comparados deben usar las mismas funciones MinHash
    public static class Config {
        public final int k;          // cantidad de funciones MinHash
        public final int nBits;      // longitud del vector binario (multiplo de 64)
        public final long seed;
        public final double maxFill; // fraccion de bits activos que se considera saturacion (< 0.5)
        final long[] salt;   // una sal por funcion MinHash
        final long posSeed;

        public Config(int k, int nBits, long seed, double maxFill) {
            if (k < 1) {
                throw new IllegalArgumentException("k debe ser >= 1");
            }
            if (nBits < 64 || nBits % 64 != 0) {
                throw new IllegalArgumentException("nBits debe ser multiplo de 64 y >= 64");
            }
            if (!(maxFill > 0.0 && maxFill < 0.5)) {
                throw new IllegalArgumentException("maxFill debe estar en (0, 0.5)");
            }
            this.k = k;
            this.nBits = nBits;
            this.seed = seed;
            this.maxFill = maxFill;
            this.salt = new long[k];
            long state = seed;
            for (int i = 0; i < k; i++) {
                state += GAMMA;
                salt[i] = mix(state);
            }
            state += GAMMA;
            this.posSeed = mix(state);
        }

        public boolean sameAs(Config o) {
            return o != null && k == o.k && nBits == o.nBits && seed == o.seed && maxFill == o.maxFill;
        }

        @Override
        public String toString() {
            return "k=" + k + ",bits=" + nBits + ",seed=" + seed + ",maxFill=" + maxFill;
        }
    }

    // Resultado de estimar Jaccard con dos sketches
    public static class Estimate {
        public final int bitsOn;
        public final double fill;
        public final boolean saturated;
        public final double deltaHat;   // NaN si hay saturacion
        public final double jaccardRaw; // sin recortar; NaN si hay saturacion

        Estimate(int bitsOn, double fill, boolean saturated, double deltaHat, double jaccardRaw) {
            this.bitsOn = bitsOn;
            this.fill = fill;
            this.saturated = saturated;
            this.deltaHat = deltaHat;
            this.jaccardRaw = jaccardRaw;
        }
    }

    private final Config cfg;
    private final long[] words;
    private final boolean empty;
    public final long hashEvaluations; // conteo de operaciones de la construccion

    private OddSketch(Config cfg, long[] words, boolean empty, long hashEvaluations) {
        this.cfg = cfg;
        this.words = words;
        this.empty = empty;
        this.hashEvaluations = hashEvaluations;
    }

    // Construye el sketch de un conjunto de ids (los duplicados se ignoran: es un conjunto)
    public static OddSketch build(int[] set, Config cfg) {
        if (set == null || cfg == null) {
            throw new IllegalArgumentException("Conjunto y configuracion no pueden ser nulos");
        }
        int[] sorted = Arrays.copyOf(set, set.length);
        Arrays.sort(sorted);
        int m = 0;
        for (int i = 0; i < sorted.length; i++) {
            if (sorted[i] < 0) {
                throw new IllegalArgumentException("Los ids deben ser no negativos: " + sorted[i]);
            }
            if (i == 0 || sorted[i] != sorted[i - 1]) {
                sorted[m++] = sorted[i];
            }
        }
        long[] words = new long[cfg.nBits / 64];
        if (m == 0) {
            return new OddSketch(cfg, words, true, 0L);
        }

        long[] minv = new long[cfg.k];
        Arrays.fill(minv, Long.MAX_VALUE);
        for (int e = 0; e < m; e++) {
            long x = sorted[e];
            for (int i = 0; i < cfg.k; i++) {
                // Funcion MinHash i: hash de mezcla de 64 bits con sal propia (63 bits utiles)
                long h = mix(x * GAMMA + cfg.salt[i]) >>> 1;
                if (h < minv[i]) minv[i] = h;
            }
        }
        for (int i = 0; i < cfg.k; i++) {
            long h = mix(cfg.posSeed ^ (((long) i) << 32) ^ minv[i]);
            int pos = (int) Long.remainderUnsigned(h, cfg.nBits);
            words[pos >>> 6] ^= 1L << (pos & 63);
        }
        return new OddSketch(cfg, words, false, (long) cfg.k * m);
    }

    public boolean isEmpty() {
        return empty;
    }

    public Config config() {
        return cfg;
    }

    public int spaceBits() {
        return cfg.nBits;
    }

    public int popcount() {
        int c = 0;
        for (long w : words) c += Long.bitCount(w);
        return c;
    }

    // Estima Jaccard. Los conjuntos vacios no se estiman: quien llama debe usar el respaldo exacto.
    public static Estimate estimate(OddSketch s, OddSketch t) {
        if (s == null || t == null) {
            throw new IllegalArgumentException("Sketches nulos");
        }
        if (!s.cfg.sameAs(t.cfg)) {
            throw new IllegalArgumentException("Los sketches deben compartir la misma configuracion");
        }
        if (s.empty || t.empty) {
            throw new IllegalArgumentException("Conjunto vacio: usar respaldo exacto");
        }
        int z = 0;
        for (int i = 0; i < s.words.length; i++) {
            z += Long.bitCount(s.words[i] ^ t.words[i]);
        }
        double n = s.cfg.nBits;
        double fill = z / n;
        if (fill >= s.cfg.maxFill) {
            return new Estimate(z, fill, true, Double.NaN, Double.NaN);
        }
        double delta = -(n / 2.0) * Math.log(1.0 - 2.0 * z / n);
        double jac = 1.0 - delta / (2.0 * s.cfg.k);
        return new Estimate(z, fill, false, delta, jac);
    }
}
