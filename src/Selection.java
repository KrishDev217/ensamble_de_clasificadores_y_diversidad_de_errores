// Utilidades de seleccion y votacion compartidas por la CLI y el benchmark (integrante B)
public class Selection {

    // Identificadores de pares "A;B" con modelos ordenados lexicograficamente (contrato 6.2)
    public static String[] pairIds(String[] models) {
        String[] sorted = models.clone();
        java.util.Arrays.sort(sorted);
        int n = sorted.length;
        String[] ids = new String[n * (n - 1) / 2];
        int p = 0;
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                ids[p++] = sorted[i] + ";" + sorted[j];
            }
        }
        return ids;
    }

    public static String[] pairModels(String pairId) {
        return pairId.split(";");
    }

    private static int indexOf(String[] names, String name) {
        for (int i = 0; i < names.length; i++) {
            if (names[i].equals(name)) return i;
        }
        throw new IllegalArgumentException("Modelo desconocido: " + name);
    }

    // Voto ponderado de los modelos elegidos; preds[m][s] es la prediccion del modelo m en la muestra s
    public static int[] vote(int[][] preds, String[] allNames, String[] chosen, double[] weights) {
        int n = preds[0].length;
        int[] out = new int[n];
        int[] sample = new int[chosen.length];
        int[] idx = new int[chosen.length];
        for (int m = 0; m < chosen.length; m++) idx[m] = indexOf(allNames, chosen[m]);
        for (int s = 0; s < n; s++) {
            for (int m = 0; m < chosen.length; m++) sample[m] = preds[idx[m]][s];
            out[s] = EnsembleRun.VoteEngine.predictSample(sample, weights);
        }
        return out;
    }

    // {tp, tn, fp, fn} con clase positiva 1
    public static int[] confusion(int[] y, int[] p) {
        int tp = 0, tn = 0, fp = 0, fn = 0;
        for (int i = 0; i < y.length; i++) {
            if (y[i] == 1 && p[i] == 1) tp++;
            else if (y[i] == 0 && p[i] == 0) tn++;
            else if (y[i] == 0 && p[i] == 1) fp++;
            else fn++;
        }
        return new int[]{tp, tn, fp, fn};
    }
}
