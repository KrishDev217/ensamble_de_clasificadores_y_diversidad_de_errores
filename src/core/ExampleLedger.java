package core;

public class ExampleLedger {

    public static class Row {
        public final int id;
        public final double x1, x2, x3;
        public final int y;
        public final String split;

        public Row(int id, double x1, double x2, double x3, int y, String split) {
            if (id <= 0) throw new IllegalArgumentException("id debe ser positivo");
            if (y != 0 && y != 1) throw new IllegalArgumentException("y debe ser 0 o 1");
            if (!Double.isFinite(x1) || !Double.isFinite(x2) || !Double.isFinite(x3)) {
                throw new IllegalArgumentException("Valores no finitos");
            }
            if (!split.equals("train") && !split.equals("validation") && !split.equals("test")) {
                throw new IllegalArgumentException("split inválido: " + split);
            }
            this.id = id;
            this.x1 = x1;
            this.x2 = x2;
            this.x3 = x3;
            this.y = y;
            this.split = split;
        }
    }

    private Row[] data;
    private int size;

    public ExampleLedger(int initialCapacity) {
        if (initialCapacity < 1) {
            initialCapacity = 4;
            System.out.println("Advertencia: capacidad inicial ajustada a 4 por ser menor que 1");
        }
        this.data = new Row[initialCapacity];
        this.size = 0;
    }

    public int size() {
        return size;
    }

    public int capacity() {
        return data.length;
    }

    public void appendRow(Row row) {
        if (row == null) throw new IllegalArgumentException("Fila nula");
        if (size == data.length) {
            resize(data.length * 2);
        }
        data[size++] = row;
    }

    public Row get(int index) {
        if (index < 0 || index >= size) {
            throw new IndexOutOfBoundsException("Índice fuera de rango: " + index);
        }
        return data[index];
    }

    private void resize(int newCapacity) {
        Row[] newData = new Row[newCapacity];
        System.arraycopy(data, 0, newData, 0, size);
        data = newData;
    }

    public static void main(String[] args) {
        ExampleLedger ledger = new ExampleLedger(2);
        ledger.appendRow(new Row(1, 0.2, 0.3, 0.4, 0, "train"));
        ledger.appendRow(new Row(2, 0.8, 0.7, 0.6, 1, "validation"));
        // Cruza capacidad inicial (2 -> 4) con muestra positiva reservada para test
        ledger.appendRow(new Row(3, 0.9, 0.9, 0.8, 1, "test"));

        System.out.println("S01 OK | size=" + ledger.size() + " | capacity=" + ledger.capacity());
        System.out.println("Test row preservada: id=" + ledger.get(2).id + ", y=" + ledger.get(2).y + ", split=" + ledger.get(2).split);

        ExampleLedger ledger2 = new ExampleLedger(0); // fuerza ajuste a 4
        System.out.println("S02 OK | size=" + ledger2.size() + " | capacity=" + ledger2.capacity());
    }
}