import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

// Instantanea inmutable de validacion (contrato 10). Copia en profundidad y verifica los invariantes.
public final class ValidationSnapshot {
    public final Map<Integer, Integer> labelsById;
    public final Map<String, Map<Integer, Integer>> predictionsByModel;
    public final Map<String, Set<Integer>> errorsByModel;

    private ValidationSnapshot(Map<Integer, Integer> l, Map<String, Map<Integer, Integer>> p, Map<String, Set<Integer>> e) {
        this.labelsById = l;
        this.predictionsByModel = p;
        this.errorsByModel = e;
    }

    public static ValidationSnapshot of(Map<Integer, Integer> labels, Map<String, Map<Integer, Integer>> preds,
                                        Map<String, Set<Integer>> errors, Set<Integer> validationIds) {
        if (labels == null || preds == null || errors == null || validationIds == null) {
            throw new IllegalArgumentException("Estructuras nulas en la instantanea");
        }
        // Copias defensivas profundas e inmutables en todos los niveles
        Map<Integer, Integer> l = new TreeMap<>();
        for (Map.Entry<Integer, Integer> en : labels.entrySet()) {
            if (en.getKey() == null || en.getValue() == null) throw new IllegalArgumentException("Etiqueta nula");
            l.put(en.getKey(), en.getValue());
        }
        Map<String, Map<Integer, Integer>> p = new TreeMap<>();
        for (Map.Entry<String, Map<Integer, Integer>> en : preds.entrySet()) {
            if (en.getKey() == null || en.getValue() == null) throw new IllegalArgumentException("Prediccion nula");
            Map<Integer, Integer> inner = new TreeMap<>();
            for (Map.Entry<Integer, Integer> q : en.getValue().entrySet()) {
                if (q.getKey() == null || q.getValue() == null) throw new IllegalArgumentException("Prediccion nula");
                inner.put(q.getKey(), q.getValue());
            }
            p.put(en.getKey(), Collections.unmodifiableMap(inner));
        }
        Map<String, Set<Integer>> e = new TreeMap<>();
        for (Map.Entry<String, Set<Integer>> en : errors.entrySet()) {
            if (en.getKey() == null || en.getValue() == null) throw new IllegalArgumentException("Conjunto de errores nulo");
            Set<Integer> inner = new TreeSet<>();
            for (Integer id : en.getValue()) {
                if (id == null) throw new IllegalArgumentException("Id nulo en errores");
                inner.add(id);
            }
            e.put(en.getKey(), Collections.unmodifiableSet(inner));
        }
        verify(l, p, e, validationIds);
        return new ValidationSnapshot(Collections.unmodifiableMap(l), Collections.unmodifiableMap(p),
                                      Collections.unmodifiableMap(e));
    }

    // Invariantes 10.2
    static void verify(Map<Integer, Integer> l, Map<String, Map<Integer, Integer>> p,
                       Map<String, Set<Integer>> e, Set<Integer> validationIds) {
        if (!l.keySet().equals(validationIds)) {
            throw new IllegalArgumentException("labelsById debe contener exactamente los ids de validacion");
        }
        for (int v : l.values()) {
            if (v != 0 && v != 1) throw new IllegalArgumentException("Etiqueta no binaria");
        }
        Set<String> expected = new TreeSet<>(java.util.Arrays.asList("M1", "M2", "M3"));
        if (!p.keySet().equals(expected) || !e.keySet().equals(expected)) {
            throw new IllegalArgumentException("Los modelos deben ser exactamente M1, M2 y M3");
        }
        for (String m : expected) {
            Map<Integer, Integer> pm = p.get(m);
            if (!pm.keySet().equals(l.keySet())) {
                throw new IllegalArgumentException("Predicciones de " + m + " no coinciden con los ids de validacion");
            }
            Set<Integer> expectedErrors = new TreeSet<>();
            for (Map.Entry<Integer, Integer> en : pm.entrySet()) {
                int pv = en.getValue();
                if (pv != 0 && pv != 1) throw new IllegalArgumentException("Prediccion no binaria en " + m);
                if (pv != l.get(en.getKey())) expectedErrors.add(en.getKey());
            }
            if (!e.get(m).equals(expectedErrors)) {
                throw new IllegalArgumentException("El conjunto de errores de " + m + " es inconsistente");
            }
        }
    }
}
