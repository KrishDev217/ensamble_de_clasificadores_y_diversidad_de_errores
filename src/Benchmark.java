import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.stream.Stream;
import data.SyntheticDataGenerator;

// Campana de experimentos. Perfiles: principal (uniforme vs diversidad exacta) y cs166 (Jaccard exacto vs
// Odd Sketch). Solo conteos de operaciones y metricas del dominio: no se mide tiempo de reloj.
// Uso: java Benchmark --profile principal|cs166 --seeds data/seeds.csv --output results/x.csv
public class Benchmark {

    static final int[] SIZES = {180, 540, 1620};
    static final String[] REGIMES = {"normal", "estructurado", "adversarial"};
    static final String PLATFORM = System.getProperty("java.version") + "/" + System.getProperty("os.name");

    // Datos de una corrida: predicciones de validacion y test de M1..M3
    static class Trial {
        int[] valIds, yVal, yTest;
        int[][] valPreds, testPreds, errors;
    }

    private static SyntheticDataGenerator.Regime parseRegime(String regime) {
        String norm = regime == null ? "" : regime.trim().toLowerCase(Locale.ROOT);
        return switch (norm) {
            case "normal" -> SyntheticDataGenerator.Regime.NORMAL;
            case "estructurado" -> SyntheticDataGenerator.Regime.ESTRUCTURADO;
            case "adversarial" -> SyntheticDataGenerator.Regime.ADVERSARIAL;
            default -> throw new IllegalArgumentException("Regimen desconocido: " + regime);
        };
    }

    private static void deleteQuietly(Path dir) {
        if (dir == null || !Files.exists(dir)) return;
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                }
            });
        } catch (IOException ignored) {
        }
    }

    static Trial prepare(int n, String regime, long seed) {
        Path tmpDir = null;
        try {
            tmpDir = Files.createTempDirectory("bench_synth_");
            SyntheticDataGenerator.generate(n, parseRegime(regime), seed, tmpDir);

            EnsembleCli.Examples ex = EnsembleCli.readExamples(tmpDir.resolve("examples.csv"));
            Map<Integer, Integer> testLabels = EnsembleCli.readTestLabels(tmpDir.resolve("examples.csv"));
            Map<String, Map<Integer, Integer>> preds = EnsembleCli.readPredictions(tmpDir.resolve("predictions.csv"), ex);

            List<Integer> v = new ArrayList<>(), t = new ArrayList<>();
            for (Map.Entry<Integer, String> en : ex.splitById.entrySet()) {
                if ("validation".equals(en.getValue())) v.add(en.getKey());
                else if ("test".equals(en.getValue())) t.add(en.getKey());
            }

            Trial tr = new Trial();
            tr.valIds = new int[v.size()];
            tr.yVal = new int[v.size()];
            tr.valPreds = new int[3][v.size()];
            tr.yTest = new int[t.size()];
            tr.testPreds = new int[3][t.size()];
            tr.errors = new int[3][];

            for (int i = 0; i < v.size(); i++) {
                int id = v.get(i);
                tr.valIds[i] = id;
                tr.yVal[i] = ex.labels.get(id);
            }
            for (int i = 0; i < t.size(); i++) {
                tr.yTest[i] = testLabels.get(t.get(i));
            }
            for (int m = 0; m < 3; m++) {
                Map<Integer, Integer> pm = preds.get(EnsembleCli.MODELS[m]);
                List<Integer> err = new ArrayList<>();
                for (int i = 0; i < v.size(); i++) {
                    int id = v.get(i);
                    int p = pm.get(id);
                    tr.valPreds[m][i] = p;
                    if (p != tr.yVal[i]) err.add(id);
                }
                tr.errors[m] = new int[err.size()];
                for (int i = 0; i < err.size(); i++) tr.errors[m][i] = err.get(i);
                for (int i = 0; i < t.size(); i++) {
                    tr.testPreds[m][i] = pm.get(t.get(i));
                }
            }
            return tr;
        } catch (IOException e) {
            throw new IllegalStateException("Error preparando datos sinteticos para benchmark", e);
        } finally {
            deleteQuietly(tmpDir);
        }
    }

    static String f(double v) {
        return Double.isNaN(v) ? "" : String.format(Locale.ROOT, "%.6f", v);
    }

    static double pairF1(Trial tr, String pairId) {
        String[] pm = Selection.pairModels(pairId);
        return EnsembleRun.macroF1(tr.yVal, Selection.vote(tr.valPreds, EnsembleCli.MODELS, pm, new double[]{0.5, 0.5}), 2);
    }

    static double testF1(Trial tr, String pairId) {
        String[] pm = Selection.pairModels(pairId);
        return EnsembleRun.macroF1(tr.yTest, Selection.vote(tr.testPreds, EnsembleCli.MODELS, pm, new double[]{0.5, 0.5}), 2);
    }

    static long[] readSeeds(Path p) throws IOException {
        List<String> lines = Files.readAllLines(p, StandardCharsets.UTF_8);
        List<Long> s = new ArrayList<>();
        if (lines.isEmpty() || !lines.get(0).trim().equals("seed")) throw new IllegalArgumentException("seeds.csv debe iniciar con la cabecera seed");
        for (int i = 1; i < lines.size(); i++) if (!lines.get(i).isBlank()) s.add(Long.parseLong(lines.get(i).trim()));
        if (s.isEmpty()) throw new IllegalArgumentException("seeds.csv sin semillas");
        long[] a = new long[s.size()];
        for (int i = 0; i < a.length; i++) a[i] = s.get(i);
        return a;
    }

    static void principal(long[] seeds, StringBuilder o) {
        o.append("perfil,tamano,regimen,semilla,variante,macro_f1_val,macro_f1_test,tp,tn,fp,fn,par,ops_exactas,unidad_ops,plataforma\n");
        for (int n : SIZES) {
            for (String r : REGIMES) {
                for (long seed : seeds) {
                    Trial tr = prepare(n, r, seed);
                    JaccardComparator.Resultado cmp = JaccardComparator.compare(EnsembleCli.MODELS, tr.errors,
                            new OddSketch.Config(16, 128, seed, 0.45), EnsembleCli.MARGEN);
                    String[] ids = new String[cmp.pares.length];
                    double[] div = new double[ids.length], f1 = new double[ids.length];
                    for (int i = 0; i < ids.length; i++) {
                        ids[i] = cmp.pares[i].id;
                        div[i] = cmp.pares[i].diversidadExacta();
                        f1[i] = pairF1(tr, ids[i]);
                    }
                    String top = JaccardComparator.rankPairs(ids, div, f1)[0];
                    // Voto uniforme de M1..M3
                    double[] w3 = {1.0 / 3, 1.0 / 3, 1.0 / 3};
                    int[] pu = Selection.vote(tr.testPreds, EnsembleCli.MODELS, EnsembleCli.MODELS, w3);
                    int[] puv = Selection.vote(tr.valPreds, EnsembleCli.MODELS, EnsembleCli.MODELS, w3);
                    row(o, n, r, seed, "UNIFORM", EnsembleRun.macroF1(tr.yVal, puv, 2), tr.yTest, pu, "M1;M2;M3", 0);
                    String[] pm = Selection.pairModels(top);
                    int[] pd = Selection.vote(tr.testPreds, EnsembleCli.MODELS, pm, new double[]{0.5, 0.5});
                    row(o, n, r, seed, "DIVERSITY_EXACT", pairF1(tr, top), tr.yTest, pd, top, cmp.opsExactas);
                    // Mejor modelo individual por validacion (solo referencia descriptiva)
                    int best = 0;
                    double bf = -1;
                    for (int m = 0; m < 3; m++) {
                        double v = EnsembleRun.macroF1(tr.yVal, tr.valPreds[m], 2);
                        if (v > bf + 1e-12) { bf = v; best = m; }
                    }
                    row(o, n, r, seed, "BEST_SINGLE", bf, tr.yTest, tr.testPreds[best], "M" + (best + 1), 0);
                }
            }
        }
    }

    static void row(StringBuilder o, int n, String r, long seed, String variant, double f1v, int[] y, int[] p, String par, long ops) {
        int[] c = Selection.confusion(y, p);
        o.append("principal,").append(n).append(',').append(r).append(',').append(seed).append(',').append(variant).append(',')
         .append(f(f1v)).append(',').append(f(EnsembleRun.macroF1(y, p, 2))).append(',')
         .append(c[0]).append(',').append(c[1]).append(',').append(c[2]).append(',').append(c[3]).append(',')
         .append(par).append(',').append(ops).append(",pasos_de_mezcla,").append(PLATFORM).append('\n');
    }

    // Escenarios del contrato 12.6 y control cruzado de presupuestos de bits
    static final Object[][] SCEN = {
        {"C1", 540, "normal", 16, 128}, {"C2", 1620, "adversarial", 64, 512},
        {"C1_ctrl512", 540, "normal", 64, 512}, {"C2_ctrl128", 1620, "adversarial", 16, 128}
    };

    static void cs166(long[] seeds, StringBuilder o) {
        o.append("perfil,escenario,tamano,regimen,bits,k,semilla,mae_final,max_final,mae_original,max_original,n_estimados,")
         .append("saturaciones,respaldos,par_exacto,par_sketch,cambio_par,cambios_ranking,ops_exactas,ops_sketch,")
         .append("espacio_sketch_bits,espacio_exacto_ids,macro_f1_test_exacto,macro_f1_test_sketch,plataforma\n");
        for (Object[] sc : SCEN) {
            for (long seed : seeds) {
                int n = (Integer) sc[1];
                Trial tr = prepare(n, (String) sc[2], seed);
                OddSketch.Config cfg = new OddSketch.Config((Integer) sc[3], (Integer) sc[4], seed, 0.45);
                JaccardComparator.Resultado c = JaccardComparator.compare(EnsembleCli.MODELS, tr.errors, cfg, EnsembleCli.MARGEN);
                String[] ids = new String[c.pares.length];
                double[] dE = new double[ids.length], dS = new double[ids.length], f1 = new double[ids.length];
                for (int i = 0; i < ids.length; i++) {
                    ids[i] = c.pares[i].id;
                    dE[i] = c.pares[i].diversidadExacta();
                    dS[i] = c.pares[i].diversidadFinal();
                    f1[i] = pairF1(tr, ids[i]);
                }
                String[] rE = JaccardComparator.rankPairs(ids, dE, f1);
                String[] rS = JaccardComparator.rankPairs(ids, dS, f1);
                o.append("cs166,").append(sc[0]).append(',').append(n).append(',').append(sc[2]).append(',').append(sc[4]).append(',')
                 .append(sc[3]).append(',').append(seed).append(',').append(f(c.maeFinal)).append(',').append(f(c.maxFinal)).append(',')
                 .append(f(c.maeOriginal)).append(',').append(f(c.nEstimados == 0 ? Double.NaN : c.maxOriginal)).append(',')
                 .append(c.nEstimados).append(',').append(c.saturaciones).append(',').append(c.respaldos).append(',')
                 .append(rE[0]).append(',').append(rS[0]).append(',').append(!rE[0].equals(rS[0])).append(',')
                 .append(JaccardComparator.cambiosRanking(rE, rS)).append(',').append(c.opsExactas).append(',').append(c.opsSketch).append(',')
                 .append(c.espacioSketchBits).append(',').append(c.espacioExactoIds).append(',')
                 .append(f(testF1(tr, rE[0]))).append(',').append(f(testF1(tr, rS[0]))).append(',').append(PLATFORM).append('\n');
            }
        }
        // Regimenes de solapamiento conocido (similitud baja, intermedia y alta) sobre conjuntos sinteticos
        double[] targets = {0.1, 0.5, 0.9};
        int[][] budgets = {{16, 128}, {64, 512}};
        for (double jt : targets) {
            for (int[] b : budgets) {
                for (long seed : seeds) {
                    int m = 60;
                    int inter = (int) Math.round(2.0 * m * jt / (1.0 + jt));
                    Random rnd = new Random(seed);
                    int[] pool = new int[2 * m - inter];
                    for (int i = 0; i < pool.length; i++) pool[i] = 1000 + i;
                    for (int i = pool.length - 1; i > 0; i--) {
                        int j = rnd.nextInt(i + 1);
                        int t = pool[i]; pool[i] = pool[j]; pool[j] = t;
                    }
                    int[] a = java.util.Arrays.copyOfRange(pool, 0, m);
                    int[] bb = new int[m];
                    System.arraycopy(pool, 0, bb, 0, inter);
                    System.arraycopy(pool, m, bb, inter, m - inter);
                    OddSketch.Config cfg = new OddSketch.Config(b[0], b[1], seed, 0.45);
                    JaccardComparator.Resultado c = JaccardComparator.compare(new String[]{"A", "B"}, new int[][]{a, bb}, cfg, EnsembleCli.MARGEN);
                    o.append("cs166,OVERLAP_J").append(jt).append(",,,").append(b[1]).append(',').append(b[0]).append(',').append(seed).append(',')
                     .append(f(c.maeFinal)).append(',').append(f(c.maxFinal)).append(',').append(f(c.maeOriginal)).append(',')
                     .append(f(c.nEstimados == 0 ? Double.NaN : c.maxOriginal)).append(',').append(c.nEstimados).append(',')
                     .append(c.saturaciones).append(',').append(c.respaldos).append(",,,,,")
                     .append(c.opsExactas).append(',').append(c.opsSketch).append(',').append(c.espacioSketchBits).append(',')
                     .append(c.espacioExactoIds).append(",,").append(',').append(PLATFORM).append('\n');
                }
            }
        }
    }

    public static void main(String[] args) {
        String profile = null, seeds = null, output = null;
        try {
            for (int i = 0; i < args.length; i += 2) {
                if (i + 1 >= args.length) throw new IllegalArgumentException("Falta valor para " + args[i]);
                switch (args[i]) {
                    case "--profile": profile = args[i + 1]; break;
                    case "--seeds": seeds = args[i + 1]; break;
                    case "--output": output = args[i + 1]; break;
                    default: throw new IllegalArgumentException("Argumento desconocido: " + args[i]);
                }
            }
            if (profile == null || seeds == null || output == null) throw new IllegalArgumentException("Uso: --profile principal|cs166 --seeds <csv> --output <csv>");
            long[] s = readSeeds(Path.of(seeds));
            StringBuilder o = new StringBuilder();
            if (profile.equals("principal")) principal(s, o);
            else if (profile.equals("cs166")) cs166(s, o);
            else throw new IllegalArgumentException("Perfil desconocido: " + profile);
            Path out = Path.of(output);
            if (out.getParent() != null) Files.createDirectories(out.getParent());
            Files.write(out, o.toString().getBytes(StandardCharsets.UTF_8));
            System.out.println("Resultados escritos en " + output);
        } catch (IllegalArgumentException | IOException e) {
            System.err.println("ERROR: " + e.getMessage());
            System.exit(2);
        }
    }
}