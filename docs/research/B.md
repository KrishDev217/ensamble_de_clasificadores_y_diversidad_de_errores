# Ficha de investigación B: Odd Sketches (CS166, Handout 09, p. 15)

## Lectura verificable

Mitzenmacher, Pagh y Pham (2014), Efficient Estimation for High Similarities Using Odd Sketches, WWW '14, pp. 109-118. https://rasmuspagh.net/papers/oddsketch.pdf — DOI 10.1145/2566486.2568017.
Broder (1997), On the Resemblance and Containment of Documents. Aporta la definición de semejanza (Jaccard) y el muestreo mediante minhash: J(A,B) = Pr[min(π(A)) = min(π(B))] para una permutación aleatoria π.

## Qué se implementó (artefacto propio)

- src/OddSketch.java: firma MinHash de k funciones (hash de mezcla de 64 bits con una sal por función) y vector de nBits bits donde cada par (i, minhash_i) voltea un bit.
- src/JaccardComparator.java: compara Jaccard exacto frente al estimado y usa respaldo exacto registrado (motivos VACIO, SATURADO, FUERA_REGIMEN).
- Prueba: test/TestJaccardComparator.java.

## Afirmación de la fuente

**Lema 1 (§2.1):** `odd(S1) ⊕ odd(S2) = odd(S1 Δ S2)`. Cada elemento voltea el bit `h(x)`; lo que está en ambos conjuntos
voltea el mismo bit dos veces y se cancela, así que el XOR solo conserva la diferencia simétrica.

**Estimación del tamaño (§2.2.1, ec. 2):** si `m` elementos caen en `n` bits y `z` bits quedan en 1, entonces
`m̂ = −(n/2) · ln(1 − 2z/n)`. Sale de que la probabilidad de que un bit quede en 1 es `(1 − e^(−2m/n)) / 2` (aproximación de
Poisson); se iguala `z/n` a esa probabilidad y se despeja `m`.

**Estimación de Jaccard (§2.2.2):** aplicado a las firmas minhash, `E|S1 Δ S2| = 2k(1 − J)`, y por tanto
`Ĵ = 1 − |S1 Δ S2|^ / (2k) = 1 + (n / 4k) · ln(1 − 2z/n)`.

**Ejemplo numérico:** con `n = 128`, `k = 16` y `z = 20` bits en 1 en el XOR: `m̂ = −64 · ln(1 − 40/128) = 23.98` y
`Ĵ = 1 − 23.98 / 32 = 0.25`.

## Supuestos y condiciones de uso

- **Supuestos del paper:** la función `h` se supone completamente aleatoria y las permutaciones del minhash,
  independientes. Mi implementación las aproxima con hashes de mezcla de 64 bits (SplitMix64) y una sal por función.
  Con un hash lineal `a·x + b mod p` y ids consecutivos la estimación salió sesgada (J real 0.82, media estimada 0.75 en
  20 semillas) [COMPLETAR: enlaza el CSV o la prueba que lo muestra].
- **Condición de validez:** el logaritmo exige `z < n/2`. El estimador se amplifica cerca de 1/2 porque la derivada
  `f'(x) = n / (1 − 2x)` crece sin límite. El paper pide parámetros con la fracción de unos acotada lejos de 1/2: con
  probabilidad alta `z/n < 0.4`, y la mejor precisión se observa con aproximadamente 30 % de unos (§2.4 y §3.1).
- **Elección de `k` (§3.1):** el error mínimo se obtiene con `α = 2k(1 − J₀)/n ≈ 1/2`, es decir `k = n / (4 (1 − J₀))`
  para una similitud objetivo `J₀`.
- **Régimen de uso:** el sketch está pensado para similitud alta; el paper reporta ventaja sobre b-bit minwise hashing
  para `J ≥ 0.8` (§3.2).
- **Decisiones de diseño propias:** declaro saturación con `z/n ≥ maxFill = 0.45` (más permisivo que el 0.4 del paper)
  y, en vez de estimar `J = 0` cuando `z/n > 1/2` como sugiere el paper, uso el Jaccard exacto como respaldo y lo registro.
  Un conjunto vacío no tiene firma minhash: se usa el contrato exacto.

## Caso nuevo para la defensa

Dos modelos con 60 errores cada uno y `J = 0.1` (alta diversidad, justo lo que busca la selección). Es el régimen contrario
al de diseño del Odd Sketch. Con las 5 semillas del equipo el error medio fue 0.217 (128 bits, k = 16) y 0.077
(512 bits, k = 64); con 50 semillas el error medio en 128 bits y k = 16 baja a 0.093, lo que muestra que 5 semillas dan
una estimación ruidosa. Con 128 bits y k = 64 el sketch se satura en 14 de 50 corridas y se usa el respaldo exacto.

## Resultados reproducibles

Comandos (desde la raíz del repositorio, con JDK 17):

```bash
bash benchmark.sh --profile cs166 --seeds data/seeds.csv --output results/cs166_overlap.csv
javac --release 17 -encoding UTF-8 -d build src/*.java && java -cp build BarridoK > results/cs166_barrido_k.csv
```

**Solapamiento conocido, 5 semillas (42, 123, 256, 512, 1024)** — `results/cs166_overlap.csv`, error absoluto medio de Jaccard:

| J objetivo | 128 bits, k = 16 | 512 bits, k = 64 |
|---|---|---|
| 0.1 | 0.217 | 0.077 |
| 0.5 | 0.084 | 0.051 |
| 0.9 | 0.045 | 0.026 |

Sin saturaciones ni respaldos en estas corridas.

**Barrido de `k`, 50 semillas** — `results/cs166_barrido_k.csv`:

| n (bits) | J | k = 16 | k = 64 | k según el paper `n/(4(1−J))` |
|---|---|---|---|---|
| 128 | 0.1 | 0.093 | 0.111 (14/50 saturaciones) | 0.104 (k = 36) |
| 128 | 0.9 | 0.057 | 0.031 | 0.020 (k = 320) |
| 512 | 0.1 | 0.076 | 0.052 | 0.059 (k = 142) |
| 512 | 0.9 | 0.056 | 0.028 | 0.009 (k = 1280) |

Lectura: a similitud alta, usar el `k` que recomienda el paper reduce claramente el error (de 0.028 a 0.009 con 512 bits y
J = 0.9). A similitud baja no mejora, coherente con que el método se diseñó para `J` alto. Con `k` grande y pocos bits el
sketch se satura y se recurre al respaldo exacto, lo que muestra la condición `z < n/2` en acción.

[COMPLETAR si dispones del CSV de A: resultados de los escenarios C1 y C2 del repositorio integrado, con el SHA del
repositorio y el comando que los genera. Si no, no los incluyas.]

## Limitaciones

- El error crece cuando la similitud es baja, que es el régimen donde la selección por diversidad más lo necesita; con
  pocos bits el par elegido puede cambiar frente al Jaccard exacto.
- Las comparaciones usan conjuntos de errores sintéticos de 60 elementos con solapamiento conocido; no sustituyen la
  evaluación con la carga externa aprobada.
- `maxFill = 0.45` es provisional; el paper recomienda 0.4 o menos. Pendiente: probar 0.4 y 0.3.
