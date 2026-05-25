package ar.edu.itba.sds.neighbors.io;

import ar.edu.itba.sds.neighbors.model.Agent;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class AgentsReader {

    private AgentsReader() {}

    public static List<Agent> read(Path path) throws IOException {
        List<Agent> agents = new ArrayList<>();
        Set<Integer> seenIds = new HashSet<>();
        try (BufferedReader br = Files.newBufferedReader(path)) {
            String header = br.readLine();
            if (header == null) {
                throw new IOException("agents.csv is empty (missing header)");
            }
            String line;
            int lineNo = 1;
            while ((line = br.readLine()) != null) {
                lineNo++;
                if (line.isBlank()) continue;
                String[] parts = line.split(",");
                if (parts.length != 6) {
                    throw new IOException("agents.csv line " + lineNo
                            + ": expected 6 fields (id,x,y,vx,vy,radius), got " + parts.length);
                }
                try {
                    int id = Integer.parseInt(parts[0].trim());
                    double x = Double.parseDouble(parts[1].trim());
                    double y = Double.parseDouble(parts[2].trim());
                    double vx = Double.parseDouble(parts[3].trim());
                    double vy = Double.parseDouble(parts[4].trim());
                    double radius = Double.parseDouble(parts[5].trim());
                    if (radius < 0.0) {
                        throw new IOException("agents.csv line " + lineNo
                                + ": radius must be >= 0 (got " + radius + ")");
                    }
                    if (!seenIds.add(id)) {
                        throw new IOException("agents.csv line " + lineNo
                                + ": duplicate agent id " + id);
                    }
                    agents.add(new Agent(id, x, y, vx, vy, radius));
                } catch (NumberFormatException e) {
                    throw new IOException("agents.csv line " + lineNo + ": malformed number", e);
                }
            }
        }
        return agents;
    }
}
