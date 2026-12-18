package core;

import java.util.Objects;

public class PredictionIndex {

    public static final class Key {
        public final String model;
        public final int id;

        public Key(String model, int id) {
            if (model == null || model.isEmpty()) throw new IllegalArgumentException("Modelo inválido");
            this.model = model;
            this.id = id;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Key other)) return false;
            return id == other.id && model.equals(other.model);
        }

        @Override
        public int hashCode() {
            return Objects.hash(model, id);
        }
    }

    private static class Entry {
        final Key key;
        final int prediction;
        Entry next;

        Entry(Key key, int prediction, Entry next) {
            this.key = key;
            this.prediction = prediction;
            this.next = next;
        }
    }

    private Entry[] buckets;
    private int n;

    public PredictionIndex(int initialCapacityPow2) {
        int cap = 1;
        while (cap < initialCapacityPow2) cap <<= 1;
        this.buckets = new Entry[cap];
        this.n = 0;
    }

    public int size() { return n; }
    public int capacity() { return buckets.length; }

    private int indexFor(Key key, int cap) {
        return (key.hashCode() & 0x7fffffff) & (cap - 1);
    }

    // --- S08: Registro, consulta y baja con encadenamiento ---
    public boolean registerPrediction(String model, int id, int prediction) {
        if (prediction != 0 && prediction != 1) {
            throw new IllegalArgumentException("Predicción debe ser 0 o 1");
        }
        Key key = new Key(model, id);
        int idx = indexFor(key, buckets.length);
        for (Entry e = buckets[idx]; e != null; e = e.next) {
            if (e.key.equals(key)) return false; // duplicado rechazado
        }
        // --- S09: Crecimiento y rehash cuando n + 1 > m ---
        if (n + 1 > buckets.length) {
            growVotes();
            idx = indexFor(key, buckets.length);
        }
        buckets[idx] = new Entry(key, prediction, buckets[idx]);
        n++;
        return true;
    }

    public Integer get(String model, int id) {
        Key key = new Key(model, id);
        int idx = indexFor(key, buckets.length);
        for (Entry e = buckets[idx]; e != null; e = e.next) {
            if (e.key.equals(key)) return e.prediction;
        }
        return null;
    }

    public boolean remove(String model, int id) {
        Key key = new Key(model, id);
        int idx = indexFor(key, buckets.length);
        Entry prev = null, curr = buckets[idx];
        while (curr != null) {
            if (curr.key.equals(key)) {
                if (prev == null) buckets[idx] = curr.next;
                else prev.next = curr.next;
                n--;
                return true;
            }
            prev = curr;
            curr = curr.next;
        }
        return false;
    }

    private void growVotes() {
        int newCap = buckets.length * 2;
        Entry[] newBuckets = new Entry[newCap];
        for (Entry head : buckets) {
            Entry curr = head;
            while (curr != null) {
                Entry next = curr.next;
                int idx = indexFor(curr.key, newCap);
                curr.next = newBuckets[idx];
                newBuckets[idx] = curr;
                curr = next;
            }
        }
        buckets = newBuckets;
    }

    public static void main(String[] args) {
        PredictionIndex pi = new PredictionIndex(2);
        pi.registerPrediction("M1", 1, 1);
        pi.registerPrediction("M2", 1, 0);
        System.out.println("S08 OK | M1(1)=" + pi.get("M1", 1) + ", M2(1)=" + pi.get("M2", 1));
        pi.registerPrediction("M3", 1, 1); // dispara rehash 2 -> 4
        System.out.println("S09 OK | size=" + pi.size() + " | cap=" + pi.capacity() + " | dup=" + pi.registerPrediction("M1", 1, 0));
    }
}
