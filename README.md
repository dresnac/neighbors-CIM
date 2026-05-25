# neighbors-cim

Implementación del módulo **5.3 Neighbors (CIM)** del Pedestrian Simulator.

Detecta los obstáculos visibles (otros agentes y paredes) de cada
agente dentro de un radio `rmax` usando el **Cell Index Method**. Lee
`walls.csv` (interfaz I19) y `agents.csv` (interfaz I16), produce
`neighbors.csv` (interfaz I16q hacia OM).

Ver `../DESIGN.md` y `../Docs/neighbors/ABOUT_NEIGHBORS_MODULE.md` para
el contrato completo.

---

## Estado actual

**Funciona end-to-end** desde CLI y desde IntelliJ con el ejemplo
incluido en `examples/`. Verificado manualmente contra cálculo a mano.

### Hecho

- [x] Esqueleto Maven (Java 17, `pom.xml`, packaging `jar` ejecutable).
- [x] Modelo del dominio (`Wall`, `Agent`, `Neighbor`, `NeighborType`)
      como records inmutables.
- [x] `Geometry`: AABB de un conjunto de paredes, distancia
      punto-segmento, intersección segmento–rectángulo (Liang-Barsky).
- [x] `Grid`: estructura espacial con `HashMap<CellKey, List>` dispersa,
      indexado de paredes (one-shot en init) y de agentes (por query),
      barrido 3×3 con clamping a los bordes (sin BC periódicas).
- [x] `Cim`: orquestador `init` + `query`. Reciprocidad agente↔agente
      iterando solo pares `j > i`. Deduplicación de paredes durante el
      barrido. Validación de `cellSize > rmax` estricta. Agentes fuera
      de AABB se ignoran con warning, no abortan.
- [x] I/O: `WallsReader`, `AgentsReader`, `NeighborsWriter`. Locale.US,
      separador `, `, header como pide el contrato.
- [x] `Main` con CLI: `--walls`, `--agents`, `--out`, `--rmax`,
      `--cell-size` opcional, códigos de salida diferenciados.
- [x] Ejemplo en `examples/` (recinto 10×10, 4 agentes, rmax=2.0).

### Pendiente / fuera de scope v1

- [ ] Tests automatizados (JUnit). Críticos cuando crezca el código:
      sobre todo `pointToSegmentDistance` y `segmentIntersectsRect`.
- [ ] Múltiples timesteps en un mismo archivo (hoy = un snapshot por
      invocación; `Cim` ya está pensado para reusarse llamando `query`
      N veces sin reindexar paredes).
- [ ] `rmax` por agente (vendrá vía I12 cuando integremos con OM).
- [ ] Optimizaciones: arrays 2D en lugar de HashMap, paralelismo.
- [ ] AABB derivado de agentes si no hay paredes (hoy aborta).

---

## Build

Desde la carpeta `neighbors-cim/`:

```bash
mvn package
```

Genera `target/neighbors-cim-0.1.0.jar` con manifest ejecutable.

---

## Ejecutar desde la terminal

```bash
java -jar target/neighbors-cim-0.1.0.jar \
  --walls=examples/walls.csv \
  --agents=examples/agents.csv \
  --out=examples/neighbors.csv \
  --rmax=2.0
```

### Argumentos

| Flag | Obligatorio | Descripción |
|---|---|---|
| `--walls=<path>` | sí | Ruta al CSV de paredes (I19). |
| `--agents=<path>` | sí | Ruta al CSV de agentes (I16, snapshot). |
| `--out=<path>` | sí | Ruta de salida (I16q). |
| `--rmax=<value>` | sí | Radio de interacción. |
| `--cell-size=<value>` | no | Tamaño de celda. Debe ser estrictamente mayor que `rmax`. Default: `rmax * (1 + 1e-6)`. |

### Códigos de salida

- `0` éxito
- `1` error de IO al escribir
- `2` error de lectura/parseo de los CSV de entrada
- `3` argumentos inválidos o inicialización inválida (p.ej. `walls.csv` vacío)

---

## Ejecutar desde IntelliJ IDEA

### 1. Abrir el proyecto

**File → Open** y seleccioná **`copia_sim/neighbors-cim`** (la carpeta
que contiene el `pom.xml`, no la carpeta padre). IntelliJ la reconoce
como proyecto Maven y descarga lo necesario; esperá a que termine el
indexing (barra de progreso abajo a la derecha).

Si el panel **Maven** no aparece a la derecha: **View → Tool Windows
→ Maven**. Si tampoco así: botón derecho sobre `pom.xml` →
**Add as Maven Project**.

### 2. Configurar el JDK

**File → Project Structure** (`⌘;`) → SDK = Java 17 o superior.
Si no tenés, *Add SDK → Download JDK* (cualquier vendor, ej.
Temurin 17).

### 3. Crear la Run Configuration

> Nota: si hacés click en el ▶ verde al lado de `public static void main`
> en `Main.java`, IntelliJ corre con una config temporal que **no se
> guarda en *Edit Configurations*** y no permite setear argumentos.
> Hay que crearla manualmente.

1. En la barra superior, abrí el dropdown a la izquierda del ▶ verde
   → **Edit Configurations…**
2. Botón **+** (esquina superior izquierda del diálogo) →
   **Application**.
3. Completá los campos:

   | Campo | Valor |
   |---|---|
   | **Name** | `Neighbors CIM` |
   | **JDK** | Java 17+ (el del paso 2) |
   | **Main class** | `ar.edu.itba.sds.neighbors.Main` |
   | **Program arguments** | `--walls=examples/walls.csv --agents=examples/agents.csv --out=examples/neighbors.csv --rmax=2.0` |
   | **Working directory** | ruta absoluta a `neighbors-cim/` (usá el ícono de carpeta) |
   | **Use classpath of module** | `neighbors-cim` |

4. **Apply → OK**.

### 4. Correr

El dropdown superior ahora muestra **Neighbors CIM**. Click en ▶
(o `⌃R` / `Shift+F10`). La salida queda en
`examples/neighbors.csv`.

### Cambiar el escenario

Editás `examples/walls.csv` o `examples/agents.csv` y volvés a darle
▶. No hay que recompilar — los CSV se leen en runtime.

### Debug

Poné un breakpoint dentro de `Cim.query()` (por ejemplo en el
`forEachAgentIn3x3` o en la línea donde se calcula la distancia) y
corré con el botón 🐞 en vez de ▶. Es la forma más rápida de inspeccionar
qué celdas se barren para cada agente.

### Troubleshooting

- **"Cannot resolve symbol" en imports o el ▶ verde no aparece** →
  panel Maven (lateral derecho) → click en **Reload All Maven Projects**
  (las dos flechas circulares).
- **Main class no autocompleta** → el módulo no está indexado. Reload
  Maven como arriba.
- **`src/main/java` aparece gris en lugar de azul** → botón derecho →
  **Mark Directory as → Sources Root**.

---

## Uso como librería

`Cim` se puede usar directamente desde otro módulo Java sin pasar por
archivos. Pensado para que OM lo invoque cada `dt` sin overhead de IO:

```java
// init (una sola vez al inicio de la simulación)
Cim cim = new Cim(walls, rmax, cellSize);

// por cada timestep
Map<Integer, List<Neighbor>> result = cim.query(agents);
```

`init` indexa las paredes una sola vez; cada `query` re-indexa solo los
agentes (O(N)) y barre la ventana 3×3.

---

## Layout

```
neighbors-cim/
├── pom.xml
├── README.md                  (este archivo)
├── examples/
│   ├── walls.csv              I19 de prueba (recinto 10x10)
│   ├── agents.csv             I16 de prueba (4 agentes)
│   └── neighbors.csv          generado al correr
└── src/main/java/ar/edu/itba/sds/neighbors/
    ├── Main.java              CLI
    ├── cim/
    │   ├── Cim.java           orquestador init + query
    │   └── Grid.java          estructura espacial (HashMap dispersa)
    ├── geom/
    │   └── Geometry.java      AABB, dist punto-segmento, segmento-rect
    ├── io/
    │   ├── WallsReader.java
    │   ├── AgentsReader.java
    │   └── NeighborsWriter.java
    └── model/
        ├── Wall.java          record
        ├── Agent.java         record
        ├── Neighbor.java      record
        └── NeighborType.java  enum AGENT | WALL
```
