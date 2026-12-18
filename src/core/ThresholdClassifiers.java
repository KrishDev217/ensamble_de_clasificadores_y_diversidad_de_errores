package core;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public class ThresholdClassifiers {

    // Clasificador individual basado en un umbral y sentido de comparación
    public static class Stump {
        public final String name;
        public final int featureIndex; // 1 -> x1, 2 -> x2, 3 -> x3
        public final double threshold;
        public final boolean greaterOrEqual; // true: x >= t => 1; false: x <= t => 1

        public Stump(String name, int featureIndex, double threshold, boolean greaterOrEqual) {
            this.name = name;
            this.featureIndex = featureIndex;
            this.threshold = threshold;
            this.greaterOrEqual = greaterOrEqual;
        }

        public int predict(ExampleLedger.Row r) {
            double val = (featureIndex == 1) ? r.x1 : (featureIndex == 2 ? r.x2 : r.x3);
            if (greaterOrEqual) return (val >= threshold) ? 1 : 0;
            else return (val <= threshold) ? 1 : 0;
        }

        @Override
        public String toString() {
            String op = greaterOrEqual ? ">=" : "<=";
            return String.format("%s: x%d %s %.4f => 1", name, featureIndex, op, threshold);
        }
    }

    // Instantánea profundamente inmutable para entregar de A hacia B (solo validation)
    public static final class ValidationSnapshot {
        public final Map<Integer, Integer> labelsById;
        public final Map<String, Map<Integer, Integer>> predictionsByModel;
        public final Map<String, Set<Integer>> errorsByModel;

        public ValidationSnapshot(
                Map<Integer, Integer> labels,
                Map<String, Map<Integer, Integer>> predictions,
                Map<String, Set<Integer>> errors) {

            // Copia defensiva inmutable nivel 1 (etiquetas)
            this.labelsById = Collections.unmodifiableMap(new LinkedHashMap<>(labels));

            // Copia defensiva inmutable nivel 2 (mapa de mapas de predicciones)
            Map<String, Map<Integer, Integer>> predCopy = new LinkedHashMap<>();
            for (Map.Entry<String, Map<Integer, Integer>> e : predictions.entrySet()) {
                predCopy.put(e.getKey(), Collections.unmodifiableMap(new LinkedHashMap<>(e.getValue())));
            }
            this.predictionsByModel = Collections.unmodifiableMap(predCopy);

            // Copia defensiva inmutable nivel 2 (mapa de conjuntos de errores)
            Map<String, Set<Integer>> errCopy = new LinkedHashMap<>();
            for (Map.Entry<String, Set<Integer>> e : errors.entrySet()) {
                errCopy.put(e.getKey(), Collections.unmodifiableSet(new LinkedHashSet<>(e.getValue())));
            }
            this.errorsByModel = Collections.unmodifiableMap(errCopy);
        }
    }

    // Calibra un clasificador exclusivamente con filas de train
    public static Stump trainStump(String name, int featureIndex, List<ExampleLedger.Row> trainRows) {
        TreeSet<Double> candidates = new TreeSet<>();
        for (ExampleLedger.Row r : trainRows) {
            double v = (featureIndex == 1) ? r.x1 : (featureIndex == 2 ? r.x2 : r.x3);
            candidates.add(v);
        }

        double bestThreshold = 0.0;
        boolean bestDir = true;
        int bestCorrect = -1;

        for (double t : candidates) {
            for (boolean dir : new boolean[]{true, false}) {
                Stump s = new Stump(name, featureIndex, t, dir);
                int correct = 0;
                for (ExampleLedger.Row r : trainRows) {
                    if (s.predict(r) == r.y) correct++;
                }
                // Desempate determinista: mayor acierto; luego '>='; luego menor umbral
                if (correct > bestCorrect) {
                    bestCorrect = correct;
                    bestThreshold = t;
                    bestDir = dir;
                }
            }
        }
        return new Stump(name, featureIndex, bestThreshold, bestDir);
    }

    // Carga un examples.csv en ExampleLedger
    public static ExampleLedger loadCsv(Path csvPath) throws IOException {
        ExampleLedger ledger = new ExampleLedger(64);
        try (BufferedReader br = Files.newBufferedReader(csvPath, StandardCharsets.UTF_8)) {
            String header = br.readLine(); // salta cabecera id,x1,x2,x3,y,split
            if (header == null) return ledger;
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;
                String[] p = line.split(",");
                int id = Integer.parseInt(p[0].trim());
                double x1 = Double.parseDouble(p[1].trim());
                double x2 = Double.parseDouble(p[2].trim());
                double x3 = Double.parseDouble(p[3].trim());
                int y = Integer.parseInt(p[4].trim());
                String split = p[5].trim();
                ledger.appendRow(new ExampleLedger.Row(id, x1, x2, x3, y, split));
            }
        }
        return ledger;
    }

    public static ValidationSnapshot buildValidationSnapshot(
            List<ExampleLedger.Row> valRows, List<Stump> models) {

        Map<Integer, Integer> labels = new LinkedHashMap<>();
        Map<String, Map<Integer, Integer>> preds = new LinkedHashMap<>();
        Map<String, Set<Integer>> errs = new LinkedHashMap<>();

        for (Stump m : models) {
            preds.put(m.name, new HashMap<>());
            errs.put(m.name, new LinkedHashSet<>());
        }

        for (ExampleLedger.Row r : valRows) {
            if (!r.split.equals("validation")) {
                throw new IllegalStateException("Fuga de datos: fila no es de validation: id=" + r.id);
            }
            labels.put(r.id, r.y);
            for (Stump m : models) {
                int pred = m.predict(r);
                preds.get(m.name).put(r.id, pred);
                if (pred != r.y) {
                    errs.get(m.name).add(r.id);
                }
            }
        }
        return new ValidationSnapshot(labels, preds, errs);
    }

    // Calibra M1-M3 solo con train y escribe predictions.csv (id,split,modelo,prediccion)
    // y thresholds.csv en el mismo directorio de examples.csv. Test no se usa para ajustar.
    public static void writePredictions(Path dir) throws IOException {
        ExampleLedger ledger = loadCsv(dir.resolve("examples.csv"));
        List<ExampleLedger.Row> train = new ArrayList<>();
        List<ExampleLedger.Row> all = new ArrayList<>();
        for (int i = 0; i < ledger.size(); i++) {
            ExampleLedger.Row r = ledger.get(i);
            all.add(r);
            if (r.split.equals("train")) train.add(r);
        }
        all.sort((a, b) -> Integer.compare(a.id, b.id));
        List<Stump> models = List.of(trainStump("M1", 1, train), trainStump("M2", 2, train), trainStump("M3", 3, train));
        StringBuilder pr = new StringBuilder("id,split,modelo,predicci\u00f3n\n");
        for (ExampleLedger.Row r : all) {
            for (Stump m : models) {
                pr.append(r.id).append(',').append(r.split).append(',').append(m.name).append(',').append(m.predict(r)).append('\n');
            }
        }
        StringBuilder th = new StringBuilder();
        for (Stump m : models) {
            th.append(m.name).append(',').append(m.featureIndex).append(',')
              .append(String.format(java.util.Locale.US, "%.6f", m.threshold)).append(',')
              .append(m.greaterOrEqual ? ">=" : "<=").append('\n');
        }
        Files.write(dir.resolve("predictions.csv"), pr.toString().getBytes(StandardCharsets.UTF_8));
        Files.write(dir.resolve("thresholds.csv"), th.toString().getBytes(StandardCharsets.UTF_8));
    }

    public static void main(String[] args) throws IOException {
        Path csv = Path.of(args.length > 0 ? args[0] : "data/demo/examples.csv");
        if (args.length > 1 && args[1].equals("--write")) { writePredictions(csv.getParent()); return; }
        ExampleLedger ledger = loadCsv(csv);

        List<ExampleLedger.Row> trainRows = new ArrayList<>();
        List<ExampleLedger.Row> valRows = new ArrayList<>();
        for (int i = 0; i < ledger.size(); i++) {
            ExampleLedger.Row r = ledger.get(i);
            if (r.split.equals("train")) trainRows.add(r);
            else if (r.split.equals("validation")) valRows.add(r);
            // test queda completamente excluido
        }

        Stump m1 = trainStump("M1", 1, trainRows);
        Stump m2 = trainStump("M2", 2, trainRows);
        Stump m3 = trainStump("M3", 3, trainRows);

        System.out.println("=== Modelos calibrados solo con TRAIN ===");
        System.out.println(m1);
        System.out.println(m2);
        System.out.println(m3);

        ValidationSnapshot snap = buildValidationSnapshot(valRows, List.of(m1, m2, m3));

        System.out.println("\n=== Errores en VALIDATION ===");
        System.out.println("M1: " + snap.errorsByModel.get("M1").size() + " errores");
        System.out.println("M2: " + snap.errorsByModel.get("M2").size() + " errores");
        System.out.println("M3: " + snap.errorsByModel.get("M3").size() + " errores");

        System.out.println("\n=== Jaccard exacto (Oráculo A) ===");
        double j12 = ErrorSets.exactJaccard(snap.errorsByModel.get("M1"), snap.errorsByModel.get("M2"));
        double j13 = ErrorSets.exactJaccard(snap.errorsByModel.get("M1"), snap.errorsByModel.get("M3"));
        double j23 = ErrorSets.exactJaccard(snap.errorsByModel.get("M2"), snap.errorsByModel.get("M3"));
        System.out.printf("J(M1,M2)=%.4f (D=%.4f)%n", j12, 1.0 - j12);
        System.out.printf("J(M1,M3)=%.4f (D=%.4f)%n", j13, 1.0 - j13);
        System.out.printf("J(M2,M3)=%.4f (D=%.4f)%n", j23, 1.0 - j23);
    }
}