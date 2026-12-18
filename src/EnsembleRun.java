import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public class EnsembleRun {

    public static class VoteEngine {

        // Predice la clase de una muestra segun pesos; en empate exacto resuelve hacia clase 0
        public static int predictSample(int[] modelPreds, double[] weights) {
            if (modelPreds == null || weights == null || modelPreds.length != weights.length || modelPreds.length == 0) {
                throw new IllegalArgumentException("Predicciones y pesos invalidos");
            }
            int maxClass = 0;
            for (int p : modelPreds) {
                if (p < 0) {
                    throw new IllegalArgumentException("Las clases deben ser enteros no negativos");
                }
                if (p > maxClass) {
                    maxClass = p;
                }
            }

            double[] scores = new double[maxClass + 1];
            for (int i = 0; i < modelPreds.length; i++) {
                if (!Double.isFinite(weights[i]) || weights[i] < 0.0) {
                    throw new IllegalArgumentException("Peso invalido en indice " + i);
                }
                scores[modelPreds[i]] += weights[i];
            }

            int bestClass = 0;
            double bestScore = scores[0];
            double eps = 1e-12;

            // Empates se resuelven a favor de la clase 0 (y luego menor indice de clase)
            for (int c = 1; c <= maxClass; c++) {
                if (scores[c] > bestScore + eps) {
                    bestScore = scores[c];
                    bestClass = c;
                }
            }
            return bestClass;
        }

        // Voto uniforme sobre m modelos (ej. 3 modelos -> pesos 1/3)
        public static int[] uniformVote(int[][] predictionsByModel) {
            if (predictionsByModel == null || predictionsByModel.length == 0) {
                throw new IllegalArgumentException("predictionsByModel no puede estar vacio");
            }
            int m = predictionsByModel.length;
            int nSamples = predictionsByModel[0].length;
            for (int i = 1; i < m; i++) {
                if (predictionsByModel[i] == null || predictionsByModel[i].length != nSamples) {
                    throw new IllegalArgumentException("Filas de predicciones desalineadas");
                }
            }

            double[] weights = new double[m];
            Arrays.fill(weights, 1.0 / (double) m);

            int[] out = new int[nSamples];
            int[] samplePreds = new int[m];
            for (int s = 0; s < nSamples; s++) {
                for (int i = 0; i < m; i++) {
                    samplePreds[i] = predictionsByModel[i][s];
                }
                out[s] = predictSample(samplePreds, weights);
            }
            return out;
        }

        // Seleccion de k=2 modelos con pesos 0.5 cada uno
        public static int[] topTwoVote(int[] predsA, int[] predsB) {
            if (predsA == null || predsB == null || predsA.length != predsB.length) {
                throw new IllegalArgumentException("Predicciones k=2 invalidas");
            }
            int nSamples = predsA.length;
            double[] weights = {0.5, 0.5};
            int[] out = new int[nSamples];
            for (int s = 0; s < nSamples; s++) {
                out[s] = predictSample(new int[]{predsA[s], predsB[s]}, weights);
            }
            return out;
        }
    }

    // Artefacto congelado antes de tocar el conjunto de prueba (invariante de particion)
    public static class FrozenSelection {
        public final String[] selectedModels;
        public final double[] weights;
        public final String canonicalSpec;
        public final String sha256;

        public FrozenSelection(String[] selectedModels, double[] weights, String canonicalSpec, String sha256) {
            this.selectedModels = Arrays.copyOf(selectedModels, selectedModels.length);
            this.weights = Arrays.copyOf(weights, weights.length);
            this.canonicalSpec = canonicalSpec;
            this.sha256 = sha256;
        }
    }

    // Macro-F1 sobre clases 0..numClasses-1; si denominador == 0 -> aporte 0.0
    public static double macroF1(int[] yTrue, int[] yPred, int numClasses) {
        if (yTrue == null || yPred == null || yTrue.length != yPred.length || yTrue.length == 0 || numClasses <= 0) {
            throw new IllegalArgumentException("Entradas invalidas para macroF1");
        }
        double sumF1 = 0.0;
        for (int c = 0; c < numClasses; c++) {
            int tp = 0, fp = 0, fn = 0;
            for (int i = 0; i < yTrue.length; i++) {
                if (yPred[i] == c && yTrue[i] == c) tp++;
                else if (yPred[i] == c && yTrue[i] != c) fp++;
                else if (yPred[i] != c && yTrue[i] == c) fn++;
            }
            int denom = 2 * tp + fp + fn;
            if (denom == 0 || tp == 0) {
                sumF1 += 0.0;
            } else {
                sumF1 += (2.0 * tp) / (double) denom;
            }
        }
        return sumF1 / (double) numClasses;
    }

    // Congela la seleccion y calcula SHA-256 verificando unicidad de modelos (contrato B)
    public static FrozenSelection freezeSelection(String[] selectedModels, double[] weights, String metricTag) {
        if (selectedModels == null || weights == null || selectedModels.length == 0 || selectedModels.length != weights.length) {
            throw new IllegalArgumentException("Seleccion o pesos invalidos");
        }
        Set<String> uniqueCheck = new HashSet<>();
        String[] modelsCopy = new String[selectedModels.length];

        for (int i = 0; i < selectedModels.length; i++) {
            String m = selectedModels[i];
            if (m == null || m.isBlank()) {
                throw new IllegalArgumentException("Nombre de modelo invalido");
            }
            if (!uniqueCheck.add(m)) {
                throw new IllegalArgumentException("Modelo duplicado en la seleccion congelada: " + m);
            }
            if (!Double.isFinite(weights[i]) || weights[i] < 0.0) {
                throw new IllegalArgumentException("Peso invalido para modelo " + m);
            }
            modelsCopy[i] = m;
        }

        StringBuilder sb = new StringBuilder();
        sb.append("tag=").append(metricTag == null ? "" : metricTag).append("|");
        for (int i = 0; i < modelsCopy.length; i++) {
            if (i > 0) sb.append(";");
            sb.append(modelsCopy[i]).append("=").append(Double.toString(weights[i]));
        }
        String spec = sb.toString();
        String hash = sha256Hex(spec);
        return new FrozenSelection(modelsCopy, weights, spec, hash);
    }

    // Sobrecarga de 4 argumentos para compatibilidad con EnsembleCli (incluye spec en el tag)
    public static FrozenSelection freezeSelection(String[] selectedModels, double[] weights, String metricTag, String spec) {
        return freezeSelection(selectedModels, weights, (metricTag == null ? "" : metricTag) + "|" + (spec == null ? "" : spec));
    }

    public static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }

    // Evalua el ensamble congelado sobre test; permutar filas de test no cambia ni la seleccion ni el macro-F1
    public static double evaluateFrozenOnTest(FrozenSelection frozen, String[] allModelNames,
                                              int[][] testPredsByModel, int[] testLabels, int numClasses) {
        if (frozen == null || allModelNames == null || testPredsByModel == null || testLabels == null) {
            throw new IllegalArgumentException("Entradas nulas en evaluateFrozenOnTest");
        }
        int k = frozen.selectedModels.length;
        int n = testLabels.length;
        int[][] selectedPreds = new int[k][n];

        for (int m = 0; m < k; m++) {
            int idx = -1;
            for (int i = 0; i < allModelNames.length; i++) {
                if (allModelNames[i].equals(frozen.selectedModels[m])) {
                    idx = i;
                    break;
                }
            }
            if (idx < 0 || testPredsByModel[idx].length != n) {
                throw new IllegalArgumentException("Modelo congelado no encontrado o longitud invalida");
            }
            System.arraycopy(testPredsByModel[idx], 0, selectedPreds[m], 0, n);
        }

        int[] finalPreds = new int[n];
        int[] sample = new int[k];
        for (int i = 0; i < n; i++) {
            for (int m = 0; m < k; m++) {
                sample[m] = selectedPreds[m][i];
            }
            finalPreds[i] = VoteEngine.predictSample(sample, frozen.weights);
        }
        return macroF1(testLabels, finalPreds, numClasses);
    }
}