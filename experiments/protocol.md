# Protocolo experimental (congelado antes de la campaña definitiva)

## 1. Fijado antes de tocar test
| Elemento | Valor |
|---|---|
| Orden de clases | 0, 1 |
| Votantes | M1, M2, M3 (umbral sobre x1, x2, x3; calibrados solo con train) |
| Voto uniforme | 3 votantes, mayoría simple |
| Selección por diversidad | k = 2 modelos con mayor diversidad 1−J en validación |
| Desempate de voto | clase 0 |
| Desempate de ranking | diversidad desc → macro-F1 de validación desc → identificador del par asc |
| Macro-F1 con denominador nulo | F1 = 0 de esa clase |
| Arista del grafo | diversidad ≥ 0.5 |
| Semillas | `data/seeds.csv` (42, 123, 256, 512, 1024), emparejadas entre variantes |
| Presupuesto | Java 17, 1 núcleo, heap 512 MB, sin red |

## 2. Particiones
60/20/20 estratificadas por clase y asignadas por grupo. Un grupo pertenece a una sola partición (se verifica en `EnsembleCli.checkGroups`). Test solo se lee en la fase 2 de `EnsembleCli`, después de escribir `selection.txt` y `selection.sha256`.

## 3. Comparación principal
Voto uniforme frente a selección por diversidad exacta, sobre las mismas particiones. `BEST_SINGLE` es solo referencia descriptiva.
Tamaños 180, 540, 1620; regímenes normal, estructurado, adversarial; 5 semillas de `seeds.csv`. Perfil `principal` → `results/principal.csv`.

## 4. Extensión CS166 (Odd Sketches)
- Estimador: firmas MinHash (k = 16) → vector de paridad de nBits → XOR → δ̂ = −(n/2)·ln(1−2z/n) → Ĵ = 1 − δ̂/(2k).
- Configuraciones predefinidas: **C1** = 540 ejemplos, normal, 128 bits; **C2** = 1620, adversarial, 512 bits; controles cruzados `C1_ctrl512` y `C2_ctrl128`; regímenes de solapamiento conocido J ∈ {0.1, 0.5, 0.9}.
- Respaldo exacto si: algún conjunto vacío; fill del XOR ≥ 0.45 (saturación); estimación fuera de [−0.25, 1.25].
- Se conservan por separado la estimación original y el valor tras respaldo.
- Métricas: MAE y máximo de |Ĵ−J|, cambio de ranking, cambio del par elegido, saturaciones, respaldos, espacio (bits frente a ids), macro-F1 en test sin reajustar. Perfil `cs166` → `results/cs166.csv`.

## 5. Carga externa (Rice)
Comparación emparejada uniforme vs. diversidad exacta vs. diversidad con sketch sobre `data/rice`, una sola configuración seleccionada, test congelado. Resultado crudo en `results/rice/` (`eval.csv`, `exact/`, `sketch/`). Es una sola corrida determinista (la partición se fija con semilla 42); las repeticiones por semilla se hacen en la campaña sintética.

## 6. Limitaciones conocidas
- En los controles, voto uniforme con 3 votantes supera a la pareja diversa con voto de 2 y desempate a clase 0 (ver informe): la pareja más diversa tiende a coincidir menos, y con 2 votos cada desacuerdo se resuelve a clase 0. La hipótesis principal no se cumple en el régimen normal; se reporta como resultado negativo con controles.
- Odd Sketch está pensado para similitudes altas; con J bajo el error es mayor (ver MAE por régimen en `results/cs166.csv`).
- Con pocos errores en validación (cientos de ids como máximo) el ahorro de espacio es pequeño o nulo.
- Tiempos de reloj: no se usan como evidencia; el costo se mide en operaciones.