# G11 — Ensamble de clasificadores y diversidad de errores

**A** (datos, modelos, oráculo exacto) y **B** (votación, grafo de diversidad, ranking, Odd Sketch, congelamiento).

**Pregunta principal.** ¿Elegir votantes por diversidad de conjuntos de error mejora macro-F1 frente al voto uniforme, en las mismas particiones? La extensión CS166 (Odd Sketches, p. 15) compara Jaccard exacto con Jaccard aproximado.

## Requisitos
Linux, JDK 17, sin red ni servicios. Heap máximo 512 MB, 1 núcleo (declarado en `docs/contrato.md` §4).

## Comandos
```bash
bash run.sh --input data/demo --output results/demo      # flujo completo sobre un directorio de entrada
bash test.sh --case S13                                  # una prueba (S01..S13)
bash test.sh                                             # las 13 pruebas
bash benchmark.sh --profile principal --seeds data/seeds.csv --output results/principal.csv
bash benchmark.sh --profile cs166     --seeds data/seeds.csv --output results/cs166.csv
```
Códigos de salida de `run.sh`: 0 correcto, 2 entrada inválida o ilegible, 1 error interno. `test.sh`: 0 todo OK, 1 alguna prueba falla, 2 caso desconocido.

## Estructura
| Ruta | Contenido |
|---|---|
| `src/` | Módulos de B (`VoteQueue`, `BalancedExamples`, `ModelAgenda`, `ErrorGraph`, `EnsembleRun`, `OddSketch`, `JaccardComparator`, `Selection`, `ValidationSnapshot`), CLI y benchmark |
| `src/core/` | Módulos de A (`ExampleLedger`, `ValidationJournal`, `ExampleOrder`, `PredictionIndex`, `ErrorSets`, `ThresholdClassifiers`) |
| `src/data/` | Generador sintético e importador de Rice |
| `tests/TestRunner.java` | Pruebas S01–S13 |
| `data/` | `SOURCES.md`, `manifest.csv`, `SHA256SUMS.txt`, demo, Rice, semillas |
| `results/` | CSV crudos de controles sintéticos (`principal.csv`, `cs166.csv`) y de la carga externa (`rice/`) |
| `experiments/protocol.md` | Protocolo congelado |
| `docs/` | Contrato H1, reparto, fichas de investigación |

## Contratos
Entradas: `examples.csv` (`id,x1,x2,x3,y,split`), `groups.csv` (`id,group_id`) y `predictions.csv` (`id,split,modelo,predicción`). Salidas: `predictions.csv`, `ranking.csv` (exact/ y sketch/), `eval.csv`, más `selection.txt` y `selection.sha256` (huella publicada **antes** de leer las etiquetas de test). Detalle completo, invariantes y desempates en `docs/contrato.md`.

`predictions.csv` y `thresholds.csv` los produce `core.ThresholdClassifiers.writePredictions` (calibración solo con train); el generador sintético lo invoca automáticamente. Para regenerarlos sobre otro directorio: `java -cp build core.ThresholdClassifiers <dir>/examples.csv --write`.

## Decisiones principales
- k = 2 votantes elegidos por diversidad frente a 3 votantes uniformes; empate → clase 0; F1 con denominador nulo = 0.
- Odd Sketch sobre firmas MinHash (k=16, 128/512 bits); respaldo exacto si el conjunto es vacío, hay saturación (fill ≥ 0.45) o la estimación sale del régimen calibrado.
- Test solo se lee tras publicar la huella SHA-256 de la selección.

## Limitaciones
Ver `experiments/protocol.md` §6.