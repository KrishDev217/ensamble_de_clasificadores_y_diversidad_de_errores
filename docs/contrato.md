# Contrato de integración — Hito 1

**Proyecto:** Ensamble de clasificadores y diversidad de errores  
**Curso:** CC-232  
**Fecha:** 02/12/2026  
**Versión:** 1.0  

## 1. Objetivo

Comparar el voto uniforme de tres clasificadores binarios frente a la selección de clasificadores basada en la diversidad de sus conjuntos de errores, utilizando las mismas particiones de datos.

## 2. Preguntas e hipótesis

### Pregunta principal

¿Elegir votantes por diversidad de conjuntos de errores mejora el macro-F1 frente al voto uniforme?

### Preguntas secundarias

- ¿Cuándo el voto añade errores en clases minoritarias?
- ¿Cuánto cambia la selección al utilizar Jaccard aproximado?

### Hipótesis principal

La selección por diversidad mejora el macro-F1 frente al voto uniforme cuando los clasificadores presentan errores complementarios. Esta mejora puede desaparecer cuando los errores están correlacionados.

### Hipótesis de la extensión

Odd Sketches puede reducir el espacio de representación y mantener una selección estable en condiciones de alta similitud. Su utilidad puede disminuir en condiciones de baja similitud.

## 3. Alcance

El proyecto comprende:

- Tres clasificadores binarios basados en umbrales.
- Voto uniforme y selección por diversidad.
- Ranking de candidatos.
- Grafo no dirigido de diversidad.
- Implementación de las operaciones y variantes correspondientes a las 13 semanas.
- Comparación de Jaccard exacto frente a Odd Sketches.
- Datos sintéticos y una carga externa independiente.
- Evaluación reproducible sobre particiones congeladas.

No se implementarán las alternativas HyperLogLog ni Learned Index Structures.

## 4. Entorno y presupuesto computacional

| Parámetro | Valor |
|---|---|
| Lenguaje | Java 17 |
| Sistema operativo | Windows |
| CPU | 1 núcleo |
| Heap JVM máximo | 512 MB |
| Conexión a internet durante ejecución | No requerida |
| Bibliotecas de entrenamiento | No permitidas |

Las operaciones P serán de implementación propia. Las variantes V podrán adaptar código de clase, documentando su procedencia, modificaciones, trazas y pruebas.

## 5. Contrato de entrada

### 5.1. Archivo examples.csv

```csv
id,x1,x2,x3,y,split
```

| Campo | Tipo | Restricción |
|---|---|---|
| id | Integer | Positivo y único |
| x1 | Double | Finito |
| x2 | Double | Finito |
| x3 | Double | Finito |
| y | Integer | 0 o 1 |
| split | String | train, validation o test |

No se admitirán identificadores duplicados, valores nulos ni valores numéricos no finitos.

### 5.2. Identificación de grupos

La pertenencia a grupos se registrará en el archivo auxiliar `groups.csv`:

```csv
id,group_id
```

El identificador de grupo será una cadena no vacía.

Cada ejemplo pertenecerá a un único grupo. Los ejemplos independientes tendrán un grupo individual.

Los ejemplos correlacionados o duplicados en atributos deberán agruparse de manera conservadora. Todos los ejemplos de un mismo grupo pertenecerán a una única partición.

El integrante A verificará esta propiedad antes del entrenamiento.

### 5.3. Particiones

| Partición | Proporción objetivo |
|---|---:|
| Entrenamiento | 60% |
| Validación | 20% |
| Test | 20% |

La asignación será estratificada en la medida permitida por los grupos, procurando conservar suficientes ejemplos de ambas clases.

Semillas propuestas para las repeticiones:

- 42
- 123
- 256
- 512
- 1024

Las asignaciones de identificadores, grupos y semillas se conservarán en los artefactos de datos.

## 6. Contrato de salida

### 6.1. predictions.csv

```csv
id,split,modelo,predicción
```

Identificadores de modelos:

- M1
- M2
- M3
- UNIFORM
- DIVERSITY_EXACT
- DIVERSITY_SKETCH

La combinación de identificador de ejemplo y modelo será única. Las predicciones pertenecerán al dominio binario.

El integrante A generará las predicciones individuales y el integrante B generará las predicciones de los ensambles.

### 6.2. ranking.csv

```csv
candidatos,pesos
```

Ejemplo:

```csv
M1;M2,0.5;0.5
```

Los modelos de cada candidato se ordenarán lexicográficamente. Los pesos conservarán el orden correspondiente a los modelos.

Los rankings exacto y aproximado se almacenarán en directorios separados.

### 6.3. eval.csv

```csv
modelo,split,macro_f1,tp,tn,fp,fn
```

La clase positiva será 1 y la negativa será 0.

El total de ejemplos evaluados será la suma de TP, TN, FP y FN.

### 6.4. Formato general

Todos los CSV:

- Utilizarán UTF-8.
- Conservarán las cabeceras y el orden de columnas establecidos.
- Utilizarán coma como separador de campos.
- Utilizarán punto como separador decimal.
- Tendrán un orden reproducible.

Las mediciones temporales se almacenarán separadamente.

## 7. Clasificadores individuales

| Modelo | Variable | Responsable |
|---|---|---|
| M1 | x1 | A |
| M2 | x2 | A |
| M3 | x3 | A |

Cada modelo utilizará un umbral y un sentido de comparación calibrados exclusivamente con entrenamiento.

Los criterios de calibración y desempate de umbrales serán deterministas y documentados por A antes de ejecutar el módulo.

Validación se utilizará para seleccionar el ensamble y calibrar el régimen de aplicación del sketch.

Test no participará en ningún ajuste.

## 8. Votación y selección

### 8.1. Baseline

El baseline será el voto uniforme de M1, M2 y M3.

Cada clasificador tendrá peso 1/3.

### 8.2. Variante principal

Se seleccionarán dos clasificadores mediante la diversidad de sus conjuntos de errores de validación.

El valor de k será 2.

Se evaluarán los tres pares posibles:

- M1, M2.
- M1, M3.
- M2, M3.

Cada modelo seleccionado tendrá peso 0.5.

### 8.3. Orden de selección

Se utilizará un comparador total con los siguientes criterios:

1. Mayor diversidad.
2. Mayor macro-F1 del ensamble correspondiente en validación.
3. Orden lexicográfico ascendente del par.

El macro-F1 se calculará utilizando el voto uniforme del par correspondiente.

### 8.4. Empates y métricas

Los empates de votación se resolverán asignando la clase 0.

El F1 de cada clase se calculará como:

F1 = 2TP / (2TP + FP + FN)

Cuando el denominador sea cero, el F1 de esa clase será cero.

El macro-F1 será el promedio aritmético del F1 de las clases 0 y 1, calculado considerando cada clase como positiva en su evaluación correspondiente.

No se excluirá ninguna clase del promedio.

## 9. Conjuntos de errores y diversidad

Cada clasificador tendrá un conjunto de identificadores de validación correspondientes a predicciones incorrectas.

La similitud de Jaccard será:

J(Ei, Ej) = |Ei ∩ Ej| / |Ei ∪ Ej|

La diversidad será:

D(Ei, Ej) = 1 − J(Ei, Ej)

Casos especiales:

- Ambos conjuntos vacíos: Jaccard = 1.
- Un conjunto vacío y otro no vacío: Jaccard = 0.
- Conjuntos idénticos: Jaccard = 1.
- Conjuntos no vacíos disjuntos: Jaccard = 0.

El integrante A implementará el oráculo exacto.

## 10. Interfaz Java entre A y B

El integrante A proporcionará al integrante B las siguientes estructuras de validación:

```java
Map<Integer, Integer> labelsById;

Map<String, Map<Integer, Integer>> predictionsByModel;

Map<String, Set<Integer>> errorsByModel;
```

### 10.1. Significado

- `labelsById`: etiquetas reales de los ejemplos de validación.
- `predictionsByModel`: predicciones de cada modelo por identificador de ejemplo.
- `errorsByModel`: identificadores de los ejemplos incorrectamente clasificados por cada modelo.

### 10.2. Invariantes

- `labelsById` contiene exclusivamente identificadores de validación.
- Cada mapa de predicciones contiene exactamente los mismos identificadores que `labelsById`.
- Cada conjunto de errores es un subconjunto de los identificadores de validación.
- Un identificador pertenece al conjunto de errores de un modelo si y solo si su predicción difiere de la etiqueta real.
- Los modelos se identifican exclusivamente como M1, M2 y M3.
- Los conjuntos de errores pueden estar vacíos.
- No se permiten claves ni valores nulos.
- Las etiquetas y predicciones pertenecen al dominio binario.
- Los datos de test no forman parte de esta interfaz.

### 10.3. Inmutabilidad profunda

A entregará instantáneas independientes del estado original, mediante copias defensivas profundas o estructuras inmutables en todos los niveles.

La protección incluirá:

- Mapa de etiquetas.
- Mapa exterior de predicciones.
- Mapas interiores de predicciones.
- Mapa exterior de conjuntos de errores.
- Conjuntos de errores individuales.

No existirán referencias mutables compartidas entre los módulos.

Las modificaciones posteriores realizadas por A no alterarán las instantáneas entregadas a B.

B verificará los invariantes antes de iniciar la selección.

### 10.4. Restricción curricular

Las interfaces Map y Set representan el contrato de comunicación.

Su utilización no sustituye las estructuras de datos de implementación propia exigidas por las operaciones curriculares.

## 11. Grafo de diversidad

Cada vértice representa un clasificador.

El grafo será simple, no dirigido y sin autoaristas ni aristas duplicadas.

Se establecerá una arista cuando:

D(Ei, Ej) ≥ 0.5

Equivalentemente:

J(Ei, Ej) ≤ 0.5

Las aristas representan diversidad de conjuntos de errores, no independencia estadística.

El integrante B implementará:

- Lista de adyacencia.
- Matriz de adyacencia.
- Operaciones de inserción, eliminación y consulta.
- BFS.
- DFS recursivo e iterativo.
- Identificación de componentes conexas.

Los vecinos se recorrerán en orden lexicográfico para garantizar trazas reproducibles.

Ambas representaciones conservarán las mismas relaciones entre vértices.

El umbral podrá modificarse en pruebas específicas sin alterar la configuración congelada de la campaña definitiva.

## 12. Extensión CS166

### 12.1. Opción seleccionada

Odd Sketches, con Jaccard exacto como baseline.

Las opciones HyperLogLog y Learned Index Structures serán investigadas conceptualmente en las fichas individuales, pero no implementadas.

### 12.2. Responsabilidades

A implementará:

- Oráculo exacto.
- Generador de conjuntos de errores.
- Verificación de separación estricta de test.

B implementará:

- Construcción de Odd Sketches.
- Estimación de Jaccard.
- Comparador exacto y aproximado.
- Pruebas de saturación.
- Medición del efecto sobre la selección.

### 12.3. Construcción prevista

La implementación seguirá la construcción basada en MinHash, hashing y paridad descrita por Mitzenmacher, Pagh y Pham (2014).

Los sketches comparados compartirán las funciones MinHash y la configuración de hashing.

La estimación utilizará XOR y el conteo de bits activos.

Se documentarán por separado la cantidad de funciones MinHash, longitud del vector binario, fórmula del estimador y condiciones de validez.

### 12.4. Limitaciones

Odd Sketches está orientado especialmente a similitudes altas.

Sin embargo, la selección por diversidad busca minimizar Jaccard. Por ello, se comprobará el comportamiento del estimador en condiciones de similitud baja, intermedia y alta.

No se presupone una mejora universal de precisión, espacio o costo.

### 12.5. Respaldo exacto

Se utilizará Jaccard exacto cuando:

- Alguno de los conjuntos esté vacío.
- El estimador alcance una condición de saturación.
- La estimación se encuentre fuera del régimen calibrado.

Se registrará cada aplicación del respaldo y su motivo.

Los criterios precisos de saturación y respaldo serán definidos según el estimador y calibrados exclusivamente con validación.

Las estimaciones originales y los resultados posteriores al respaldo se conservarán por separado.

### 12.6. Configuraciones propuestas

| Escenario | Ejemplos | Régimen | Bits candidatos |
|---|---:|---|---:|
| C1 | 540 | Normal | 128 |
| C2 | 1620 | Adversarial | 512 |

Se añadirá una comparación controlada entre los presupuestos de 128 y 512 bits sobre los mismos conjuntos de errores, manteniendo constantes las demás variables.

Los presupuestos de bits y la cantidad de funciones MinHash no se considerarán definitivos hasta completar la calibración.

Las configuraciones finales se documentarán en `experiments/protocol.md`.

## 13. Diseño experimental

### 13.1. Comparación principal

Voto uniforme frente a selección por diversidad exacta.

El mejor clasificador individual se utilizará únicamente como referencia descriptiva.

### 13.2. Tamaños y regímenes

Tamaños:

- 180 ejemplos.
- 540 ejemplos.
- 1620 ejemplos.

Regímenes:

- Normal: señales complementarias.
- Estructurado: clases desbalanceadas.
- Adversarial: ruido en las etiquetas y clasificadores casi idénticos.

### 13.3. Repeticiones

Se realizará una corrida por variante y configuración para conteos deterministas.

Las comparaciones estocásticas utilizarán cinco semillas independientes y emparejadas entre variantes.

El tiempo de reloj será opcional y descriptivo. Si se registra, se utilizará calentamiento y cinco repeticiones.

### 13.4. Métricas

- Macro-F1.
- Matriz de confusión.
- Conteos de operaciones.
- Espacio utilizado.
- Tamaños de los conjuntos de errores.
- Error absoluto medio de Jaccard.
- Error absoluto máximo de Jaccard.
- Cambios en ranking.
- Proporción de ejecuciones con cambio del par seleccionado.
- Frecuencia de saturación.
- Frecuencia de respaldo exacto.

Los resultados crudos conservarán semilla, variante, configuración, unidad y plataforma.

## 14. Carga externa

Se propone utilizar Rice Cammeo and Osmancik, del repositorio UCI.

DOI: https://doi.org/10.24432/C5MW4Z

### Adaptación

| Campo original | Campo interno |
|---|---|
| Area | x1 |
| Perimeter | x2 |
| Eccentricity | x3 |
| Cammeo | y = 0 |
| Osmancik | y = 1 |

A será responsable de la transformación, identificación de grupos y particiones.

La fuente, versión, licencia, procedimiento de adquisición, huellas y descripción de campos se documentarán en los artefactos de datos correspondientes.

La fuente y la muestra deberán quedar verificadas antes de H2.

Se realizará una comparación emparejada representativa sobre la carga externa, sin repetir necesariamente toda la campaña factorial sintética.

## 15. Integridad y tratamiento de errores

- Las operaciones inválidas no modificarán el estado.
- Los archivos ilegibles o inválidos para una corrida producirán un código de salida distinto de cero.
- Las órdenes individuales rechazadas dentro de un lote válido registrarán estado y motivo.
- Las órdenes válidas posteriores podrán continuar.
- Se comprobará la consistencia de la fuente de verdad y sus índices derivados.
- Se rechazarán predicciones duplicadas.
- No se permitirá mezclar particiones.
- Las salidas deterministas conservarán un orden reproducible.
- Las pruebas incluirán vacío, singleton, duplicados, empates, entradas inválidas y mutaciones aplicables.

## 16. Congelamiento y evaluación de test

Antes de evaluar test se congelarán:

- Clasificadores y umbrales.
- Particiones.
- Modelos seleccionados.
- Pesos.
- Reglas de desempate.
- Configuración del sketch.
- Políticas de respaldo exacto.

Se publicará una huella SHA-256 del artefacto de selección antes de acceder a las etiquetas de test para la evaluación.

Cambiar o permutar las etiquetas de test no deberá modificar los artefactos de selección.

Test podrá reejecutarse únicamente para verificar los mismos artefactos congelados, sin reabrir el ajuste.

## 17. Reparto de responsabilidades

### Integrante A

| Semana | Componente |
|---|---|
| S01 | ExampleLedger |
| S02 | ValidationJournal |
| S04 | ExampleOrder — búsqueda e inserción |
| S05 | ExampleOrder — eliminación |
| S08 | PredictionIndex — hashing |
| S09 | PredictionIndex — rehash |
| S10 | ErrorSets |

Responsabilidades adicionales:

- Datos y particiones.
- Clasificadores individuales.
- Predicciones.
- Oráculo Jaccard exacto.
- Generador de conjuntos de errores.
- Adaptación de la carga externa.

### Integrante B

| Semana | Componente |
|---|---|
| S03 | VoteQueue |
| S06 | BalancedExamples |
| S07 | ModelAgenda |
| S11 | ErrorGraph — BFS |
| S12 | ErrorGraph — DFS |
| S13 | EnsembleRun |

Responsabilidades adicionales:

- VoteEngine.
- Ranking y selección.
- OddSketch.
- JaccardComparator.
- Congelamiento del ensamble.
- Evaluación de los ensambles.

### Responsabilidades compartidas

- Contrato y protocolo experimental.
- Integración de módulos.
- Verificación de invariantes.
- Pruebas de integración.
- Campaña experimental.
- Informe final.

Cada integrante conservará su implementación y evidencias individuales en su repositorio personal, con referencias a commits y SHA.

## 18. Reproducibilidad

Los comandos previstos para los hitos de implementación serán:

```bash
bash run.sh --input data/demo --output results/demo
bash test.sh --case S13
bash test.sh
bash benchmark.sh --profile principal --seeds data/seeds.csv --output results/principal.csv
bash benchmark.sh --profile cs166 --seeds data/seeds.csv --output results/cs166.csv
```

Las pruebas S01 a S13 serán invocables individualmente y devolverán códigos de salida comprobables.

El proyecto deberá poder reproducirse desde un clon limpio, sin depender de servicios externos.

## 19. Referencias

1. Mitzenmacher, M., Pagh, R. y Pham, N. (2014). Efficient Estimation for High Similarities Using Odd Sketches. https://www.rasmuspagh.net/papers/oddsketch.pdf

2. Broder, A. Z. (1997). On the Resemblance and Containment of Documents.

3. Stanford CS166 (2021). Suggested Project Topics. Handout 09, páginas 12, 14 y 15.

4. Morin, P. (2013). Open Data Structures (in Java). https://opendatastructures.org/

5. UCI Machine Learning Repository. Rice Cammeo and Osmancik. https://doi.org/10.24432/C5MW4Z