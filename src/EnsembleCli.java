import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

// Flujo integrado: valida entradas, selecciona por diversidad (exacta y con Odd Sketch),
// Codigos de salida: 0 correcto, 2 entrada invalida o ilegible, 1 error interno.
public class EnsembleCli {

    static final String[] MODELS = {"M1", "M2", "M3"};
    static final String[] SPLITS_EVAL = {"validation", "test"};
    static final double MARGEN = 0.25; // regimen calibrado provisional del sketch (ver experiments/protocol.md)

    static class Examples {
        final Map<Integer, String> splitById = new TreeMap<>();
        final Map<Integer, Integer> labels = new TreeMap<>(); // solo train y validation
    }

    public static void main(String[] args) {
        String in = null, out = null;
        int k = 16, bits = 128;
        long seed = 42;
        double maxfill = 0.45;
        try {
            for (int i = 0; i < args.length; i += 2) {
                if (i + 1 >= args.length) throw new IllegalArgumentException("Falta valor para " + args[i]);
                switch (args[i]) {
                    case "--input": in = args[i + 1]; break;
                    case "--output": out = args[i + 1]; break;
                    case "--k": k = Integer.parseInt(args[i + 1]); break;
                    case "--bits": bits = Integer.parseInt(args[i + 1]); break;
                    case "--seed": seed = Long.parseLong(args[i + 1]); break;
                    case "--maxfill": maxfill = Double.parseDouble(args[i + 1]); break;
                    default: throw new IllegalArgumentException("Argumento desconocido: " + args[i]);
                }
            }
            if (in == null || out == null) throw new IllegalArgumentException("Uso: --input <dir> --output <dir>");
            System.exit(run(in, out, new OddSketch.Config(k, bits, seed, maxfill)));
        } catch (IllegalArgumentException e) {
            System.err.println("ERROR: " + e.getMessage());
            System.exit(2);
        }
    }

    public static int run(String inDir, String outDir, OddSketch.Config cfg) {
        try {
            execute(Path.of(inDir), Path.of(outDir), cfg);
            return 0;
        } catch (IllegalArgumentException | IOException e) {
            System.err.println("ERROR: " + e.getMessage());
            return 2;
        } catch (RuntimeException e) {
            System.err.println("ERROR INTERNO: " + e);
            return 1;
        }
    }

    // ---------- lectura y validacion de CSV ----------

    private static List<String> readLines(Path p, String header) throws IOException {
        if (!Files.isRegularFile(p)) throw new IOException("No se puede leer " + p);
        List<String> raw = Files.readAllLines(p, StandardCharsets.UTF_8);
        List<String> lines = new ArrayList<>();
        for (String s : raw) if (!s.isBlank()) lines.add(s.replace("\uFEFF", "").trim());
        if (lines.isEmpty() || !lines.get(0).equals(header)) {
            throw new IllegalArgumentException(p.getFileName() + ": cabecera invalida, se esperaba " + header);
        }
        return lines;
    }

    // Fase 1: NO interpreta la etiqueta y de las filas de test
    static Examples readExamples(Path p) throws IOException {
        List<String> lines = readLines(p, "id,x1,x2,x3,y,split");
        Examples ex = new Examples();
        for (int r = 1; r < lines.size(); r++) {
            String[] f = lines.get(r).split(",", -1);
            if (f.length != 6) throw new IllegalArgumentException("examples.csv fila " + (r + 1) + ": se esperan 6 campos");
            int id = Integer.parseInt(f[0]);
            if (id <= 0) throw new IllegalArgumentException("examples.csv fila " + (r + 1) + ": id no positivo");
            if (ex.splitById.containsKey(id)) throw new IllegalArgumentException("examples.csv: id duplicado " + id);
            for (int c = 1; c <= 3; c++) {
                if (!Double.isFinite(Double.parseDouble(f[c]))) {
                    throw new IllegalArgumentException("examples.csv fila " + (r + 1) + ": valor no finito");
                }
            }
            String sp = f[5];
            if (!sp.equals("train") && !sp.equals("validation") && !sp.equals("test")) {
                throw new IllegalArgumentException("examples.csv fila " + (r + 1) + ": split invalido " + sp);
            }
            ex.splitById.put(id, sp);
            if (!sp.equals("test")) ex.labels.put(id, parseBinary(f[4], "y", r + 1));
        }
        return ex;
    }

    // Fase 2: solo despues de publicar la huella
    static Map<Integer, Integer> readTestLabels(Path p) throws IOException {
        List<String> lines = readLines(p, "id,x1,x2,x3,y,split");
        Map<Integer, Integer> t = new TreeMap<>();
        for (int r = 1; r < lines.size(); r++) {
            String[] f = lines.get(r).split(",", -1);
            if (f[5].equals("test")) t.put(Integer.parseInt(f[0]), parseBinary(f[4], "y", r + 1));
        }
        return t;
    }

    private static int parseBinary(String s, String campo, int fila) {
        if (!s.equals("0") && !s.equals("1")) {
            throw new IllegalArgumentException("Fila " + fila + ": " + campo + " debe ser 0 o 1");
        }
        return Integer.parseInt(s);
    }

    // Cada grupo debe pertenecer a una sola particion (contrato 5.2)
    static void checkGroups(Path p, Examples ex) throws IOException {
        if (!Files.isRegularFile(p)) return;
        List<String> lines = readLines(p, "id,group_id");
        Map<String, String> splitOfGroup = new TreeMap<>();
        for (int r = 1; r < lines.size(); r++) {
            String[] f = lines.get(r).split(",", -1);
            if (f.length != 2 || f[1].isBlank()) throw new IllegalArgumentException("groups.csv fila " + (r + 1) + " invalida");
            String sp = ex.splitById.get(Integer.parseInt(f[0]));
            if (sp == null) throw new IllegalArgumentException("groups.csv: id inexistente " + f[0]);
            String prev = splitOfGroup.putIfAbsent(f[1], sp);
            if (prev != null && !prev.equals(sp)) {
                throw new IllegalArgumentException("El grupo " + f[1] + " mezcla particiones " + prev + " y " + sp);
            }
        }
    }

    static Map<String, Map<Integer, Integer>> readPredictions(Path p, Examples ex) throws IOException {
        if (!Files.isRegularFile(p)) throw new IOException("No se puede leer " + p);
        List<String> raw = Files.readAllLines(p, StandardCharsets.UTF_8);
        String h = raw.isEmpty() ? "" : raw.get(0).replace("\uFEFF", "").trim();
        if (!h.equals("id,split,modelo,predicci\u00f3n") && !h.equals("id,split,modelo,prediccion")) {
            throw new IllegalArgumentException("predictions.csv: cabecera invalida");
        }
        Map<String, Map<Integer, Integer>> preds = new TreeMap<>();
        for (String m : MODELS) preds.put(m, new TreeMap<>());
        for (int r = 1; r < raw.size(); r++) {
            if (raw.get(r).isBlank()) continue;
            String[] f = raw.get(r).trim().split(",", -1);
            if (f.length != 4) throw new IllegalArgumentException("predictions.csv fila " + (r + 1) + ": se esperan 4 campos");
            int id = Integer.parseInt(f[0]);
            String sp = ex.splitById.get(id);
            if (sp == null) throw new IllegalArgumentException("predictions.csv: id inexistente " + id);
            if (!sp.equals(f[1])) throw new IllegalArgumentException("predictions.csv: el id " + id + " cambia de particion");
            Map<Integer, Integer> pm = preds.get(f[2]);
            if (pm == null) throw new IllegalArgumentException("predictions.csv: modelo desconocido " + f[2]);
            if (pm.put(id, parseBinary(f[3], "prediccion", r + 1)) != null) {
                throw new IllegalArgumentException("predictions.csv: prediccion duplicada (" + id + "," + f[2] + ")");
            }
        }
        for (Map.Entry<Integer, String> en : ex.splitById.entrySet()) {
            if (en.getValue().equals("train")) continue;
            for (String m : MODELS) {
                if (!preds.get(m).containsKey(en.getKey())) {
                    throw new IllegalArgumentException("Falta la prediccion de " + m + " para el id " + en.getKey());
                }
            }
        }
        return preds;
    }

    // ---------- flujo ----------

    private static int[] idsOf(Examples ex, String split) {
        List<Integer> l = new ArrayList<>();
        for (Map.Entry<Integer, String> en : ex.splitById.entrySet()) if (en.getValue().equals(split)) l.add(en.getKey());
        int[] a = new int[l.size()];
        for (int i = 0; i < a.length; i++) a[i] = l.get(i);
        return a;
    }

    private static int[][] predsFor(Map<String, Map<Integer, Integer>> preds, int[] ids) {
        int[][] out = new int[MODELS.length][ids.length];
        for (int m = 0; m < MODELS.length; m++) {
            for (int i = 0; i < ids.length; i++) out[m][i] = preds.get(MODELS[m]).get(ids[i]);
        }
        return out;
    }

    private static String f6(double v) {
        return String.format(Locale.ROOT, "%.6f", v);
    }

    private static String contractSpec(OddSketch.Config cfg, Path in, Examples ex) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("k=2;tie=class0;edge=div>=0.5;f1=macro01,den0=0;order=div_desc,f1_desc,pair_asc;");
        sb.append("sketch=").append(cfg).append(",margen=").append(MARGEN).append(";");
        sb.append("fallback=exact(vacio,saturado,fuera_regimen);");
        Path th = in.resolve("thresholds.csv");
        if (Files.isRegularFile(th)) {
            sb.append("thresholds=");
            for (String s : Files.readAllLines(th, StandardCharsets.UTF_8)) if (!s.isBlank()) sb.append(s.trim()).append('/');
            sb.append(";");
        }
        StringBuilder part = new StringBuilder();
        for (Map.Entry<Integer, String> en : ex.splitById.entrySet()) part.append(en.getKey()).append(':').append(en.getValue()).append('\n');
        sb.append("partition=").append(EnsembleRun.sha256Hex(part.toString()));
        return sb.toString();
    }

    static void execute(Path in, Path out, OddSketch.Config cfg) throws IOException {
        Examples ex = readExamples(in.resolve("examples.csv"));
        checkGroups(in.resolve("groups.csv"), ex);
        Map<String, Map<Integer, Integer>> preds = readPredictions(in.resolve("predictions.csv"), ex);

        int[] valIds = idsOf(ex, "validation");
        int[] testIds = idsOf(ex, "test");
        if (valIds.length == 0 || testIds.length == 0) throw new IllegalArgumentException("Validacion y test no pueden ser vacios");

        // Instantanea de validacion (A la entrega; B la verifica antes de seleccionar)
        Map<Integer, Integer> labelsVal = new TreeMap<>();
        Set<Integer> valSet = new TreeSet<>();
        for (int id : valIds) { labelsVal.put(id, ex.labels.get(id)); valSet.add(id); }
        Map<String, Map<Integer, Integer>> predsVal = new TreeMap<>();
        Map<String, Set<Integer>> errsVal = new TreeMap<>();
        for (String m : MODELS) {
            Map<Integer, Integer> pm = new TreeMap<>();
            Set<Integer> es = new TreeSet<>();
            for (int id : valIds) {
                int pv = preds.get(m).get(id);
                pm.put(id, pv);
                if (pv != labelsVal.get(id)) es.add(id);
            }
            predsVal.put(m, pm);
            errsVal.put(m, es);
        }
        ValidationSnapshot snap = ValidationSnapshot.of(labelsVal, predsVal, errsVal, valSet);

        int[] yVal = new int[valIds.length];
        for (int i = 0; i < valIds.length; i++) yVal[i] = snap.labelsById.get(valIds[i]);
        int[][] valPreds = predsFor(preds, valIds);
        int[][] errArr = new int[MODELS.length][];
        for (int m = 0; m < MODELS.length; m++) {
            Set<Integer> s = snap.errorsByModel.get(MODELS[m]);
            errArr[m] = new int[s.size()];
            int p = 0;
            for (int id : s) errArr[m][p++] = id;
        }

        // Grafo de diversidad (informativo) con componentes
        ErrorGraph.AdjacencyListGraph g = new ErrorGraph.AdjacencyListGraph(MODELS, errArr);
        StringBuilder gs = new StringBuilder();
        for (String[] comp : ErrorGraph.groupModels(g)) gs.append(java.util.Arrays.toString(comp)).append(' ');
        System.out.println("[grafo] componentes de diversidad: " + gs.toString().trim());

        // Candidatos: tres pares, macro-F1 del voto uniforme del par en validacion
        JaccardComparator.Resultado cmp = JaccardComparator.compare(MODELS, errArr, cfg, MARGEN);
        String[] pairIds = new String[cmp.pares.length];
        double[] divExact = new double[pairIds.length], divSketch = new double[pairIds.length], f1 = new double[pairIds.length];
        for (int i = 0; i < pairIds.length; i++) {
            JaccardComparator.Par par = cmp.pares[i];
            pairIds[i] = par.id;
            divExact[i] = par.diversidadExacta();
            divSketch[i] = par.diversidadFinal();
            String[] pm = Selection.pairModels(par.id);
            f1[i] = EnsembleRun.macroF1(yVal, Selection.vote(valPreds, MODELS, pm, new double[]{0.5, 0.5}), 2);
        }
        String[] rankExact = JaccardComparator.rankPairs(pairIds, divExact, f1);
        String[] rankSketch = JaccardComparator.rankPairs(pairIds, divSketch, f1);

        Files.createDirectories(out.resolve("exact"));
        Files.createDirectories(out.resolve("sketch"));
        writeRanking(out.resolve("exact").resolve("ranking.csv"), rankExact);
        writeRanking(out.resolve("sketch").resolve("ranking.csv"), rankSketch);
        StringBuilder est = new StringBuilder("par,jaccard_exacto,estimado_original,valor_final,respaldo,motivo,fill\n");
        for (JaccardComparator.Par par : cmp.pares) {
            est.append(par.id).append(',').append(f6(par.exacto)).append(',')
               .append(Double.isNaN(par.estimadoOriginal) ? "" : f6(par.estimadoOriginal)).append(',')
               .append(f6(par.valorFinal)).append(',').append(par.usoRespaldo()).append(',').append(par.motivo).append(',')
               .append(Double.isNaN(par.fill) ? "" : f6(par.fill)).append('\n');
        }
        write(out.resolve("sketch").resolve("estimates.csv"), est.toString());
        System.out.println("[ranking] exacto=" + rankExact[0] + " sketch=" + rankSketch[0]
                + " respaldos=" + cmp.respaldos + " saturaciones=" + cmp.saturaciones);

        // Congelamiento: la huella se escribe antes de leer las etiquetas de test
        String spec = contractSpec(cfg, in, ex);
        EnsembleRun.FrozenSelection frozenExact = freeze(rankExact[0], spec);
        EnsembleRun.FrozenSelection frozenSketch = freeze(rankSketch[0], spec);
        write(out.resolve("exact").resolve("selection.txt"), frozenExact.canonicalSpec + "\n");
        write(out.resolve("exact").resolve("selection.sha256"), frozenExact.sha256 + "\n");
        write(out.resolve("sketch").resolve("selection.txt"), frozenSketch.canonicalSpec + "\n");
        write(out.resolve("sketch").resolve("selection.sha256"), frozenSketch.sha256 + "\n");
        System.out.println("[huella] exact=" + frozenExact.sha256);
        System.out.println("[huella] sketch=" + frozenSketch.sha256);

        // Evaluacion: ahora si se leen las etiquetas de test
        Map<Integer, Integer> testLabels = readTestLabels(in.resolve("examples.csv"));
        int[] yTest = new int[testIds.length];
        for (int i = 0; i < testIds.length; i++) yTest[i] = testLabels.get(testIds[i]);
        int[][] testPreds = predsFor(preds, testIds);

        String[] ensembleNames = {"UNIFORM", "DIVERSITY_EXACT", "DIVERSITY_SKETCH"};
        String[][] chosen = {MODELS, frozenExact.selectedModels, frozenSketch.selectedModels};
        double[][] weights = {{1.0 / 3, 1.0 / 3, 1.0 / 3}, frozenExact.weights, frozenSketch.weights};

        StringBuilder pr = new StringBuilder("id,split,modelo,predicci\u00f3n\n");
        StringBuilder ev = new StringBuilder("modelo,split,macro_f1,tp,tn,fp,fn\n");
        int[][][] predsBySplit = {valPreds, testPreds};
        int[][] idsBySplit = {valIds, testIds};
        int[][] yBySplit = {yVal, yTest};
        for (int m = 0; m < MODELS.length; m++) {
            for (int s = 0; s < 2; s++) appendEval(ev, MODELS[m], SPLITS_EVAL[s], yBySplit[s], predsBySplit[s][m]);
        }
        for (int e = 0; e < ensembleNames.length; e++) {
            for (int s = 0; s < 2; s++) {
                int[] p = Selection.vote(predsBySplit[s], MODELS, chosen[e], weights[e]);
                for (int i = 0; i < p.length; i++) {
                    pr.append(idsBySplit[s][i]).append(',').append(SPLITS_EVAL[s]).append(',')
                      .append(ensembleNames[e]).append(',').append(p[i]).append('\n');
                }
                appendEval(ev, ensembleNames[e], SPLITS_EVAL[s], yBySplit[s], p);
            }
        }
        // Verificacion cruzada con el evaluador del flujo congelado
        double check = EnsembleRun.evaluateFrozenOnTest(frozenExact, MODELS, testPreds, yTest, 2);
        double direct = EnsembleRun.macroF1(yTest, Selection.vote(testPreds, MODELS, frozenExact.selectedModels, frozenExact.weights), 2);
        if (Math.abs(check - direct) > 1e-12) throw new IllegalStateException("Evaluacion congelada inconsistente");

        write(out.resolve("predictions.csv"), pr.toString());
        write(out.resolve("eval.csv"), ev.toString());
        System.out.println("[eval] macro-F1 test exacto=" + f6(check));
    }

    private static EnsembleRun.FrozenSelection freeze(String pairId, String spec) {
        String[] pm = Selection.pairModels(pairId);
        return EnsembleRun.freezeSelection(pm, new double[]{0.5, 0.5}, "macroF1", spec);
    }

    private static void appendEval(StringBuilder ev, String model, String split, int[] y, int[] p) {
        int[] c = Selection.confusion(y, p);
        ev.append(model).append(',').append(split).append(',').append(f6(EnsembleRun.macroF1(y, p, 2))).append(',')
          .append(c[0]).append(',').append(c[1]).append(',').append(c[2]).append(',').append(c[3]).append('\n');
    }

    private static void writeRanking(Path p, String[] order) throws IOException {
        StringBuilder sb = new StringBuilder("candidatos,pesos\n");
        for (String id : order) sb.append(id).append(",0.5;0.5\n");
        write(p, sb.toString());
    }

    private static void write(Path p, String content) throws IOException {
        Files.write(p, content.getBytes(StandardCharsets.UTF_8));
    }
}