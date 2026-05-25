package ar.edu.itba.sds.neighbors.io;

import ar.edu.itba.sds.neighbors.model.Agent;
import ar.edu.itba.sds.neighbors.model.Neighbor;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class NeighborsWriter {

    private NeighborsWriter() {}

    public static void write(Path path,
                             List<Agent> agents,
                             Map<Integer, List<Neighbor>> neighborsByAgent) throws IOException {
        try (BufferedWriter bw = Files.newBufferedWriter(path)) {
            bw.write("agent_id, neighbor_type, neighbor_id, distance");
            bw.newLine();
            for (Agent a : agents) {
                List<Neighbor> list = neighborsByAgent.get(a.id());
                if (list == null) continue;
                for (Neighbor n : list) {
                    bw.write(String.format(Locale.US, "%d, %s, %d, %f",
                            n.agentId(), n.type().name(), n.neighborId(), n.distance()));
                    bw.newLine();
                }
            }
        }
    }
}
