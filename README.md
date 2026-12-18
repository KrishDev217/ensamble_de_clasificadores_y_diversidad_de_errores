# ensamble_de_clasificadores_y_diversidad_de_errores
### Reparto explícito: 
Rol A (Semanas 1, 2, 4, 5, 8, 9, 10 + oráculo exacto de Jaccard) 

Rol B (Semanas 3, 6, 7, 11, 12, 13 + Odd Sketch) 


# Bitácora de Avance Individual — Rol A (Sofía Cumpa)

## Estado de Hitos
- **H1 (Contrato y Diseño):** Definición de contrato de integración, hipótesis y reparto de responsabilidades.
- **Paso 1 (Datos Sintéticos):** Implementación de `SyntheticDataGenerator.java` (regímenes Normal, Estructurado y Adversarial) y generación de muestra `data/demo`.
- **Paso 1.2 (Carga Externa):** Importador de *Rice Cammeo and Osmancik* (UCI) y documentación en `data/SOURCES.md`.
- **H2 (Módulo Individual):** Estructuras de datos (S01, S02, S04, S05, S08, S09, S10), clasificadores M1–M3 y oráculo exacto de Jaccard.
- **H3 (Integración y Piloto):** Conexión con módulo B, ejecución piloto y congelamiento de protocolo.

## Registro de Commits y Evidencias (SHA)

| Fecha | Hito / Semana | Descripción del logro | Archivo(s) clave | Commit SHA |
|---|---|---|---|---|
| 2026-12-02 | H1 | Primer commit e inicialización del repositorio personal | `README.md`, `contrato.md` | `304e2a6ab4ebd2e1179e7f37bcd5204b9749d0f8` |
| 2026-12-13 | Paso 1 / Datos | Reorganización de `src/data`, generador sintético y dataset `data/demo` | `src/data/SyntheticDataGenerator.java`, `data/demo/*` | *e405e73* |

SHA: 03eb7a0a0b0ec6a3f669ade110f3471cbe8bee7e
