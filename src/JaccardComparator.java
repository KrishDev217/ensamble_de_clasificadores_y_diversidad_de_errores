import java.util.Arrays;

// Compara Jaccard exacto frente a Odd Sketches sobre los conjuntos de errores de validacion.
// Conserva por separado la estimacion original y el valor posterior al respaldo exacto (contrato 12.5).
public class JaccardComparator {

    public enum Motivo { NINGUNO, VACIO, SATURADO, FUERA_REGIMEN }

    public static class Par {
        public final String id;
        public final double exacto;
        public final double estimadoOriginal; // NaN si no hubo estimacion utilizable (vacio o saturado)
        public final double valorFinal;       // estimacion recortada a [0,1] o, si hubo respaldo, el exacto
        public final Motivo motivo;
        public final double fill;             // fraccion de bits activos del XOR (NaN si no se calculo)

        Par(String id, double exacto, double estimadoOriginal, double valorFinal, Motivo motivo, double fill) {
            this.id = id;
            this.exacto = exacto;
            this.estimadoOriginal = estimadoOriginal;
            this.valorFinal = valorFinal;
            this.motivo = motivo;
            this.fill = fill;
        }

        public boolean usoRespaldo() {
            return motivo != Motivo.NINGUNO;
        }

        public double diversidadExacta() {
            return 1.0 - exacto;
        }

        public double diversidadFinal() {
            return 1.0 - valorFinal;
        }
    }

    public static class Resultado {
        public Par[] pares;
        public double maeFinal, maxFinal;         // sobre todos los pares, tras el respaldo
        public double maeOriginal, maxOriginal;   // solo pares con estimacion original utilizable
        public int nEstimados, saturaciones, respaldos;
        public long opsExactas;                   // pasos de mezcla de las intersecciones exactas
        public long opsSketch;                    // evaluaciones de hash + palabras XOR
        public int espacioSketchBits;             // bits por modelo
        public int espacioExactoIds;              // ids guardados por el metodo exacto (suma de |E|)
    }

    // Copia ordenada y sin duplicados
    static int[] normalize(int[] raw) {
        int[] c = Arrays.copyOf(raw, raw.length);
        Arrays.sort(c);
        int m = 0;
        for (int i = 0; i < c.length; i++) {
            if (i == 0 || c[i] != c[i - 1]) c[m++] = c[i];
        }
        return Arrays.copyOf(c, m);
    }

    // Jaccard exacto sobre arreglos ordenados; ops[0] acumula los pasos de la mezcla.
    // Ambos vacios -> 1; uno vacio -> 0 (contrato 9).
    public static double exactJaccard(int[] a, int[] b, long[] ops) {
        int i = 0, j = 0, inter = 0;
        long steps = 0;
        while (i < a.length && j < b.length) {
            steps++;
            if (a[i] == b[j]) {
                inter++;
                i++;
                j++;
            } else if (a[i] < b[j]) {
                i++;
            } else {
                j++;
            }
        }
        if (ops != null) ops[0] += steps;
        int union = a.length + b.length - inter;
        return union == 0 ? 1.0 : (double) inter / (double) union;
    }

    private static double clamp01(double v) {
        return Math.max(0.0, Math.min(1.0, v));
    }

    // margen: tolerancia del regimen calibrado; una estimacion fuera de [-margen, 1+margen] usa respaldo
    public static Resultado compare(String[] names, int[][] errors, OddSketch.Config cfg, double margen) {
        if (names == null || errors == null || names.length != errors.length || cfg == null || margen < 0) {
            throw new IllegalArgumentException("Entradas invalidas para el comparador");
        }
        int n = names.length;
        Integer[] order = new Integer[n];
        for (int i = 0; i < n; i++) order[i] = i;
        Arrays.sort(order, (x, y) -> names[x].compareTo(names[y]));

        String[] nm = new String[n];
        int[][] sets = new int[n][];
        OddSketch[] sk = new OddSketch[n];
        Resultado res = new Resultado();
        for (int i = 0; i < n; i++) {
            nm[i] = names[order[i]];
            sets[i] = normalize(errors[order[i]]);
            sk[i] = OddSketch.build(sets[i], cfg);
            res.opsSketch += sk[i].hashEvaluations;
            res.espacioExactoIds += sets[i].length;
        }
        res.espacioSketchBits = cfg.nBits;

        Par[] pares = new Par[n * (n - 1) / 2];
        long[] ops = new long[1];
        int p = 0;
        double sumFinal = 0, sumOrig = 0;
        res.maxFinal = 0;
        res.maxOriginal = 0;
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                String id = nm[i] + ";" + nm[j];
                double ex = exactJaccard(sets[i], sets[j], ops);
                Par par;
                if (sets[i].length == 0 || sets[j].length == 0) {
                    par = new Par(id, ex, Double.NaN, ex, Motivo.VACIO, Double.NaN);
                } else {
                    OddSketch.Estimate e = OddSketch.estimate(sk[i], sk[j]);
                    res.opsSketch += cfg.nBits / 64;
                    if (e.saturated) {
                        par = new Par(id, ex, Double.NaN, ex, Motivo.SATURADO, e.fill);
                        res.saturaciones++;
                    } else if (e.jaccardRaw < -margen || e.jaccardRaw > 1.0 + margen) {
                        par = new Par(id, ex, e.jaccardRaw, ex, Motivo.FUERA_REGIMEN, e.fill);
                    } else {
                        par = new Par(id, ex, e.jaccardRaw, clamp01(e.jaccardRaw), Motivo.NINGUNO, e.fill);
                    }
                }
                if (par.usoRespaldo()) res.respaldos++;
                if (!Double.isNaN(par.estimadoOriginal)) {
                    double err = Math.abs(clamp01(par.estimadoOriginal) - par.exacto);
                    sumOrig += err;
                    res.maxOriginal = Math.max(res.maxOriginal, err);
                    res.nEstimados++;
                }
                double errF = Math.abs(par.valorFinal - par.exacto);
                sumFinal += errF;
                res.maxFinal = Math.max(res.maxFinal, errF);
                pares[p++] = par;
            }
        }
        res.opsExactas = ops[0];
        res.pares = pares;
        res.maeFinal = pares.length == 0 ? 0.0 : sumFinal / pares.length;
        res.maeOriginal = res.nEstimados == 0 ? Double.NaN : sumOrig / res.nEstimados;
        return res;
    }

    // Ranking de pares con el heap de ModelAgenda y el comparador total del contrato 8.3
    public static String[] rankPairs(String[] ids, double[] diversity, double[] f1) {
        ModelAgenda.Candidate[] cands = new ModelAgenda.Candidate[ids.length];
        for (int i = 0; i < ids.length; i++) {
            cands[i] = new ModelAgenda.Candidate(ids[i], diversity[i], f1[i]);
        }
        ModelAgenda.BinaryHeap heap = new ModelAgenda.BinaryHeap(cands);
        String[] order = new String[ids.length];
        for (int i = 0; i < ids.length; i++) {
            order[i] = ModelAgenda.takeCandidate(heap).pairId;
        }
        return order;
    }

    // Cantidad de posiciones donde los dos rankings difieren
    public static int cambiosRanking(String[] r1, String[] r2) {
        if (r1.length != r2.length) {
            throw new IllegalArgumentException("Rankings de longitud distinta");
        }
        int c = 0;
        for (int i = 0; i < r1.length; i++) {
            if (!r1[i].equals(r2[i])) c++;
        }
        return c;
    }
}
