# Reparto de responsabilidades

| Semana | Componente | Responsable |
|---|---|---|
| S01 | ExampleLedger | A |
| S02 | ValidationJournal | A |
| S03 | VoteQueue | B |
| S04–S05 | ExampleOrder | A |
| S06 | BalancedExamples (AVL) | B |
| S07 | ModelAgenda (heap) | B |
| S08–S09 | PredictionIndex | A |
| S10 | ErrorSets | A |
| S11 | ErrorGraph — BFS | B |
| S12 | ErrorGraph — DFS | B |
| S13 | EnsembleRun | B |

**A:** datos y particiones, clasificadores M1–M3, predicciones, oráculo Jaccard exacto, generador de conjuntos de error, importador Rice.
**B:** VoteEngine, ranking y selección, OddSketch, JaccardComparator, congelamiento, evaluación.
**Compartido:** contrato, protocolo, integración, invariantes, campaña, informe.