package data;
// Solo aplica cuando está en GitHub, para que el package sea data y no el default package. 

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;

public class SyntheticDataGenerator {

    public enum Regime {
        NORMAL, ESTRUCTURADO, ADVERSARIAL
    }

    public static class Row {
        public final int id; // Identificador entero único de la fila
        public final double x1;
        public final double x2;
        public final double x3;
        /**
         * En Normal: Si y == 1, hace que al menos 1 o 2 variables tengan valores altos 
         * (ej. > 0.5), mientras otra variable falla intecionalmente en distintos subgrupos de filas, 
         * para que M1, M2 y M3 tengan errores complementarios. 
         * En Adversarial: Se generan valores x muy correlacionads entre sí, 
         * y se invierten algunas etiquetas y al azar (ruido) 
         * para que los 3 modelos fallen en las mismas filas. */
        public final int y; // Eiqueta binaria (0 o 1) 
        // Para los regimenes Normal y Adversal, es balanceado (50% 0 y 50% 1), 
        // mientras que para Estructurado es desbalanceado (ej. 85% 0 y 15% 1) 
        public String split; // "train", "validation" o "test" mantiene la proporción de clases
        public final String groupId;

        public Row(int id, double x1, double x2, double x3, int y, String groupId) {
            this.id = id;
            this.x1 = x1;
            this.x2 = x2;
            this.x3 = x3;
            this.y = y;
            this.groupId = groupId; 
        }
    }

    public static void generate(int totalRows, Regime regime, long seed, Path outputDir) throws IOException {
        if (totalRows <= 0) {
            throw new IllegalArgumentException("El tamaño debe ser positivo.");
        }
        Files.createDirectories(outputDir);
        Random rng = new Random(seed);

        // Proporción de clase positiva (y = 1)
        double posRatio = (regime == Regime.ESTRUCTURADO) ? 0.15 : 0.50;
        int targetPositives = Math.max(3, (int) Math.round(totalRows * posRatio));

        List<Row> class0 = new ArrayList<>();
        List<Row> class1 = new ArrayList<>();

        for (int id = 1; id <= totalRows; id++) {
            int y = (id <= targetPositives) ? 1 : 0;
            double x1, x2, x3;

            if (regime == Regime.NORMAL) {
                // Señales complementarias: cada variable falla en un tercio distinto de los datos
                int sector = id % 3;
                if (y == 1) {
                    x1 = (sector == 0) ? 0.20 + rng.nextGaussian() * 0.1 : 0.80 + rng.nextGaussian() * 0.1;
                    x2 = (sector == 1) ? 0.20 + rng.nextGaussian() * 0.1 : 0.80 + rng.nextGaussian() * 0.1;
                    x3 = (sector == 2) ? 0.20 + rng.nextGaussian() * 0.1 : 0.80 + rng.nextGaussian() * 0.1;
                } else {
                    x1 = (sector == 0) ? 0.80 + rng.nextGaussian() * 0.1 : 0.20 + rng.nextGaussian() * 0.1;
                    x2 = (sector == 1) ? 0.80 + rng.nextGaussian() * 0.1 : 0.20 + rng.nextGaussian() * 0.1;
                    x3 = (sector == 2) ? 0.80 + rng.nextGaussian() * 0.1 : 0.20 + rng.nextGaussian() * 0.1;
                }
            } else if (regime == Regime.ESTRUCTURADO) {
                // Clases desbalanceadas con señales moderadas
                double base = (y == 1) ? 0.72 : 0.28;
                x1 = base + rng.nextGaussian() * 0.18;
                x2 = base + rng.nextGaussian() * 0.22;
                x3 = base + rng.nextGaussian() * 0.25;
            } else {
                // ADVERSARIAL: modelos casi idénticos + 20% de ruido en etiquetas
                int noisyY = (rng.nextDouble() < 0.20) ? (1 - y) : y;
                double sharedSignal = (noisyY == 1) ? 0.75 : 0.25;
                x1 = sharedSignal + rng.nextGaussian() * 0.05;
                x2 = sharedSignal + rng.nextGaussian() * 0.05;
                x3 = sharedSignal + rng.nextGaussian() * 0.05;
            }

            Row row = new Row(id, x1, x2, x3, y, "G_" + id);
            if (y == 1) class1.add(row);
            else class0.add(row);
        }

        // Partición estratificada 60% train, 20% validation, 20% test
        assignSplitsStratified(class0, rng);
        assignSplitsStratified(class1, rng);

        List<Row> allRows = new ArrayList<>(totalRows);
        allRows.addAll(class0);
        allRows.addAll(class1);
        allRows.sort((a, b) -> Integer.compare(a.id, b.id)); // Orden reproducible por id

        writeCsvs(allRows, outputDir);
    }

    private static void assignSplitsStratified(List<Row> list, Random rng) {
        Collections.shuffle(list, rng);
        int n = list.size();
        int trainEnd = (int) Math.round(n * 0.60);
        int valEnd = trainEnd + (int) Math.round(n * 0.20);

        for (int i = 0; i < n; i++) {
            if (i < trainEnd) list.get(i).split = "train";
            else if (i < valEnd) list.get(i).split = "validation";
            else list.get(i).split = "test";
        }
    }

    private static void writeCsvs(List<Row> rows, Path outputDir) throws IOException {
        Path examplesPath = outputDir.resolve("examples.csv");
        Path groupsPath = outputDir.resolve("groups.csv");

        try (BufferedWriter exWriter = Files.newBufferedWriter(examplesPath, StandardCharsets.UTF_8);
             BufferedWriter grWriter = Files.newBufferedWriter(groupsPath, StandardCharsets.UTF_8)) {

            exWriter.write("id,x1,x2,x3,y,split\n");
            grWriter.write("id,group_id\n");

            for (Row r : rows) {
                // Locale.US asegura punto decimal (.) y nunca coma
                exWriter.write(String.format(Locale.US, "%d,%.6f,%.6f,%.6f,%d,%s\n",
                        r.id, r.x1, r.x2, r.x3, r.y, r.split));
                grWriter.write(String.format(Locale.US, "%d,%s\n", r.id, r.groupId));
            }
        }
    }

    public static void main(String[] args) throws IOException {
        // Ejemplo rápido para generar data/demo con semilla 42
        generate(180, Regime.NORMAL, 42L, Path.of("data/demo"));
        System.out.println("Archivos generados en data/demo/");
    }
}