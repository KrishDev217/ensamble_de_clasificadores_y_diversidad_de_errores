import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;

public class ErrorGraph {

    // Umbral de desacuerdo por defecto: hay arista si 1 - Jaccard(errores) >= umbral
    public static final double DEFAULT_THRESHOLD = 0.5;

    public static final byte WHITE = 0;
    public static final byte GRAY = 1;
    public static final byte BLACK = 2;

    public interface Graph {
        int nVertices();
        void addEdge(int source, int destination);
        void removeEdge(int source, int destination);
        boolean hasEdge(int source, int destination);
        int[] outEdges(int vertex);
        int outDegree(int vertex);
    }

    // Grafo simple no dirigido basado en lista de adyacencia (vecinos ordenados lexicograficamente)
    public static class AdjacencyListGraph implements Graph {
        private final String[] labels;
        private final int[][] adj;
        private final int[] deg;

        public AdjacencyListGraph(String[] modelNames, int[][] errorSetsByModel) {
            this(modelNames, errorSetsByModel, DEFAULT_THRESHOLD);
        }

        // Hay arista entre dos modelos si su desacuerdo (1 - Jaccard) es >= threshold, con threshold en (0, 1]
        public AdjacencyListGraph(String[] modelNames, int[][] errorSetsByModel, double threshold) {
            if (!(threshold > 0.0 && threshold <= 1.0)) {
                throw new IllegalArgumentException("threshold debe estar en (0, 1]");
            }
            if (modelNames == null || errorSetsByModel == null || modelNames.length != errorSetsByModel.length) {
                throw new IllegalArgumentException("Modelos y conjuntos de error invalidos");
            }
            int n = modelNames.length;
            this.labels = new String[n];
            for (int i = 0; i < n; i++) {
                if (modelNames[i] == null || errorSetsByModel[i] == null) {
                    throw new IllegalArgumentException("Elemento nulo en posicion " + i);
                }
                this.labels[i] = modelNames[i];
            }

            Integer[] order = new Integer[n];
            for (int i = 0; i < n; i++) order[i] = i;
            Arrays.sort(order, (a, b) -> this.labels[a].compareTo(this.labels[b]));

            String[] sortedNames = new String[n];
            int[][] sortedErrors = new int[n][];
            for (int i = 0; i < n; i++) {
                sortedNames[i] = this.labels[order[i]];
                sortedErrors[i] = normalizeErrorSet(errorSetsByModel[order[i]]);
            }
            System.arraycopy(sortedNames, 0, this.labels, 0, n);

            boolean[][] tempMatrix = new boolean[n][n];
            this.deg = new int[n];
            for (int u = 0; u < n; u++) {
                for (int v = u + 1; v < n; v++) {
                    double jac = jaccard(sortedErrors[u], sortedErrors[v]);
                    double div = 1.0 - jac;
                    if (div >= threshold) {
                        tempMatrix[u][v] = true;
                        tempMatrix[v][u] = true;
                        deg[u]++;
                        deg[v]++;
                    }
                }
            }

            this.adj = new int[n][];
            for (int u = 0; u < n; u++) {
                adj[u] = new int[deg[u]];
                int pos = 0;
                for (int v = 0; v < n; v++) {
                    if (tempMatrix[u][v]) {
                        adj[u][pos++] = v;
                    }
                }
            }
        }

        private void checkVertex(int vertex) {
            if (vertex < 0 || vertex >= nVertices()) {
                throw new IndexOutOfBoundsException("Vertice fuera de rango: " + vertex);
            }
        }

        public int nVertices() {
            return labels.length;
        }

        public String label(int vertex) {
            checkVertex(vertex);
            return labels[vertex];
        }

        public String[] labelsCopy() {
            return Arrays.copyOf(labels, labels.length);
        }

        public int indexOf(String modelName) {
            for (int i = 0; i < labels.length; i++) {
                if (labels[i].equals(modelName)) return i;
            }
            return -1;
        }

        public void addEdge(int source, int destination) {
            checkVertex(source);
            checkVertex(destination);
            if (source == destination || hasEdge(source, destination)) return;
            adj[source] = appendAndSort(adj[source], destination);
            deg[source] = adj[source].length;
            adj[destination] = appendAndSort(adj[destination], source);
            deg[destination] = adj[destination].length;
        }

        public void removeEdge(int source, int destination) {
            checkVertex(source);
            checkVertex(destination);
            if (!hasEdge(source, destination)) return;
            adj[source] = removeValue(adj[source], destination);
            deg[source] = adj[source].length;
            adj[destination] = removeValue(adj[destination], source);
            deg[destination] = adj[destination].length;
        }

        public boolean hasEdge(int source, int destination) {
            checkVertex(source);
            checkVertex(destination);
            for (int v : adj[source]) {
                if (v == destination) return true;
            }
            return false;
        }

        public int[] outEdges(int vertex) {
            checkVertex(vertex);
            return Arrays.copyOf(adj[vertex], deg[vertex]);
        }

        public int outDegree(int vertex) {
            checkVertex(vertex);
            return deg[vertex];
        }

        private static int[] appendAndSort(int[] arr, int val) {
            int[] next = Arrays.copyOf(arr, arr.length + 1);
            next[arr.length] = val;
            Arrays.sort(next);
            return next;
        }

        private static int[] removeValue(int[] arr, int val) {
            int[] next = new int[Math.max(0, arr.length - 1)];
            int k = 0;
            for (int x : arr) {
                if (x != val) next[k++] = x;
            }
            return Arrays.copyOf(next, k);
        }
    }

    // Representacion en matriz de adyacencia booleana
    public static class AdjacencyMatrixGraph implements Graph {
        private final boolean[][] matrix;

        public AdjacencyMatrixGraph(int vertices) {
            if (vertices < 0) {
                throw new IllegalArgumentException("El numero de vertices no puede ser negativo");
            }
            this.matrix = new boolean[vertices][vertices];
        }

        public AdjacencyMatrixGraph(AdjacencyListGraph listGraph) {
            if (listGraph == null) {
                throw new IllegalArgumentException("listGraph no puede ser nulo");
            }
            int n = listGraph.nVertices();
            this.matrix = new boolean[n][n];
            for (int u = 0; u < n; u++) {
                for (int v : listGraph.outEdges(u)) {
                    matrix[u][v] = true;
                }
            }
        }

        private void checkVertex(int vertex) {
            if (vertex < 0 || vertex >= nVertices()) {
                throw new IndexOutOfBoundsException("Vertice fuera de rango: " + vertex);
            }
        }

        public int nVertices() {
            return matrix.length;
        }

        public void addEdge(int source, int destination) {
            checkVertex(source);
            checkVertex(destination);
            if (source == destination) return;
            matrix[source][destination] = true;
            matrix[destination][source] = true;
        }

        public void removeEdge(int source, int destination) {
            checkVertex(source);
            checkVertex(destination);
            matrix[source][destination] = false;
            matrix[destination][source] = false;
        }

        public boolean hasEdge(int source, int destination) {
            checkVertex(source);
            checkVertex(destination);
            return matrix[source][destination];
        }

        public int[] outEdges(int vertex) {
            checkVertex(vertex);
            int[] res = new int[outDegree(vertex)];
            int k = 0;
            for (int dest = 0; dest < nVertices(); dest++) {
                if (matrix[vertex][dest]) res[k++] = dest;
            }
            return res;
        }

        public int outDegree(int vertex) {
            checkVertex(vertex);
            int degree = 0;
            for (boolean edge : matrix[vertex]) {
                if (edge) degree++;
            }
            return degree;
        }
    }

    // Resultado de DFS recursivo con estados WHITE/GRAY/BLACK y tiempos de entrada/salida
    public static class DfsTrace {
        public final int[] order;
        public final byte[] state;
        public final int[] entryTime;
        public final int[] exitTime;

        public DfsTrace(int[] order, byte[] state, int[] entryTime, int[] exitTime) {
            this.order = order;
            this.state = state;
            this.entryTime = entryTime;
            this.exitTime = exitTime;
        }
    }

    private static int[] normalizeErrorSet(int[] raw) {
        if (raw.length == 0) return new int[0];
        int[] copy = Arrays.copyOf(raw, raw.length);
        Arrays.sort(copy);
        int unique = 1;
        for (int i = 1; i < copy.length; i++) {
            if (copy[i] != copy[i - 1]) copy[unique++] = copy[i];
        }
        return Arrays.copyOf(copy, unique);
    }

    public static double jaccard(int[] aSorted, int[] bSorted) {
        int i = 0, j = 0, inter = 0, union = 0;
        while (i < aSorted.length && j < bSorted.length) {
            if (aSorted[i] == bSorted[j]) {
                inter++;
                union++;
                i++;
                j++;
            } else if (aSorted[i] < bSorted[j]) {
                union++;
                i++;
            } else {
                union++;
                j++;
            }
        }
        union += (aSorted.length - i) + (bSorted.length - j);
        return union == 0 ? 1.0 : (double) inter / (double) union;
    }

    public static double measureDiversity(int[] errorsA, int[] errorsB) {
        if (errorsA == null || errorsB == null) {
            throw new IllegalArgumentException("Conjuntos de error no pueden ser nulos");
        }
        return 1.0 - jaccard(normalizeErrorSet(errorsA), normalizeErrorSet(errorsB));
    }

    public static int[] bfsDistances(Graph g, int start) {
        if (g == null) {
            throw new IllegalArgumentException("El grafo no puede ser nulo");
        }
        int n = g.nVertices();
        if (start < 0 || start >= n) {
            throw new IndexOutOfBoundsException("Vertice inicial fuera de rango: " + start);
        }

        int[] dist = new int[n];
        Arrays.fill(dist, -1);

        int[] queue = new int[Math.max(1, n)];
        int head = 0;
        int tail = 0;

        dist[start] = 0;
        queue[tail++] = start;

        while (head < tail) {
            int u = queue[head++];
            for (int v : g.outEdges(u)) {
                if (dist[v] == -1) {
                    dist[v] = dist[u] + 1;
                    queue[tail++] = v;
                }
            }
        }
        return dist;
    }

    // DFS recursivo con 3 estados (WHITE -> GRAY -> BLACK) y tiempos de entrada/salida
    public static DfsTrace dfsRecursive(Graph g, int start) {
        if (g == null) {
            throw new IllegalArgumentException("El grafo no puede ser nulo");
        }
        int n = g.nVertices();
        if (start < 0 || start >= n) {
            throw new IndexOutOfBoundsException("Vertice inicial fuera de rango: " + start);
        }

        byte[] state = new byte[n];
        Arrays.fill(state, WHITE);
        int[] entry = new int[n];
        int[] exit = new int[n];
        Arrays.fill(entry, -1);
        Arrays.fill(exit, -1);

        int[] tempOrder = new int[n];
        int[] count = {0};
        int[] time = {0};

        dfsVisit(g, start, state, entry, exit, tempOrder, count, time);
        return new DfsTrace(Arrays.copyOf(tempOrder, count[0]), state, entry, exit);
    }

    private static void dfsVisit(Graph g, int u, byte[] state, int[] entry, int[] exit,
                                 int[] order, int[] count, int[] time) {
        state[u] = GRAY;
        entry[u] = ++time[0];
        order[count[0]++] = u;

        for (int v : g.outEdges(u)) {
            if (state[v] == WHITE) {
                dfsVisit(g, v, state, entry, exit, order, count, time);
            }
        }

        state[u] = BLACK;
        exit[u] = ++time[0];
    }

    // DFS iterativo con ArrayDeque (estilo Semana12_Componentes1)
    public static int[] dfsIterative(Graph g, int start) {
        if (g == null) {
            throw new IllegalArgumentException("El grafo no puede ser nulo");
        }
        int n = g.nVertices();
        if (start < 0 || start >= n) {
            throw new IndexOutOfBoundsException("Vertice inicial fuera de rango: " + start);
        }

        boolean[] seen = new boolean[n];
        int[] tempOrder = new int[n];
        int count = 0;

        Deque<Integer> stack = new ArrayDeque<>();
        stack.push(start);

        while (!stack.isEmpty()) {
            int u = stack.pop();
            if (seen[u]) continue;
            seen[u] = true;
            tempOrder[count++] = u;

            int[] neighbors = g.outEdges(u);
            for (int i = neighbors.length - 1; i >= 0; i--) {
                int v = neighbors[i];
                if (!seen[v]) {
                    stack.push(v);
                }
            }
        }
        return Arrays.copyOf(tempOrder, count);
    }

    // Cuenta componentes conexas recorriendo todos los vertices
    public static int countConnectedComponents(Graph g) {
        if (g == null) {
            throw new IllegalArgumentException("El grafo no puede ser nulo");
        }
        int n = g.nVertices();
        boolean[] seen = new boolean[n];
        int components = 0;

        for (int v = 0; v < n; v++) {
            if (!seen[v]) {
                components++;
                markComponentIterative(g, v, seen);
            }
        }
        return components;
    }

    private static void markComponentIterative(Graph g, int source, boolean[] seen) {
        Deque<Integer> stack = new ArrayDeque<>();
        stack.push(source);
        while (!stack.isEmpty()) {
            int u = stack.pop();
            if (seen[u]) continue;
            seen[u] = true;
            for (int v : g.outEdges(u)) {
                if (!seen[v]) {
                    stack.push(v);
                }
            }
        }
    }

    // Agrupa modelos en componentes conexas (cada fila es un grupo de nombres de modelos)
    public static String[][] groupModels(AdjacencyListGraph g) {
        if (g == null) {
            throw new IllegalArgumentException("El grafo no puede ser nulo");
        }
        int n = g.nVertices();
        boolean[] seen = new boolean[n];
        String[][] groupsTemp = new String[n][];
        int groupCount = 0;

        for (int start = 0; start < n; start++) {
            if (!seen[start]) {
                int[] compVertices = collectComponent(g, start, seen);
                Arrays.sort(compVertices);
                String[] groupNames = new String[compVertices.length];
                for (int i = 0; i < compVertices.length; i++) {
                    groupNames[i] = g.label(compVertices[i]);
                }
                groupsTemp[groupCount++] = groupNames;
            }
        }
        return Arrays.copyOf(groupsTemp, groupCount);
    }

    private static int[] collectComponent(Graph g, int start, boolean[] seen) {
        int[] buf = new int[g.nVertices()];
        int len = 0;
        Deque<Integer> stack = new ArrayDeque<>();
        stack.push(start);

        while (!stack.isEmpty()) {
            int u = stack.pop();
            if (seen[u]) continue;
            seen[u] = true;
            buf[len++] = u;
            for (int v : g.outEdges(u)) {
                if (!seen[v]) {
                    stack.push(v);
                }
            }
        }
        return Arrays.copyOf(buf, len);
    }
}