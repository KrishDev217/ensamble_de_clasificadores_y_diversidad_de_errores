# Ficha de Investigación Individual CS166 — Rol A

**Estudiante:** Sofía Cumpa Rodríguez (`Seefeelveon`)
**Proyecto:** G11 — Ensamble de clasificadores y diversidad de errores
**Rol:** Integrante A (S01, S02, S04, S05, S08, S09, S10 + Oráculo exacto de Jaccard)
**Curso:** CC-232 — Fecha: 18/12/2026

## 1. Revisión de las tres opciones CS166 (Handout 09, Stanford 2021)

| Opción | Página | Qué hace | Por qué se eligió / descartó |
|---|---|---|---|
| **Odd Sketches** | p. 15 | Estima la similitud de Jaccard entre dos conjuntos mediante hashing, MinHash y paridad (XOR). | **Seleccionada:** Responde directamente a la pregunta del proyecto (comparar similitud de conjuntos de errores de validación entre modelos). |
| HyperLogLog | p. 12 | Estima la cardinalidad (cantidad de elementos distintos) de un conjunto o unión. | *Solo investigación:* Útil para contar cuántos ejemplos distintos erró algún votante, pero no estima Jaccard directamente ni mide solapamiento. |
| Learned Index Structures | p. 14 | Predice la posición aproximada de una clave ordenada para acelerar búsquedas. | *Solo investigación:* No aporta a la medición de diversidad de errores; su riesgo principal es la deriva y la falta de corrección exacta si cambia la distribución de IDs. |

## 2. Lectura anotada — Odd Sketches (Mitzenmacher, Pagh y Pham, 2014)

- **Fuente principal:** Mitzenmacher, M., Pagh, R. y Pham, N. (2014). *Efficient Estimation for High Similarities Using Odd Sketches*. WWW '14.
- **Idea central:** A partir de firmas *Minwise Hashing* de tamaño $k$, cada elemento se proyecta mediante una función hash a un vector binario de $n$ bits. En lugar de marcar `1` (como un Bloom filter), se invierte la paridad del bit con XOR (`bit = bit ^ 1`).
- **Propiedad clave:** Al aplicar XOR bit a bit entre dos sketches, los elementos en común se cancelan ($1 \oplus 1 = 0$), por lo que el resultado equivale al Odd Sketch de la diferencia simétrica ($\text{odd}(S_1) \oplus \text{odd}(S_2) = \text{odd}(S_1 \Delta S_2)$).
- **Fórmula del estimador:** Si $z$ es la cantidad de bits en `1` tras el XOR:
  $$\hat{J}^{odd} = 1 + \frac{n}{4k} \ln\left(1 - \frac{2z}{n}\right)$$
- **Supuestos y limitación (saturación):** El estimador funciona mejor cuando la similitud es alta ($J \to 1$) y la fracción de unos ($z/n$) se mantiene lejos de `0.5` (en los experimentos del paper, alrededor de `0.3`). Si $z/n \ge 0.5$ —lo cual ocurre en similitudes bajas o conjuntos muy grandes respecto a $n$—, el logaritmo diverge y el estimador se **satura**.

## 3. Aporte individual del Rol A

1. **Oráculo exacto de Jaccard (`src/core/ErrorSets.java`):**
   - Implementa $J(E_i, E_j) = |E_i \cap E_j| / |E_i \cup E_j|$ y $D = 1 - J$.
   - Cubre explícitamente los casos borde del contrato: ambos conjuntos vacíos ($J = 1$), uno vacío y otro no vacío ($J = 0$), conjuntos idénticos ($J = 1$) y disjuntos no vacíos ($J = 0$).
2. **Separación estricta de `test` e inmutabilidad (`src/core/ThresholdClassifiers.java`):**
   - Los clasificadores `M1` (`x1`), `M2` (`x2`) y `M3` (`x3`) se calibran exclusivamente con filas de `train`.
   - La instantánea `ValidationSnapshot` verifica que ninguna fila de `test` entre en la etapa de selección y entrega copias defensivas inmutables (`labelsById`, `predictionsByModel`, `errorsByModel`) al Rol B.

## 4. Trazas de prueba y evidencia reproducible

- **Estructuras propias/variantes:** `ExampleLedger` (S01), `ValidationJournal` (S02), `ExampleOrder` (S04–S05), `PredictionIndex` (S08–S09), `ErrorSets` (S10).
- **Datos sintéticos y externos:** `src/data/SyntheticDataGenerator.java` (`data/demo/`) y `src/data/ArffRiceImporter.java` (`data/raw/Rice_Cammeo_Osmancik.arff` -> `data/rice/`).
- **Commits/SHA de referencia:**
  - `304e2a6ab4ebd2e1179e7f37bcd5204b9749d0f8` (H1 inicial)
  - `2eb7ae2` (generador de datos sintéticos)
  - `d7a98fe` (importador ARFF, dataset Rice Cammeo/Osmancik y `SOURCES.md`)

## 5. Bibliografía citada

1. Mitzenmacher, M., Pagh, R. y Pham, N. (2014). *Efficient Estimation for High Similarities Using Odd Sketches*. https://www.rasmuspagh.net/papers/oddsketch.pdf
2. Broder, A. Z. (1997). *On the Resemblance and Containment of Documents*.
3. Stanford CS166 (2021). *Suggested Project Topics*. Handout 09, pp. 12, 14 y 15.
4. UCI Machine Learning Repository. *Rice (Cammeo and Osmancik)*. https://doi.org/10.24432/C5MW4Z