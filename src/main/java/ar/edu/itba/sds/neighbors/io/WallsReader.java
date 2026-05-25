package ar.edu.itba.sds.neighbors.io;

import ar.edu.itba.sds.neighbors.model.Wall;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class WallsReader {

    private WallsReader() {}

    public static List<Wall> read(Path path) throws IOException {
        List<Wall> walls = new ArrayList<>();
        try (BufferedReader br = Files.newBufferedReader(path)) {
            String header = br.readLine();
            if (header == null) {
                throw new IOException("walls.csv is empty (missing header)");
            }
            String line;
            int lineNo = 1;
            int id = 0;
            while ((line = br.readLine()) != null) {
                lineNo++;
                if (line.isBlank()) continue;
                String[] parts = line.split(",");
                if (parts.length != 6) {
                    throw new IOException("walls.csv line " + lineNo
                            + ": expected 6 fields (x1,y1,z1,x2,y2,z2), got " + parts.length);
                }
                try {
                    double x1 = Double.parseDouble(parts[0].trim());
                    double y1 = Double.parseDouble(parts[1].trim());
                    double x2 = Double.parseDouble(parts[3].trim());
                    double y2 = Double.parseDouble(parts[4].trim());
                    walls.add(new Wall(id++, x1, y1, x2, y2));
                } catch (NumberFormatException e) {
                    throw new IOException("walls.csv line " + lineNo + ": malformed number", e);
                }
            }
        }
        return walls;
    }
}
