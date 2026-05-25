package ar.edu.itba.sds.neighbors.geom;

import ar.edu.itba.sds.neighbors.model.Wall;

import java.util.List;

public final class Geometry {

    private Geometry() {}

    public record Aabb(double xMin, double yMin, double xMax, double yMax) {
        public Aabb expanded(double pad) {
            return new Aabb(xMin - pad, yMin - pad, xMax + pad, yMax + pad);
        }
    }

    public static Aabb aabbOf(List<Wall> walls) {
        if (walls.isEmpty()) {
            throw new IllegalArgumentException("Cannot compute AABB from empty wall list");
        }
        double xMin = Double.POSITIVE_INFINITY, yMin = Double.POSITIVE_INFINITY;
        double xMax = Double.NEGATIVE_INFINITY, yMax = Double.NEGATIVE_INFINITY;
        for (Wall w : walls) {
            xMin = Math.min(xMin, Math.min(w.x1(), w.x2()));
            yMin = Math.min(yMin, Math.min(w.y1(), w.y2()));
            xMax = Math.max(xMax, Math.max(w.x1(), w.x2()));
            yMax = Math.max(yMax, Math.max(w.y1(), w.y2()));
        }
        return new Aabb(xMin, yMin, xMax, yMax);
    }

    public static double pointToSegmentDistance(double px, double py,
                                                double x1, double y1,
                                                double x2, double y2) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double len2 = dx * dx + dy * dy;
        double t;
        if (len2 == 0.0) {
            t = 0.0;
        } else {
            t = ((px - x1) * dx + (py - y1) * dy) / len2;
            if (t < 0.0) t = 0.0;
            else if (t > 1.0) t = 1.0;
        }
        double cx = x1 + t * dx;
        double cy = y1 + t * dy;
        double ex = px - cx;
        double ey = py - cy;
        return Math.sqrt(ex * ex + ey * ey);
    }

    public static boolean segmentIntersectsRect(double x1, double y1,
                                                double x2, double y2,
                                                double xMin, double yMin,
                                                double xMax, double yMax) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double[] p = { -dx, dx, -dy, dy };
        double[] q = { x1 - xMin, xMax - x1, y1 - yMin, yMax - y1 };
        double t0 = 0.0, t1 = 1.0;
        for (int i = 0; i < 4; i++) {
            if (p[i] == 0.0) {
                if (q[i] < 0.0) return false;
            } else {
                double r = q[i] / p[i];
                if (p[i] < 0.0) {
                    if (r > t1) return false;
                    if (r > t0) t0 = r;
                } else {
                    if (r < t0) return false;
                    if (r < t1) t1 = r;
                }
            }
        }
        return true;
    }
}
