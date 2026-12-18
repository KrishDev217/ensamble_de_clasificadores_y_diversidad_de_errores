import core.ErrorSets;
import core.ExampleLedger;
import core.ExampleOrder;
import core.PredictionIndex;
import core.ValidationJournal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Pruebas S01-S13. Uso: bash test.sh --case S13 | bash test.sh
 * Codigos de salida: 0 todas las pruebas pedidas pasan, 1 alguna falla, 2 caso desconocido o argumentos invalidos.
 * Cada prueba incluye una asercion falsable; el comentario "Detecta" indica el defecto que atraparia.
 */
public class TestRunner {

    interface Case { void run() throws Exception; }

    static final Map<String, Case> CASES = new TreeMap<>();

    static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError(msg);
    }

    public static void main(String[] args) {
        register();
        List<String> wanted = new ArrayList<>();
        if (args.length == 0) wanted.addAll(CASES.keySet());
        else if (args.length == 2 && args[0].equals("--case")) wanted.add(args[1].toUpperCase());
        else {
            System.err.println("Uso: test.sh [--case SNN]");
            System.exit(2);
        }
        int failed = 0;
        for (String id : wanted) {
            Case c = CASES.get(id);
            if (c == null) {
                System.err.println("Caso desconocido: " + id);
                System.exit(2);
            }
            try {
                c.run();
                System.out.println(id + " PASS");
            } catch (Throwable t) {
                failed++;
                System.out.println(id + " FAIL: " + t);
            }
        }
        System.out.println(failed == 0 ? "RESULTADO: OK (" + wanted.size() + " casos)" : "RESULTADO: " + failed + " caso(s) fallaron");
        System.exit(failed == 0 ? 0 : 1);
    }

    static void register() {
        CASES.put("S01", TestRunner::s01);
        CASES.put("S02", TestRunner::s02);
        CASES.put("S03", TestRunner::s03);
        CASES.put("S04", TestRunner::s04);
        CASES.put("S05", TestRunner::s05);
        CASES.put("S06", TestRunner::s06);
        CASES.put("S07", TestRunner::s07);
        CASES.put("S08", TestRunner::s08);
        CASES.put("S09", TestRunner::s09);
        CASES.put("S10", TestRunner::s10);
        CASES.put("S11", TestRunner::s11);
        CASES.put("S12", TestRunner::s12);
        CASES.put("S13", TestRunner::s13);
    }

    // S01: ExampleLedger. Detecta: perdida de etiqueta/split al redimensionar, capacidad < tamano.
    static void s01() {
        ExampleLedger l = new ExampleLedger(1);
        check(l.size() == 0, "ledger vacio debe tener size 0");
        int n = 9;
        for (int i = 1; i <= n; i++) {
            l.appendRow(new ExampleLedger.Row(i, i, i, i, i == 5 ? 1 : 0, i == 5 ? "test" : "train"));
            check(l.size() <= l.capacity(), "size > capacity tras alta " + i);
        }
        check(l.size() == n, "size incorrecto");
        ExampleLedger.Row r = l.get(4);
        check(r.id == 5 && r.y == 1 && r.split.equals("test"), "la muestra positiva de test cambio al crecer");
    }

    // S02: SLList vs DLList. Detecta: extremos mal enlazados tras quitar un ensayo empatado.
    static void s02() {
        ValidationJournal.SLList sl = new ValidationJournal.SLList();
        ValidationJournal.DLList dl = new ValidationJournal.DLList();
        for (int i = 1; i <= 5; i++) {
            ValidationJournal.Trial t = new ValidationJournal.Trial(i, i % 2 == 0 ? "M1" : "M2", 0.5);
            sl.addLast(t);
            dl.addLast(t);
        }
        int[] orden = {3, 1, 5, 99};
        for (int id : orden) {
            check(sl.removeTrial(id) == dl.removeTrial(id), "SL y DL difieren al quitar " + id);
            check(sl.ids().equals(dl.ids()), "secuencias distintas tras quitar " + id);
        }
        check(sl.ids().equals(Arrays.asList(2, 4)) && sl.size() == 2, "secuencia final incorrecta: " + sl.ids());
    }

    // S03: pila LIFO, cola FIFO circular. Detecta: orden LIFO invertido, indice modular roto al envolver.
    static void s03() {
        VoteQueue.LinkedStack st = new VoteQueue.LinkedStack();
        check(st.isEmpty(), "pila nueva debe estar vacia");
        for (int i = 1; i <= 4; i++) st.push(i);
        check(st.peek() == 4 && st.pop() == 4 && st.pop() == 3, "LIFO incorrecto");
        check(st.size() == 2, "size de pila incorrecto");

        VoteQueue.ArrayQueue q = new VoteQueue.ArrayQueue(2);
        q.add(1); q.add(2);
        check(q.remove() == 1, "FIFO: primero en salir debe ser 1");
        q.add(3); q.add(4); q.add(5); // fuerza envoltura del borde y crecimiento
        check(q.size() == 4, "size de cola tras envoltura");
        int[] esperado = {2, 3, 4, 5};
        for (int e : esperado) check(q.remove() == e, "FIFO roto tras crecer con cola envuelta, esperaba " + e);
        check(q.isEmpty(), "cola debe quedar vacia");
        q.addFirst(7); q.add(8);
        check(q.peek() == 7 && q.peekLast() == 8 && q.removeLast() == 8, "extremos del deque incorrectos");

        int[] lote = {5, 3, 9};
        int[] salida = VoteQueue.processBatch(lote, false);
        check(Arrays.equals(salida, lote), "processBatch debe conservar orden FIFO: " + Arrays.toString(salida));
        check(Arrays.equals(VoteQueue.processBatch(new int[0], false), new int[0]), "lote vacio debe dar vacio");
    }

    // S04: BST. Detecta: duplicados aceptados, inorder desordenado, busqueda de id inexistente.
    static void s04() {
        ExampleOrder t = new ExampleOrder();
        int[] ids = {10, 5, 15, 3, 7, 12, 20};
        for (int id : ids) check(t.insert(id, "validation"), "insert " + id);
        check(!t.insert(10, "validation"), "clave duplicada debe rechazarse");
        check(t.size() == 7, "size tras duplicado");
        check(t.inorder().equals(Arrays.asList(3, 5, 7, 10, 12, 15, 20)), "inorder desordenado: " + t.inorder());
        check(t.findExample(7) != null && t.findExample(8) == null, "findExample incorrecto");
    }

    // S05: bajas BST de 0/1/2 hijos y raiz. Detecta: baja que arrastra otras filas o no actualiza size.
    static void s05() {
        ExampleOrder t = new ExampleOrder();
        for (int id : new int[]{10, 5, 15, 3, 7, 12, 20, 6}) t.insert(id, "validation");
        check(!t.dropRejectedRow(99), "baja de ausente debe devolver false");
        check(t.size() == 8, "size cambio por baja de ausente");
        check(t.dropRejectedRow(3), "hoja");
        check(t.dropRejectedRow(7), "un hijo");
        check(t.dropRejectedRow(15), "dos hijos");
        check(t.dropRejectedRow(10), "raiz con dos hijos");
        check(t.size() == 4, "size final");
        check(t.inorder().equals(Arrays.asList(5, 6, 12, 20)), "inorder tras bajas: " + t.inorder());
    }

    // S06: AVL, cuatro rotaciones. Detecta: |factor|>1, orden alterado, alturas desactualizadas.
    static void s06() {
        int[][] secuencias = {{30, 20, 10}, {10, 20, 30}, {30, 10, 20}, {10, 30, 20}}; // LL, RR, LR, RL
        for (int[] s : secuencias) {
            BalancedExamples.AVLTree a = new BalancedExamples.AVLTree();
            for (int k : s) a.insert(k);
            check(a.height() == 2 && a.rootKey() == 20, "rotacion fallida para " + Arrays.toString(s));
            check(a.verify() && a.isBalanced(), "oraculo de alturas/balance falla para " + Arrays.toString(s));
        }
        BalancedExamples.AVLTree b = new BalancedExamples.AVLTree();
        for (int i = 1; i <= 100; i++) check(b.insert(i), "insert " + i);
        check(!b.insert(50), "duplicado en AVL");
        check(b.height() <= 8 && b.isBalanced() && b.verify(), "altura no logaritmica: " + b.height());
        int[] sorted = b.toSortedArray();
        for (int i = 0; i < sorted.length; i++) check(sorted[i] == i + 1, "orden alterado");
        int[] idx = BalancedExamples.indexExamples(new int[]{5, 1, 3});
        check(Arrays.equals(idx, new int[]{1, 3, 5}), "indexExamples debe devolver orden: " + Arrays.toString(idx));
    }

    // S07: min-heap con empates. Detecta: desempate dependiente del orden de insercion, heapify distinto de altas.
    static void s07() {
        ModelAgenda.Candidate[] cs = {
            new ModelAgenda.Candidate("M2;M3", 0.5, 0.7),
            new ModelAgenda.Candidate("M1;M2", 0.5, 0.7), // empata con M2;M3
            new ModelAgenda.Candidate("M1;M3", 0.9, 0.6),
            new ModelAgenda.Candidate("X;Y", 0.1, 0.2),
        };
        ModelAgenda.BinaryHeap h1 = new ModelAgenda.BinaryHeap();
        for (ModelAgenda.Candidate c : cs) h1.add(c);
        ModelAgenda.BinaryHeap h2 = new ModelAgenda.BinaryHeap(cs.clone());
        List<String> o1 = new ArrayList<>(), o2 = new ArrayList<>();
        while (!h1.isEmpty()) o1.add(ModelAgenda.takeCandidate(h1).pairId);
        while (!h2.isEmpty()) o2.add(h2.remove().pairId);
        check(o1.equals(o2), "heapify y altas sucesivas difieren: " + o1 + " vs " + o2);
        check(o1.indexOf("M1;M2") < o1.indexOf("M2;M3"), "desempate por identificador incorrecto: " + o1);
        check(o1.get(0).equals("M1;M3"), "primero debe ser el de mayor diversidad: " + o1);

        // carga masiva: extraccion en orden no creciente segun comparador
        ModelAgenda.BinaryHeap big = new ModelAgenda.BinaryHeap();
        for (int i = 0; i < 2000; i++) big.add(new ModelAgenda.Candidate("P" + (i * 7919 % 2000), (i % 10) / 10.0, 0.5));
        ModelAgenda.Candidate prev = big.remove();
        int n = 1;
        while (!big.isEmpty()) {
            ModelAgenda.Candidate cur = big.remove();
            check(prev.compareTo(cur) <= 0, "heap fuera de orden en extraccion " + n);
            prev = cur;
            n++;
        }
        check(n == 2000, "se perdieron candidatos");
    }

    // S08: encadenamiento. Detecta: colision entre modelos que pierde una prediccion.
    static void s08() {
        PredictionIndex p = new PredictionIndex(1); // capacidad minima fuerza colision
        check(p.registerPrediction("M1", 7, 1), "alta M1,7");
        check(p.registerPrediction("M2", 7, 0), "alta M2,7 (mismo id, otro modelo)");
        check(p.get("M1", 7) == 1 && p.get("M2", 7) == 0, "predicciones distinguibles");
        check(p.get("M3", 7) == null, "ausente debe ser null");
        check(p.remove("M1", 7), "baja de M1");
        check(p.get("M2", 7) != null && p.get("M2", 7) == 0, "la baja no debe afectar a M2");
        check(!p.remove("M1", 7), "baja repetida debe devolver false");
        check(p.size() == 1, "size tras baja");
    }

    // S09: carga y rehash. Detecta: perdida de claves al crecer, duplicado que cambia capacidad.
    static void s09() {
        PredictionIndex p = new PredictionIndex(4);
        int cap0 = p.capacity();
        check(p.registerPrediction("M1", 1, 1), "alta");
        check(!p.registerPrediction("M1", 1, 0), "voto conflictivo debe rechazarse");
        check(p.get("M1", 1) == 1, "el voto conflictivo no debe modificar el valor");
        check(p.size() == 1 && p.capacity() == cap0, "duplicado no debe cambiar conteos ni capacidad");
        for (int i = 2; i <= 200; i++) check(p.registerPrediction("M" + (i % 3 + 1), i, i % 2), "alta " + i);
        check(p.capacity() > cap0, "la capacidad debio crecer");
        check(p.size() == 200, "size tras rehash");
        for (int i = 2; i <= 200; i++) {
            Integer v = p.get("M" + (i % 3 + 1), i);
            check(v != null && v == i % 2, "clave perdida tras rehash: " + i);
        }
    }

    // S10: conjuntos de error. Detecta: repetidos, Set hash y ordenado inconsistentes.
    static void s10() {
        ErrorSets es = new ErrorSets();
        es.registerModel("M1"); es.registerModel("M2"); es.registerModel("M3");
        es.recordError("M2", 4); es.recordError("M3", 4); // un error compartido
        es.recordError("M2", 4); // duplicado
        check(es.countErrors("M1") == 0, "modelo con cero errores");
        check(es.countErrors("M2") == 1 && es.countErrors("M3") == 1, "duplicado no debe contar dos veces");
        Set<Integer> h = es.getHashSet("M2"), o = es.getOrderedSet("M2");
        check(new TreeSet<>(h).equals(new TreeSet<>(o)), "Set hash y Set ordenado difieren");
        check(ErrorSets.exactJaccard(es.getHashSet("M2"), es.getHashSet("M3")) == 1.0, "Jaccard de conjuntos iguales");
        check(ErrorSets.exactJaccard(es.getHashSet("M1"), es.getHashSet("M2")) == 0.0, "Jaccard con vacio");
    }

    static ErrorGraph.AdjacencyListGraph grafoVacio(int n) {
        String[] lab = new String[n];
        int[][] errs = new int[n][];
        for (int i = 0; i < n; i++) { lab[i] = "M" + (i + 1); errs[i] = new int[0]; }
        return new ErrorGraph.AdjacencyListGraph(lab, errs);
    }

    // S11: BFS y representaciones. Detecta: lista y matriz inconsistentes, inalcanzable != -1, no marcar al encolar.
    static void s11() {
        // 4 modelos: 0-1, 0-2, 1-3, 2-3 (dos caminos a 3) y un quinto aislado
        ErrorGraph.AdjacencyListGraph g = grafoVacio(5);
        ErrorGraph.AdjacencyMatrixGraph m = new ErrorGraph.AdjacencyMatrixGraph(5);
        int[][] aristas = {{0, 1}, {0, 2}, {1, 3}, {2, 3}};
        for (int[] e : aristas) { g.addEdge(e[0], e[1]); m.addEdge(e[0], e[1]); }
        for (int i = 0; i < 5; i++) for (int j = 0; j < 5; j++) {
            check(g.hasEdge(i, j) == m.hasEdge(i, j), "lista y matriz difieren en " + i + "," + j);
        }
        check(g.hasEdge(1, 0), "arista no dirigida: falta orientacion inversa");
        check(g.outDegree(0) == 2 && g.outDegree(4) == 0, "grado incorrecto");
        int[] d = ErrorGraph.bfsDistances(g, 0);
        check(Arrays.equals(d, new int[]{0, 1, 1, 2, -1}), "distancias BFS: " + Arrays.toString(d));
        check(Arrays.equals(d, ErrorGraph.bfsDistances(m, 0)), "BFS distinto entre lista y matriz");
        g.removeEdge(0, 1); m.removeEdge(0, 1);
        check(!g.hasEdge(1, 0) && !m.hasEdge(1, 0), "removeEdge no quito ambas orientaciones");
        check(ErrorGraph.measureDiversity(new int[]{1, 2}, new int[]{1, 2}) == 0.0, "diversidad de conjuntos iguales debe ser 0");
    }

    // S12: DFS y componentes. Detecta: ciclo mal tratado, aislado omitido, iterativo con otro orden.
    static void s12() {
        ErrorGraph.AdjacencyListGraph g = grafoVacio(4); // triangulo 0-1-2 y aislado 3
        g.addEdge(0, 1); g.addEdge(1, 2); g.addEdge(0, 2);
        check(ErrorGraph.countConnectedComponents(g) == 2, "componentes: " + ErrorGraph.countConnectedComponents(g));
        ErrorGraph.DfsTrace tr = ErrorGraph.dfsRecursive(g, 0);
        check(tr.order.length == 3, "DFS desde 0 debe visitar el triangulo: " + Arrays.toString(tr.order));
        for (int v = 0; v < 3; v++) check(tr.state[v] == ErrorGraph.BLACK, "estado final debe ser BLACK en " + v);
        check(tr.state[3] == ErrorGraph.WHITE, "el aislado no debe visitarse");
        check(tr.entryTime[0] < tr.entryTime[1] && tr.exitTime[1] < tr.exitTime[0], "orden de entrada/salida inconsistente");
        check(Arrays.equals(tr.order, ErrorGraph.dfsIterative(g, 0)), "DFS iterativo difiere del recursivo");
        String[][] grupos = ErrorGraph.groupModels(g);
        check(grupos.length == 2, "groupModels debe incluir al aislado: " + Arrays.deepToString(grupos));
        g.removeEdge(0, 2); g.removeEdge(1, 2);
        check(ErrorGraph.countConnectedComponents(g) == 3, "variar aristas debe cambiar componentes");
    }

    // S13: congelamiento. Detecta: que cambiar etiquetas de test altere la seleccion o su huella.
    static void s13() {
        String[] sel = {"M1", "M3"};
        double[] w = {1.0, 1.0};
        EnsembleRun.FrozenSelection a = EnsembleRun.freezeSelection(sel, w, "particion-x");
        EnsembleRun.FrozenSelection b = EnsembleRun.freezeSelection(sel, w, "particion-x");
        check(a.sha256.equals(b.sha256) && a.canonicalSpec.equals(b.canonicalSpec), "huella no determinista");
        check(a.sha256.equals(EnsembleRun.sha256Hex(a.canonicalSpec)), "huella no corresponde al artefacto");
        EnsembleRun.FrozenSelection c = EnsembleRun.freezeSelection(new String[]{"M1", "M2"}, w, "particion-x");
        check(!a.sha256.equals(c.sha256), "seleccion distinta debe dar huella distinta");

        int[][] preds = {{1, 0, 1, 0}, {1, 1, 0, 0}, {0, 0, 1, 1}};
        String[] modelos = {"M1", "M2", "M3"};
        int[] yTest = {1, 0, 1, 0};
        int[] yPerm = {0, 1, 0, 1};
        double f1 = EnsembleRun.evaluateFrozenOnTest(a, modelos, preds, yTest, 2);
        EnsembleRun.FrozenSelection a2 = EnsembleRun.freezeSelection(sel, w, "particion-x");
        EnsembleRun.evaluateFrozenOnTest(a2, modelos, preds, yPerm, 2);
        check(a.sha256.equals(a2.sha256) && a.canonicalSpec.equals(a2.canonicalSpec),
              "permutar test altero los artefactos de seleccion");
        check(f1 >= 0.0 && f1 <= 1.0, "macro-F1 fuera de rango");
        check(EnsembleRun.macroF1(new int[]{0, 0}, new int[]{0, 0}, 2) >= 0.0, "denominador nulo debe dar F1=0, no NaN");
    }
}
