import java.util.Arrays;
import java.util.NoSuchElementException;

public class ModelAgenda {

    public static class Candidate implements Comparable<Candidate> {
        public final String pairId;
        public final double diversity;
        public final double macroF1;

        public Candidate(String pairId, double diversity, double macroF1) {
            if (pairId == null || pairId.isBlank()) {
                throw new IllegalArgumentException("pairId no puede ser vacio");
            }
            if (diversity < 0 || diversity > 1 ||
                macroF1 < 0 || macroF1 > 1 ||
                !Double.isFinite(diversity) || !Double.isFinite(macroF1)) {
                throw new IllegalArgumentException("Las metricas deben estar entre 0 y 1");
            }

            this.pairId = pairId;
            this.diversity = diversity;
            this.macroF1 = macroF1;
        }

        @Override
        public int compareTo(Candidate other) {
            if (other == null) {
                throw new IllegalArgumentException("other no puede ser nulo");
            }

            // Mayor diversidad primero
            int divCmp = Double.compare(other.diversity, this.diversity);
            if (divCmp != 0) return divCmp;

            // Mayor Macro-F1 primero
            int f1Cmp = Double.compare(other.macroF1, this.macroF1);
            if (f1Cmp != 0) return f1Cmp;

            // Desempate por pairId
            return this.pairId.compareTo(other.pairId);
        }

        @Override
        public String toString() {
            return pairId + "[div=" + diversity + ", f1=" + macroF1 + "]";
        }
    }

    public static class BinaryHeap {
        private Candidate[] a;
        private int n;

        public BinaryHeap() {
            a = new Candidate[1];
        }

        public BinaryHeap(Candidate[] values) {
            if (values == null) {
                throw new IllegalArgumentException("values no puede ser nulo");
            }

            a = Arrays.copyOf(values, Math.max(1, values.length));
            n = values.length;

            for (int i = 0; i < n; i++) {
                if (a[i] == null) {
                    throw new IllegalArgumentException("Elemento nulo");
                }
            }

            heapify();
        }

        private int left(int i) { return 2 * i + 1; }
        private int right(int i) { return 2 * i + 2; }
        private int parent(int i) { return (i - 1) / 2; }

        private void resize() {
            a = Arrays.copyOf(a, Math.max(1, 2 * n));
        }

        private void swap(int i, int j) {
            Candidate temp = a[i];
            a[i] = a[j];
            a[j] = temp;
        }

        // Restaura el heap hacia arriba
        private void bubbleUp(int i) {
            while (i > 0 && a[i].compareTo(a[parent(i)]) < 0) {
                int p = parent(i);
                swap(i, p);
                i = p;
            }
        }

        // Restaura el heap hacia abajo
        private void trickleDown(int i) {
            while (true) {
                int l = left(i);
                int r = right(i);
                int smallest = i;

                if (l < n && a[l].compareTo(a[smallest]) < 0) {
                    smallest = l;
                }

                if (r < n && a[r].compareTo(a[smallest]) < 0) {
                    smallest = r;
                }

                if (smallest == i) break;

                swap(i, smallest);
                i = smallest;
            }
        }

        // Construye el heap en O(n)
        private void heapify() {
            for (int i = (n / 2) - 1; i >= 0; i--) {
                trickleDown(i);
            }
        }

        public boolean add(Candidate x) {
            if (x == null) {
                throw new IllegalArgumentException("Candidate no puede ser nulo");
            }

            if (n + 1 > a.length) {
                resize();
            }

            a[n++] = x;
            bubbleUp(n - 1);
            return true;
        }

        public Candidate remove() {
            if (n == 0) {
                throw new NoSuchElementException("el heap esta vacio");
            }

            Candidate min = a[0];
            a[0] = a[--n];
            a[n] = null;

            if (n > 0) {
                trickleDown(0);
            }

            if (a.length >= 3 * n && a.length > 1) {
                resize();
            }

            return min;
        }

        public Candidate peek() {
            return n == 0 ? null : a[0];
        }

        public int size() {
            return n;
        }

        public boolean isEmpty() {
            return n == 0;
        }

        @Override
        public String toString() {
            return Arrays.toString(Arrays.copyOf(a, n));
        }
    }

    // Extrae el candidato con mayor prioridad
    public static Candidate takeCandidate(BinaryHeap agenda) {
        if (agenda == null) {
            throw new IllegalArgumentException("agenda no puede ser nula");
        }

        return agenda.remove();
    }
}