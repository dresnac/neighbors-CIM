package ar.edu.itba.sds.neighbors;

import ar.edu.itba.sds.neighbors.cim.Cim;
import ar.edu.itba.sds.neighbors.io.AgentsReader;
import ar.edu.itba.sds.neighbors.io.NeighborsWriter;
import ar.edu.itba.sds.neighbors.io.WallsReader;
import ar.edu.itba.sds.neighbors.model.Agent;
import ar.edu.itba.sds.neighbors.model.Neighbor;
import ar.edu.itba.sds.neighbors.model.Wall;

import java.io.IOException;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class Main {

    private static final double CELL_SIZE_EPSILON = 1e-6;
    private static final int EXIT_OK = 0;
    private static final int EXIT_IO_ERROR = 1;
    private static final int EXIT_PARSE_ERROR = 2;
    private static final int EXIT_PARAM_ERROR = 3;

    private Main() {}

    public static void main(String[] args) {
        Map<String, String> opts = new HashMap<>();
        for (String arg : args) {
            if (!arg.startsWith("--") || !arg.contains("=")) {
                System.err.println("Invalid argument: " + arg);
                System.err.println(usage());
                System.exit(EXIT_PARAM_ERROR);
            }
            int eq = arg.indexOf('=');
            opts.put(arg.substring(2, eq), arg.substring(eq + 1));
        }

        String wallsPath = opts.get("walls");
        String agentsPath = opts.get("agents");
        String outPath = opts.get("out");
        String rmaxStr = opts.get("rmax");
        String cellSizeStr = opts.get("cell-size");

        if (wallsPath == null || agentsPath == null || outPath == null || rmaxStr == null) {
            System.err.println("Missing required argument(s)");
            System.err.println(usage());
            System.exit(EXIT_PARAM_ERROR);
        }

        double rmax = 0;
        try {
            rmax = Double.parseDouble(rmaxStr);
        } catch (NumberFormatException e) {
            System.err.println("Invalid --rmax: " + rmaxStr);
            System.exit(EXIT_PARAM_ERROR);
        }
        if (!(rmax > 0)) {
            System.err.println("--rmax must be positive (got " + rmax + ")");
            System.exit(EXIT_PARAM_ERROR);
        }

        double cellSize;
        if (cellSizeStr != null) {
            try {
                cellSize = Double.parseDouble(cellSizeStr);
            } catch (NumberFormatException e) {
                System.err.println("Invalid --cell-size: " + cellSizeStr);
                System.exit(EXIT_PARAM_ERROR);
                return;
            }
            if (!(cellSize > rmax)) {
                System.err.println("--cell-size must be strictly greater than --rmax");
                System.exit(EXIT_PARAM_ERROR);
            }
        } else {
            cellSize = rmax * (1.0 + CELL_SIZE_EPSILON);
        }

        List<Wall> walls = null;
        List<Agent> agents = null;
        try {
            walls = WallsReader.read(Paths.get(wallsPath));
            agents = AgentsReader.read(Paths.get(agentsPath));
        } catch (IOException e) {
            System.err.println("Read error: " + e.getMessage());
            System.exit(EXIT_PARSE_ERROR);
        }

        Cim cim = null;
        try {
            cim = new Cim(walls, rmax, cellSize);
        } catch (IllegalArgumentException e) {
            System.err.println("Initialization error: " + e.getMessage());
            System.exit(EXIT_PARAM_ERROR);
        }

        Map<Integer, List<Neighbor>> result = cim.query(agents);

        try {
            NeighborsWriter.write(Paths.get(outPath), agents, result);
        } catch (IOException e) {
            System.err.println("Write error: " + e.getMessage());
            System.exit(EXIT_IO_ERROR);
        }

        System.exit(EXIT_OK);
    }

    private static String usage() {
        return """
                Usage:
                  java -jar neighbors-cim.jar \\
                    --walls=<walls.csv> \\
                    --agents=<agents.csv> \\
                    --out=<neighbors.csv> \\
                    --rmax=<value> \\
                    [--cell-size=<value>]
                """;
    }
}
