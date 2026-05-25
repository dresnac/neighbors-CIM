package ar.edu.itba.sds.neighbors.model;

public record Neighbor(int agentId, NeighborType type,
                       int neighborId, double distance) {}
