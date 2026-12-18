package core;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public class ErrorSets {

    private final Map<String, Set<Integer>> hashErrors = new HashMap<>();
    private final Map<String, Set<Integer>> orderedErrors = new HashMap<>();
    private final Map<String, Integer> errorCounts = new HashMap<>();

    public void registerModel(String model) {
        hashErrors.putIfAbsent(model, new HashSet<>());
        orderedErrors.putIfAbsent(model, new TreeSet<>());
        errorCounts.putIfAbsent(model, 0);
    }

    public void recordError(String model, int exampleId) {
        registerModel(model);
        boolean added = hashErrors.get(model).add(exampleId);
        orderedErrors.get(model).add(exampleId);
        if (added) {
            errorCounts.put(model, errorCounts.get(model) + 1);
        }
    }

    public int countErrors(String model) {
        return errorCounts.getOrDefault(model, 0);
    }

    public Set<Integer> getHashSet(String model) {
        return Set.copyOf(hashErrors.getOrDefault(model, Set.of()));
    }

    public Set<Integer> getOrderedSet(String model) {
        return Set.copyOf(orderedErrors.getOrDefault(model, Set.of()));
    }

    // Oráculo exacto de Jaccard según el contrato (Sección 9)
    public static double exactJaccard(Set<Integer> a, Set<Integer> b) {
        if (a.isEmpty() && b.isEmpty()) return 1.0;
        if (a.isEmpty() || b.isEmpty()) return 0.0;

        int intersection = 0;
        Set<Integer> small = (a.size() <= b.size()) ? a : b;
        Set<Integer> large = (a.size() <= b.size()) ? b : a;
        for (Integer id : small) {
            if (large.contains(id)) intersection++;
        }
        int union = a.size() + b.size() - intersection;
        return (union == 0) ? 1.0 : ((double) intersection / union);
    }

    public static double exactDiversity(Set<Integer> a, Set<Integer> b) {
        return 1.0 - exactJaccard(a, b);
    }

    public static void main(String[] args) {
        ErrorSets es = new ErrorSets();
        es.registerModel("M1"); // cero errores
        es.recordError("M2", 42);
        es.recordError("M2", 99);
        es.recordError("M3", 42); // un error compartido con M2

        System.out.println("S10 OK | errores M1=" + es.countErrors("M1")
                + ", M2=" + es.countErrors("M2")
                + ", M3=" + es.countErrors("M3"));
        System.out.println("J(M2,M3)=" + exactJaccard(es.getHashSet("M2"), es.getHashSet("M3"))
                + " | J(M1,M1)=" + exactJaccard(es.getHashSet("M1"), es.getHashSet("M1")));
    }
}