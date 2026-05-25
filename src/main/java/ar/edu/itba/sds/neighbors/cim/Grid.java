package ar.edu.itba.sds.neighbors.cim;

import ar.edu.itba.sds.neighbors.geom.Geometry;
import ar.edu.itba.sds.neighbors.model.Wall;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;

public class Grid {

    private final double xMin, yMin, xMax, yMax;
    private final double cellSize;
    private final int nCols, nRows;

    private final Map<Long, List<Integer>> wallsByCell = new HashMap<>();
    private final Map<Long, List<Integer>> agentsByCell = new HashMap<>();

    public Grid(Geometry.Aabb aabb, double cellSize) {
        this.xMin = aabb.xMin();
        this.yMin = aabb.yMin();
        this.xMax = aabb.xMax();
        this.yMax = aabb.yMax();
        this.cellSize = cellSize;
        this.nCols = Math.max(1, (int) Math.ceil((xMax - xMin) / cellSize));
        this.nRows = Math.max(1, (int) Math.ceil((yMax - yMin) / cellSize));
    }

    public int nCols() { return nCols; }
    public int nRows() { return nRows; }
    public double cellSize() { return cellSize; }

    private static long key(int i, int j) {
        return ((long) i << 32) | (j & 0xffffffffL);
    }

    public int col(double x) {
        int i = (int) Math.floor((x - xMin) / cellSize);
        if (i == nCols) i = nCols - 1;
        return i;
    }

    public int row(double y) {
        int j = (int) Math.floor((y - yMin) / cellSize);
        if (j == nRows) j = nRows - 1;
        return j;
    }

    public boolean inside(int i, int j) {
        return i >= 0 && i < nCols && j >= 0 && j < nRows;
    }

    public boolean insideXY(double x, double y) {
        return x >= xMin && x <= xMax && y >= yMin && y <= yMax;
    }

    public void indexWalls(List<Wall> walls) {
        wallsByCell.clear();
        for (Wall w : walls) {
            double wxMin = Math.min(w.x1(), w.x2());
            double wxMax = Math.max(w.x1(), w.x2());
            double wyMin = Math.min(w.y1(), w.y2());
            double wyMax = Math.max(w.y1(), w.y2());

            int iMin = Math.max(0, (int) Math.floor((wxMin - xMin) / cellSize));
            int iMax = Math.min(nCols - 1, (int) Math.floor((wxMax - xMin) / cellSize));
            int jMin = Math.max(0, (int) Math.floor((wyMin - yMin) / cellSize));
            int jMax = Math.min(nRows - 1, (int) Math.floor((wyMax - yMin) / cellSize));

            for (int i = iMin; i <= iMax; i++) {
                for (int j = jMin; j <= jMax; j++) {
                    double cxMin = xMin + i * cellSize;
                    double cyMin = yMin + j * cellSize;
                    double cxMax = cxMin + cellSize;
                    double cyMax = cyMin + cellSize;
                    if (Geometry.segmentIntersectsRect(w.x1(), w.y1(), w.x2(), w.y2(),
                            cxMin, cyMin, cxMax, cyMax)) {
                        wallsByCell.computeIfAbsent(key(i, j), k -> new ArrayList<>()).add(w.id());
                    }
                }
            }
        }
    }

    public void clearAgents() {
        agentsByCell.clear();
    }

    public void indexAgent(int agentIndex, double x, double y) {
        int i = col(x);
        int j = row(y);
        agentsByCell.computeIfAbsent(key(i, j), k -> new ArrayList<>()).add(agentIndex);
    }

    public void forEachAgentIn3x3(int ci, int cj, IntConsumer consumer) {
        for (int di = -1; di <= 1; di++) {
            for (int dj = -1; dj <= 1; dj++) {
                int i = ci + di;
                int j = cj + dj;
                if (!inside(i, j)) continue;
                List<Integer> bucket = agentsByCell.get(key(i, j));
                if (bucket == null) continue;
                for (int idx : bucket) consumer.accept(idx);
            }
        }
    }

    public void forEachWallIn3x3(int ci, int cj, IntConsumer consumer) {
        for (int di = -1; di <= 1; di++) {
            for (int dj = -1; dj <= 1; dj++) {
                int i = ci + di;
                int j = cj + dj;
                if (!inside(i, j)) continue;
                List<Integer> bucket = wallsByCell.get(key(i, j));
                if (bucket == null) continue;
                for (int wid : bucket) consumer.accept(wid);
            }
        }
    }
}
