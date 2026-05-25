# DESIGN — Módulo 5.3 Neighbors (CIM)

Documento de diseño previo a la implementación. **Requiere aprobación
explícita del usuario antes de codear.**

Referencias:
- `Docs/neighbors/ABOUT_NEIGHBORS_MODULE.md` — contrato del módulo
- `Docs/general/interface_contracts_Claude_v4.txt` — contratos globales del simulador

---

## 1. Qué construimos

Un ejecutable Java standalone que implementa el módulo `5.3 Neighbors (CIM)`
del Pedestrian Simulator. El módulo:

- **Consume** dos CSV: `walls.csv` (I19) y `agents.csv` (I16, snapshot).
- **Produce** un CSV: `neighbors.csv` (I16q hacia OM).
- **Algoritmo:** Cell Index Method sin condiciones periódicas, sobre la
  AABB de las paredes extendida por `rmax`, con `cellSize > rmax`.

### Scope

Incluido:
- Lectura/escritura de CSV con el formato exacto del contrato (`Locale.US`,
  `, ` como separador en escritura, tolerancia a espacios en lectura).
- Indexado one-shot de paredes en celdas.
- Indexado de agentes y cálculo de vecinos para **un único snapshot**.
- CLI con argumentos por flags (`--walls`, `--agents`, `--out`, `--rmax`,
  opcional `--cell-size`).
- Reciprocidad agente↔agente, deduplicación de paredes y ordenamiento
  según el contrato.

Fuera de scope (v1):
- Múltiples timesteps en un mismo archivo (SL llamará al módulo cada `dt`).
- `rmax` por agente (vendrá de I12 cuando se integre con OM).
- Paralelismo / optimizaciones de bajo nivel.
- Condiciones de contorno periódicas.
- Tests automatizados (queda para una iteración posterior).
- Visualización.

---

## 2. Arquitectura

Capas, de afuera hacia adentro:

```
                       ┌─────────────────┐
                       │      Main       │  (CLI: parseo de args)
                       └────────┬────────┘
                                │
              ┌─────────────────┼─────────────────┐
              ▼                 ▼                 ▼
     ┌──────────────┐  ┌──────────────┐  ┌──────────────┐
     │ WallsReader  │  │ AgentsReader │  │ Neighbors    │
     │   (I19 in)   │  │  (I16 in)    │  │  Writer      │
     │              │  │              │  │  (I16q out)  │
     └──────┬───────┘  └──────┬───────┘  └──────▲───────┘
            │                 │                 │
            ▼                 ▼                 │
     ┌─────────────────────────────────┐        │
     │              Cim                │────────┘
     │  init(walls, rmax, cellSize?)   │
     │  query(agents) -> neighbors      │
     └──────────────┬──────────────────┘
                    │
            ┌───────┴────────┐
            ▼                ▼
       ┌────────┐      ┌──────────┐
       │  Grid  │      │ Geometry │  (point-segment distance,
       │        │      │          │   segment-cells, AABB)
       └────────┘      └──────────┘
```

**Responsabilidades:**

- **`Main`** — punto de entrada CLI. Parseo de argumentos, orquestación
  (read → init → query → write), manejo de errores de IO. Nada más.
- **`io.WallsReader` / `AgentsReader` / `NeighborsWriter`** — únicas
  clases que tocan archivos. Convierten entre filas CSV y objetos de
  dominio. El resto del código no sabe que existe el filesystem.
- **`cim.Cim`** — orquestador del algoritmo. Construye el `Grid`,
  indexa paredes en `init()`, y resuelve la query en `query()`.
- **`cim.Grid`** — estructura espacial. Conoce AABB, `cellSize`, número
  de celdas, y guarda dos índices: paredes (estático tras init) y
  agentes (poblado al inicio de cada query). Provee conversión
  `(x,y) → (i,j)` y barrido de la ventana 3×3.
- **`geom.Geometry`** — funciones puras: AABB de un conjunto de paredes,
  distancia punto-segmento, intersección segmento↔rectángulo (para saber
  qué celdas atraviesa una pared).
- **`model.*`** — entidades inmutables (`Wall`, `Agent`, `Neighbor`,
  `NeighborType`).

**Decisiones de diseño que se desprenden:**

1. **Single-snapshot por invocación.** El programa procesa un único par
   `(walls.csv, agents.csv)` y emite un `neighbors.csv`. SL invocará al
   módulo (o consumirá la clase `Cim` como librería) cada `dt`. La clase
   `Cim` ya está pensada para reusarse: `init` se ejecuta una vez,
   `query` se puede llamar N veces con distintos `agents`.

2. **El paquete es a la vez ejecutable y librería.** `Main` es solo un
   wrapper. La clase `Cim` puede importarse directamente desde otros
   módulos (OM/SL) si el equipo de integración lo prefiere, sin pasar
   por archivos.

---

## 3. Modelos de datos

Entidades inmutables (Java records):

```java
record Wall(int id, double x1, double y1, double x2, double y2) {}

record Agent(int id, double x, double y,
             double vx, double vy, double radius) {}

enum NeighborType { AGENT, WALL }

record Neighbor(int agentId, NeighborType type,
                int neighborId, double distance) {}
```

Estructuras internas del `Grid`:

```java
// Identidad de celda: par (i, j) con i columna, j fila, base 0.
record CellKey(int i, int j) {}

// Índices dispersos (HashMap) — la mayoría de las celdas estarán vacías
// cuando la AABB es grande respecto a la densidad de agentes.
Map<CellKey, List<Integer>> wallsByCell;   // wall ids
Map<CellKey, List<Integer>> agentsByCell;  // agent indices (no ids)
```

**`vx, vy` se ignoran** para el cálculo de vecinos pero se parsean y
preservan para mantener el archivo autocontenido para debug (lo dice
el contrato).

---

## 4. Interfaces y contratos

### 4.1 Entrada — `walls.csv` (I19)

```csv
x1, y1, z1, x2, y2, z2
0.0, 0.0, 0.0, 23.5, 0.0, 0.0
35.0, 20.0, 0.0, 35.0, 6.0, 0.0
```

- Una fila por segmento. `z` se ignora.
- `id` = índice de fila (0-based, excluyendo header).
- Lector tolerante a espacios alrededor de los campos.
- Validación mínima: si una fila no parsea, error con número de línea.

### 4.2 Entrada — `agents.csv` (I16)

```csv
id, x, y, vx, vy, radius
0, 1.0, 1.0, 0.5, 0.0, 0.25
```

- Una fila por agente.
- `id`: entero único.
- Validación: `id` único, `radius >= 0`. Si falla, error con línea.

### 4.3 Salida — `neighbors.csv` (I16q)

```csv
agent_id, neighbor_type, neighbor_id, distance
0, AGENT, 1, 0.538516
0, WALL, 0, 1.000000
1, AGENT, 0, 0.538516
```

**Convenciones que respetamos al pie de la letra:**

- `neighbor_type ∈ {AGENT, WALL}`.
- `distance`:
  - `AGENT`: centro-a-centro.
  - `WALL`: distancia punto-segmento (centro del agente al segmento).
- Filtro: intervalo **cerrado**, `distance ≤ rmax`.
- Orden: por `agent_id` (ascendente, según orden de entrada de agents),
  y dentro de cada agente por `distance` ascendente.
- **Reciprocidad:** cada par agente↔agente aparece dos veces (A,B y B,A).
- Agentes sin vecinos no aparecen en la salida.
- Escritura con `Locale.US` y separador `, `.

### 4.4 CLI

```
java -jar neighbors-cim.jar \
  --walls=path/to/walls.csv \
  --agents=path/to/agents.csv \
  --out=path/to/neighbors.csv \
  --rmax=2.0 \
  [--cell-size=2.5]
```

- `--rmax` obligatorio.
- `--cell-size` opcional. Si se omite, se deriva como `rmax * (1 + ε)`
  con `ε = 1e-6`. Si se provee, se valida `cellSize > rmax` o se aborta
  con mensaje claro.
- Códigos de salida: `0` ok, `1` error de IO, `2` error de parseo,
  `3` error de validación de parámetros.

---

## 5. Decisiones técnicas

| Decisión | Elección | Por qué |
|---|---|---|
| Lenguaje | Java 17+ | Consistente con el resto del simulador (`Locale.US`, `.jar` en `.gitignore`) y con TPs previos de SDS. |
| Build | Maven | Estructura estándar, dependency management explícito, soporte nativo en IntelliJ. |
| Dependencias runtime | **Ninguna** | El parseo CSV es trivial; agregar una librería sería overkill y suma fricción a la integración con el repo del equipo. Solo `java.*`. |
| Estructura física | `src/main/java/ar/edu/itba/sds/neighbors/...` | Convención ITBA estándar. |
| Java records vs clases | Records | Inmutabilidad gratis, equals/hashCode/toString automáticos, intención clara. |
| `cellSize` default | `rmax * (1 + 1e-6)` | Garantiza `> rmax` sin inflar la grilla. El usuario puede sobrescribir. |
| Indexado de paredes en celdas | Bbox del segmento + test segmento↔rectángulo por celda | Simple, correcto, suficiente para el tamaño de problema. Si fuera cuello de botella se cambia a DDA después. |
| Estructura del grid | `HashMap<CellKey, List<Integer>>` dispersa | Memoria proporcional a la ocupación, no a `nCols × nRows`. La AABB extendida puede ser amplia y la mayoría de las celdas estarán vacías. |
| Ventana de vecindad | 3×3 (la celda del agente más sus 8 vecinas) | Correcto siempre que `cellSize > rmax`. Sin condiciones periódicas: clampear índices a los límites del grid. |
| Dedup de paredes | `Set<Integer>` por agente durante el barrido 3×3 | Una pared puede estar indexada en varias celdas. Deduplicar al consumir, no al indexar (más simple). |
| Reciprocidad de agentes | Iterar pares ordenados (i < j) y emitir A→B y B→A | Evita doble cómputo de distancia y mantiene la salida consistente con el contrato. |
| Orden final | Acumular por agente → ordenar lista por `distance` → escribir en orden de `agent_id` de entrada | Cumple el contrato sin ordenes anidados raros. |

### Estructura de carpetas propuesta

```
copia_sim/
├── DESIGN.md
├── Docs/                          # docs copiados como referencia
│   ├── general/
│   └── neighbors/
└── neighbors-cim/                 # proyecto Maven
    ├── pom.xml
    ├── README.md                  # cómo compilar y correr
    └── src/main/java/ar/edu/itba/sds/neighbors/
        ├── Main.java
        ├── cim/
        │   ├── Cim.java
        │   └── Grid.java
        ├── geom/
        │   └── Geometry.java
        ├── io/
        │   ├── WallsReader.java
        │   ├── AgentsReader.java
        │   └── NeighborsWriter.java
        └── model/
            ├── Wall.java
            ├── Agent.java
            ├── Neighbor.java
            └── NeighborType.java
```

Más un `examples/` chico con un `walls.csv` y `agents.csv` de prueba
para correr a mano.

---

## 6. Riesgos y partes difíciles

1. **Distancia punto-segmento.** Es la pieza más fácil de implementar mal
   (proyección fuera del segmento, división por cero si el segmento es
   degenerado). Sin tests al inicio, hay que ser muy cuidadoso al
   escribirla — uso fórmula vectorial con clamping de `t` a `[0,1]` y
   chequeo explícito de segmento degenerado (`x1==x2 && y1==y2`).

2. **Indexado de paredes en celdas.** Si una pared cruza la grilla en
   diagonal, debe quedar indexada en todas las celdas que intersecta.
   Voy con la solución segura: iterar el bbox del segmento y testear
   segmento↔rectángulo por celda con el algoritmo de Liang-Barsky. Es
   O(bbox-cells) por pared en init y se hace una sola vez.

3. **Reciprocidad sin doble cómputo.** Tentación de emitir A→B al ver
   B desde A y dejar que B→A salga cuando se procese B — pero con CIM
   se barre cada par dos veces (una desde la celda de A, otra desde la
   de B). Mitigación: en el barrido 3×3 considerar solo `j > i` para
   pares de agentes y emitir las dos direcciones manualmente.

4. **`cellSize > rmax` estricto.** Si alguien pasa `cellSize == rmax`, el
   algoritmo es incorrecto en casos borde (un agente exactamente en el
   borde de su celda con un vecino exactamente en el borde opuesto de
   una celda 4-vecina). Validación al construir `Grid`: `cellSize > rmax`
   o abortar.

5. **Agentes fuera del AABB.** En un recinto cerrado bien definido no
   debería pasar. Decisión: si un agente cae fuera de la grilla
   extendida, **no se le calculan vecinos** (no aparece en la salida) y
   se loguea una advertencia por stderr. No abortamos para que un único
   agente mal posicionado no rompa toda la corrida.

6. **Sin paredes (caso degenerado).** El AABB se calcula solo sobre
   paredes. Si no hay paredes, no hay AABB. Decisión: para v1
   **requerir al menos 1 pared** y abortar con mensaje claro si
   `walls.csv` está vacío. Si OM necesita correr "solo agentes" lo
   resolvemos en una versión posterior derivando el AABB de los agentes.

7. **Performance.** Para problemas chicos (cientos de agentes, decenas
   de paredes) cualquier implementación razonable alcanza. Si el equipo
   apunta a miles de agentes, las primitivas a optimizar primero son
   (a) cambiar `HashMap<CellKey, List>` por arrays 2D si la AABB no es
   demasiado grande, y (b) precomputar la celda de cada agente en un
   array paralelo. Lo dejo para una v2 cuando haya un benchmark real.

---

## 7. Plan de implementación (post-aprobación)

Si aprobás este diseño, voy a implementar en este orden:

1. Esqueleto Maven y package layout (`pom.xml`, carpetas vacías).
2. Modelo (`Wall`, `Agent`, `Neighbor`, `NeighborType`).
3. `Geometry` — AABB, distancia punto-segmento, segmento↔rectángulo.
4. `Grid` — constructor desde AABB+rmax, `cellOf(x,y)`, indexado de paredes y agentes, barrido 3×3.
5. `Cim` — orquestador `init` + `query`, con reciprocidad y dedup.
6. I/O: `WallsReader`, `AgentsReader`, `NeighborsWriter`.
7. `Main` — CLI, errores, códigos de salida.
8. `README.md` con instrucciones de build/run y un `examples/` mínimo.

No empiezo hasta que digas "OK" / "dale" / aprobación explícita.
