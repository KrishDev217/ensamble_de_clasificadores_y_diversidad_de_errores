package data;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

public class ArffRiceImporter {

    public static class RiceRow {
        public final int id;
        public final double x1; // Area
        public final double x2; // Perimeter
        public final double x3; // Eccentricity
        public final int y;     // Cammeo = 0, Osmancik = 1
        public final String groupId;
        public String split;

        public RiceRow(int id, double x1, double x2, double x3, int y, String groupId) {
            this.id = id;
            this.x1 = x1;
            this.x2 = x2;
            this.x3 = x3;
            this.y = y;
            this.groupId = groupId;
        }
    }

    public static void importArff(Path arffPath, Path outputDir, long seed) throws IOException {
        Files.createDirectories(outputDir);

        List<RiceRow> class0 = new ArrayList<>();
        List<RiceRow> class1 = new ArrayList<>();
        Map<String, String> seenFeaturesToGroup = new LinkedHashMap<>();

        boolean inDataSection = false;
        int nextId = 1;
        int nextGroupNum = 1;

        try (BufferedReader reader = Files.newBufferedReader(arffPath, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("%")) {
                    continue;
                }
                if (!inDataSection) {
                    if (line.equalsIgnoreCase("@DATA")) {
                        inDataSection = true;
                    }
                    continue;
                }

                // Orden estándar en Rice_Cammeo_Osmancik.arff:
                // 0:Area, 1:Perimeter, 2:Major_Axis_Length, 3:Minor_Axis_Length,
                // 4:Eccentricity, 5:Convex_Area, 6:Extent, 7:Class
                String[] parts = line.split(",");
                if (parts.length < 8) {
                    continue;
                }

                double area = Double.parseDouble(parts[0].trim());
                double perimeter = Double.parseDouble(parts[1].trim());
                double eccentricity = Double.parseDouble(parts[4].trim());
                String labelStr = parts[7].trim();

                if (!Double.isFinite(area) || !Double.isFinite(perimeter) || !Double.isFinite(eccentricity)) {
                    throw new IllegalArgumentException("Valor numérico no finito en la fila: " + line);
                }

                int y;
                if (labelStr.equalsIgnoreCase("Cammeo")) {
                    y = 0;
                } else if (labelStr.equalsIgnoreCase("Osmancik")) {
                    y = 1;
                } else {
                    throw new IllegalArgumentException("Etiqueta desconocida: " + labelStr);
                }

                // Agrupación conservadora si hay filas con atributos idénticos
                String featKey = area + "|" + perimeter + "|" + eccentricity;
                String groupId = seenFeaturesToGroup.computeIfAbsent(featKey, k -> "RICE_G" + k.hashCode());
                if (seenFeaturesToGroup.get(featKey).startsWith("RICE_G")) {
                    String cleanGroup = "G_" + nextGroupNum++;
                    seenFeaturesToGroup.put(featKey, cleanGroup);
                    groupId = cleanGroup;
                }

                RiceRow row = new RiceRow(nextId++, area, perimeter, eccentricity, y, groupId);
                if (y == 0) {
                    class0.add(row);
                } else {
                    class1.add(row);
                }
            }
        }

        Random rng = new Random(seed);
        assignSplitsByGroup(class0, rng);
        assignSplitsByGroup(class1, rng);

        List<RiceRow> allRows = new ArrayList<>(class0.size() + class1.size());
        allRows.addAll(class0);
        allRows.addAll(class1);
        allRows.sort((a, b) -> Integer.compare(a.id, b.id));

        writeOutputs(allRows, outputDir);
        System.out.printf("Importación exitosa: %d filas guardadas en %s%n", allRows.size(), outputDir);
    }

    private static void assignSplitsByGroup(List<RiceRow> rows, Random rng) {
        Map<String, List<RiceRow>> byGroup = new LinkedHashMap<>();
        for (RiceRow r : rows) {
            byGroup.computeIfAbsent(r.groupId, k -> new ArrayList<>()).add(r);
        }

        List<String> groupIds = new ArrayList<>(byGroup.keySet());
        Collections.shuffle(groupIds, rng);

        int n = groupIds.size();
        int trainEnd = (int) Math.round(n * 0.60);
        int valEnd = trainEnd + (int) Math.round(n * 0.20);

        for (int i = 0; i < n; i++) {
            String split;
            if (i < trainEnd) {
                split = "train";
            } else if (i < valEnd) {
                split = "validation";
            } else {
                split = "test";
            }
            for (RiceRow r : byGroup.get(groupIds.get(i))) {
                r.split = split;
            }
        }
    }

    private static void writeOutputs(List<RiceRow> rows, Path outputDir) throws IOException {
        Path examplesPath = outputDir.resolve("examples.csv");
        Path groupsPath = outputDir.resolve("groups.csv");

        try (BufferedWriter exWriter = Files.newBufferedWriter(examplesPath, StandardCharsets.UTF_8);
             BufferedWriter grWriter = Files.newBufferedWriter(groupsPath, StandardCharsets.UTF_8)) {

            exWriter.write("id,x1,x2,x3,y,split\n");
            grWriter.write("id,group_id\n");

            for (RiceRow r : rows) {
                exWriter.write(String.format(Locale.US, "%d,%.6f,%.6f,%.6f,%d,%s\n",
                        r.id, r.x1, r.x2, r.x3, r.y, r.split));
                grWriter.write(String.format(Locale.US, "%d,%s\n", r.id, r.groupId));
            }
        }
    }

    public static void main(String[] args) throws IOException {
        Path inputArff = Path.of("data/raw/Rice_Cammeo_Osmancik.arff");
        Path outputDir = Path.of("data/rice");
        importArff(inputArff, outputDir, 42L);
    }
}