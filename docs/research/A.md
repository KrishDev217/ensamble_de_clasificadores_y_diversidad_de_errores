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

Odd Sketch: Es una estructura de datos probabilística (un arreglo compacto de $n$ bits inicializado en ceros) propuesta por Mitzenmacher, Pagh y Pham (2014) para estimar de forma muy rápida y con poca memoria la similitud de Jaccard entre dos conjuntos, diseñada específicamente para destacar cuando la similitud es alta ($J$ cercano a 1). 
