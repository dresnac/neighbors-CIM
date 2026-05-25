package ar.edu.itba.sds.neighbors.cim;

import ar.edu.itba.sds.neighbors.geom.Geometry;
import ar.edu.itba.sds.neighbors.model.Agent;
import ar.edu.itba.sds.neighbors.model.Neighbor;
import ar.edu.itba.sds.neighbors.model.NeighborType;
import ar.edu.itba.sds.neighbors.model.Wall;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class Cim {

    private final double rmax;
    private final Grid grid;
    private final List<Wall> walls;
    private final Map<Integer, Wall> wallById;

    public Cim(List<Wall> walls, double rmax, double cellSize) {
        if (walls.isEmpty()) {
            throw new IllegalArgumentException(
                    "CIM requires at least one wall to build the AABB");
        }
        if (!(rmax > 0)) {
            throw new IllegalArgumentException("rmax must be positive (got " + rmax + ")");
        }
        if (!(cellSize > rmax)) {
            throw new IllegalArgumentException(
                    "cellSize must be strictly greater than rmax (got cellSize="
                            + cellSize + ", rmax=" + rmax + ")");
        }
        this.rmax = rmax;
        this.walls = List.copyOf(walls);
        this.wallById = new HashMap<>();
        for (Wall w : this.walls) wallById.put(w.id(), w);

        Geometry.Aabb aabb = Geometry.aabbOf(this.walls).expanded(rmax);
        this.grid = new Grid(aabb, cellSize);
        this.grid.indexWalls(this.walls);
    }

    public Map<Integer, List<Neighbor>> query(List<Agent> agents) {
        grid.clearAgents();

        List<Integer> validIndices = new ArrayList<>();
        for (int idx = 0; idx < agents.size(); idx++) {
            Agent a = agents.get(idx);
            if (!grid.insideXY(a.x(), a.y())) {
                System.err.println("WARN: agent id=" + a.id()
                        + " at (" + a.x() + "," + a.y()
                        + ") is outside the grid AABB; skipping");
                continue;
            }
            grid.indexAgent(idx, a.x(), a.y());
            validIndices.add(idx);
        }

        Map<Integer, List<Neighbor>> result = new HashMap<>();

        for (int idx : validIndices) {
            Agent a = agents.get(idx);
            int ci = grid.col(a.x());
            int cj = grid.row(a.y());

            grid.forEachAgentIn3x3(ci, cj, otherIdx -> {
                if (otherIdx <= idx) return;
                Agent b = agents.get(otherIdx);
                double dx = a.x() - b.x();
                double dy = a.y() - b.y();
                double d = Math.sqrt(dx * dx + dy * dy);
                if (d <= rmax) {
                    result.computeIfAbsent(a.id(), k -> new ArrayList<>())
                            .add(new Neighbor(a.id(), NeighborType.AGENT, b.id(), d));
                    result.computeIfAbsent(b.id(), k -> new ArrayList<>())
                            .add(new Neighbor(b.id(), NeighborType.AGENT, a.id(), d));
                }
            });

            Set<Integer> seenWalls = new HashSet<>();
            grid.forEachWallIn3x3(ci, cj, wallId -> {
                if (!seenWalls.add(wallId)) return;
                Wall w = wallById.get(wallId);
                double d = Geometry.pointToSegmentDistance(a.x(), a.y(),
                        w.x1(), w.y1(), w.x2(), w.y2());
                if (d <= rmax) {
                    result.computeIfAbsent(a.id(), k -> new ArrayList<>())
                            .add(new Neighbor(a.id(), NeighborType.WALL, w.id(), d));
                }
            });
        }

        for (List<Neighbor> list : result.values()) {
            list.sort(Comparator.comparingDouble(Neighbor::distance));
        }

        return result;
    }
}
