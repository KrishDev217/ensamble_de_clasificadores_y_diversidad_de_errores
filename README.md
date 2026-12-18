# ensamble_de_clasificadores_y_diversidad_de_errores
### Reparto explícito: 
Rol A (Semanas 1, 2, 4, 5, 8, 9, 10 + oráculo exacto de Jaccard) 

Rol B (Semanas 3, 6, 7, 11, 12, 13 + Odd Sketch) 

# Bitácora de Avance Individual — Rol A (Sofía Cumpa Rodríguez)

## Estado de Hitos
- [x] **H1 (Contrato y Diseño):** Definición de contrato de integración, hipótesis, reparto de roles y fuente externa UCI (*Rice Cammeo and Osmancik*).
- [x] **Paso 1 (Datos Sintéticos y Carga Externa):** Implementación de `SyntheticDataGenerator.java` (regímenes `NORMAL`, `ESTRUCTURADO`, `ADVERSARIAL`, muestra `data/demo/`), importador `ArffRiceImporter.java` (`data/raw/Rice_Cammeo_Osmancik.arff` -> `data/rice/`) y documentación `data/SOURCES.md`.
- [x] **H2 (Estructuras de Datos — Rol A):** Implementación y pruebas de `ExampleLedger` (S01), `ValidationJournal` (S02), `ExampleOrder` (S04–S05), `PredictionIndex` (S08–S09) y `ErrorSets` (S10 + oráculo exacto de Jaccard).
- [x] **H2 (Clasificadores e Interfaz):** Implementación de `ThresholdClassifiers.java` (calibración de `M1–M3` solo con `train`, separación estricta de `test` y `ValidationSnapshot` inmutable para Rol B).
- [x] **Documentación e Investigación CS166:** Ficha individual `docs/research/A.md` (lectura anotada de Mitzenmacher, Pagh y Pham, 2014 sobre Odd Sketches; resumen conceptual de HyperLogLog y Learned Index Structures) y `DECLARACIONES.md`.
- [x] **H3 (Integración):** Subida de los entregables del Rol A al repositorio integrado del equipo (`KrishDev217`).

## Registro de Commits y Evidencias (SHA)

| Hito / Semana | Descripción del commit | Archivo(s) clave | Commit SHA |
|---|---|---|---|
| Inicial | Título inicial del proyecto en el README | `README.md` | `fe9c8fa` |
| H1 | Contrato inicial, reparto Rol A y fuente de datos UCI | `README.md`, `docs/contrato_H1.md` | `304e2a6ab4ebd2e1179e7f37bcd5204b9749d0f8` |
| H1 | Carga inicial de archivos vía web | *(archivos subidos por GitHub)* | `329e6ef` |
| Paso 1 / Datos | Generador de datos sintéticos (`NORMAL`, `ESTRUCTURADO`, `ADVERSARIAL`) | `src/data/SyntheticDataGenerator.java` | `2eb7ae2` |
| Paso 1 / Datos | Reorganización de `src/data`, muestra `data/demo` y actualización de bitácora | `src/data/*`, `data/demo/*`, `README.md` | `5c89ee8` |
| Paso 1.2 / Datos | Enlace al dataset *Rice (Cammeo and Osmancik)* | `data/SOURCES.md` | `c6f1dff` |
| Paso 1.2 / Datos | Detalles de la fuente del dataset Rice | `data/SOURCES.md` | `c9fb399` |
| Paso 1.2 / Datos | Importador ARFF, dataset *Rice Cammeo/Osmancik* y `SOURCES.md` | `src/data/ArffRiceImporter.java`, `data/raw/*`, `data/rice/*`, `data/SOURCES.md` | `d7a98fe` |
| H2 / S01–S10 | Estructuras del Rol A (S01, S02, S04, S05, S08, S09, S10) y oráculo exacto | `src/core/ExampleLedger.java`, `ValidationJournal.java`, `ExampleOrder.java`, `PredictionIndex.java`, `ErrorSets.java` | `5dbf2af` |
| H2 / S01–S10 | Estructuras del Rol A y validación de capacidad inicial en `ExampleLedger` | `src/core/ExampleLedger.java` | `38b1e82` |
| H2 / Modelos | Clasificadores `M1–M3`, oráculo Jaccard e interfaz inmutable para Rol B | `src/core/ThresholdClassifiers.java` | `6a63e2b` |
| H4 / Docs | Ficha de investigación CS166 (Rol A) y declaración de originalidad/IA | `docs/research/A.md`, `DECLARACIONES.md` | `e405e73` |
| Cierre | Actualización de SHA final en bitácora del README | `README.md` | `03eb7a0` |

SHA: 03eb7a0a0b0ec6a3f669ade110f3471cbe8bee7e
