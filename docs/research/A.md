Machine Learning Ensamble: Es combinar varios modelos simples ("votantes") para tomar una decisión conjunta, en lugar de confiar en un solo modelo. 

CS166: Es el código del curso avanzado de Estructuras de Datos de la universidad de Stanford. 

Elegir votantes por diversidad de conjuntos de error: En el conjunto de validación, anotas qué filas falló cada modelo (su "conjunto de errores"). Si 2 modelos fallan exactamente en las mismas filas, juntarlos no sirve de nada. Si fallan en filas distintas (alta diversidad / baja similitud de Jaccard), se complementan y al votar corrigen los errores del otro. 

Macro-F1: Es una métrica para evaluar qué tan bien clasifica el sistema cuando las clases están desbalanceadas (por ejemplo, muchos 0 y pocos 1). Calculas el puntaje F1 (promedio armónico entre precisión y recall) por separado para la clase 0 y para la clase 1, y luego sacas el promedio simple de ambos: macro-F1 = (F1_0 + F1_1)/2. 

Voto Uniforme: Es el método base (baseline) más simple. Todos los modelos tienen el mismo peso (1 voto cada uno) y gana lo que diga la mayoría. 

Índice de Jaccard: El EXACTO mide qué tanto se parecen 2 conjuntos de errores. J(A, B) = |A∩B|/|A∪B|. Como comparar listas grandes de errores gasta memoria y tiempo, el Jaccard APROXIMADO (usando Odd Sketches) comprime cada conjunto de errores en un arreglo pequeño de bits mediante funciones hash para estimar esa similitud muy rápido y con poca memoria. 

Semilla (seed): Un número fijo que alimenta al generador de números aleatorios para que las particiones (train, validation, test) y los datos sintéticos salgan exactamente iguales cada vez que ejecutas el programa. 

Congelar entrenamiento: Dejar fijos los parámetros aprendidos de train y la selección hecha en validation antes de tocar test. Está prohibido volver a ajustar umbrales o pesos después de ver los resultados en test. 

Calibrar el régimen de un sketch: Un Sketch (como Odd Sketch) tiene un tamaño fijo en bits (m). Si los conjuntos de errores son enormes respecto a m, todos los bits se llenan y el estimador falla ("saturación"). Calibrar el régimen significa elegir en validación cuántos bits (m) usar y en qué rango de tamaños / similitudes funciona bien antes de aplicar el respaldo exacto. 

CSV: Archivo de texto plano (Comma-Separated Values) donde cada línea es una fila de tabla y las columnas se separan por comas (Ejemplo: id, x1, x2, x3, y, split). 

Odd Sketch: Es una herramienta de compresión (un arreglo diminuto de ceros y unos) que sirve para calcular de forma ultrarrápida y con muy poca memoria qué tanto se parecen los errores de dos modelos. 

## Resumen del Proyecto

El objetivo es determinar qué estrategia de ensamble clasifica mejor: **Voto Uniforme** (donde los 3 modelos votan por igual) o **Selección por Diversidad** (donde se elige el par de modelos que no cometa los mismos errores en validación, logrando que se complementen y sean útiles).

Para medir qué tan similares son los conjuntos de errores entre dos modelos se utiliza el **Índice de Jaccard** (tanto en su versión exacta como aproximada). Para el cálculo aproximado se implementa la extensión **Odd Sketch**: los errores de cada modelo pasan por funciones hash y se comprimen en una tira compacta de ceros y unos. Al cruzar ambas tiras bit a bit (mediante `XOR`), los errores en común se cancelan (dando `0`) y la cantidad de `1` sobrantes permite estimar rápidamente su similitud.

Dado que el estimador falla si la tira se llena demasiado (saturación), en validación se **calibra el régimen del sketch** definiendo la cantidad óptima de bits a utilizar y las condiciones para activar el respaldo exacto. Finalmente, una vez elegidos los votantes, se **congela el entrenamiento** y se evalúa el rendimiento en el conjunto de *test* mediante la métrica **Macro-F1**, comprobando si elegir por diversidad supera al voto uniforme.
