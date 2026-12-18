# Fuentes de Datos — Carga Externa Independiente

## 1. Identificación de la fuente
- **Nombre del dataset:** Rice (Cammeo and Osmancik)
- **Repositorio:** UCI Machine Learning Repository
- **Enlace oficial:** https://archive.ics.uci.edu/dataset/545/rice+cammeo+and+osmancik
- **DOI:** https://doi.org/10.24432/C5MW4Z
- **Archivo original:** `Rice_Cammeo_Osmancik.arff`
- **Responsable de adaptación:** Sofía Cumpa 

## 2. Licencia y uso
Uso académico autorizado bajo la licencia publicada en el repositorio UCI (CC BY 4.0). No contiene datos personales ni clínicos. No se redistribuyen archivos pesados en el repositorio si exceden los límites; se documenta el procedimiento de adquisición y su verificación por hash SHA-256.

## 3. Procedimiento de adquisición
1. Descargar el archivo `Rice_Cammeo_Osmancik.arff` desde la página oficial de UCI.
2. Verificar la integridad mediante SHA-256 y registrar la huella en `data/SHA256SUMS.txt`.
3. Ejecutar el importador en Java para transformar el `.arff` a `examples.csv` y `groups.csv` respetando el contrato del proyecto.

## 4. Mapeo de campos (Adaptación al contrato)
| Campo original (.arff) | Campo interno (`examples.csv`) | Tipo / Restricción |
|---|---|---|
| *(generado)* | `id` | Entero positivo y único |
| `Area` | `x1` | Double finito |
| `Perimeter` | `x2` | Double finito |
| `Eccentricity` | `x3` | Double finito |
| `Class`: `Cammeo` | `y = 0` | Binario |
| `Class`: `Osmancik` | `y = 1` | Binario |
| *(asignado estratificado)* | `split` | `train` (60%), `validation` (20%), `test` (20%) |

## 5. Política de particiones y grupos
- Cada fila independiente recibe su propio `group_id` en `groups.csv`.
- Cualquier fila duplicada en atributos (`x1, x2, x3`) se agrupa bajo el mismo `group_id` para garantizar que no se mezcle entre `train`, `validation` y `test`.
- Los umbrales de `M1`, `M2` y `M3` se calibran exclusivamente con `train`; la selección del ensamble ocurre en `validation`; `test` permanece congelado para la evaluación final.
