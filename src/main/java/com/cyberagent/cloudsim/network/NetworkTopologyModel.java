package com.cyberagent.cloudsim.network;

import com.cyberagent.cloudsim.config.AppConfig;
import com.cyberagent.cloudsim.config.NetworkLinkSpec;
import com.cyberagent.cloudsim.config.NetworkNodeSpec;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.Set;

/** Validated, unit-labelled logical company network. */
public final class NetworkTopologyModel {
    private final List<NetworkNodeSpec> nodes;
    private final List<NetworkLinkSpec> links;
    private final String externalNode;
    private final Map<String, NetworkNodeSpec> nodesById;

    public NetworkTopologyModel(final AppConfig config) {
        this(config.networkNodes(), config.networkLinks(), config.externalNetworkNode());
    }

    public NetworkTopologyModel(
            final List<NetworkNodeSpec> nodes,
            final List<NetworkLinkSpec> links,
            final String externalNode) {
        this.nodes = List.copyOf(nodes);
        this.links = List.copyOf(links);
        this.externalNode = externalNode;
        this.nodesById = new HashMap<>();
        for (NetworkNodeSpec node : nodes) {
            if (nodesById.put(node.nodeId(), node) != null) {
                throw new IllegalArgumentException("Duplicate network node: " + node.nodeId());
            }
        }
        validate();
    }

    private void validate() {
        if (nodes.size() != 14) {
            throw new IllegalArgumentException("The company network must contain exactly 14 nodes");
        }
        final Set<String> endpoints = new HashSet<>(nodesById.keySet());
        endpoints.add(externalNode);
        for (NetworkLinkSpec link : links) {
            if (!endpoints.contains(link.source()) || !endpoints.contains(link.target())) {
                throw new IllegalArgumentException("Link references an unknown node: " + link);
            }
        }
        if (!isConnected("R1")) {
            throw new IllegalArgumentException("All logical network nodes must be reachable from R1");
        }
        if (links.size() != 14) {
            throw new IllegalArgumentException("The mandatory company topology has 14 links, found " + links.size());
        }
    }

    public boolean isConnected(final String start) {
        final Set<String> visited = new HashSet<>();
        final ArrayDeque<String> queue = new ArrayDeque<>();
        queue.add(start);
        visited.add(start);
        while (!queue.isEmpty()) {
            final String current = queue.removeFirst();
            for (NetworkLinkSpec link : links) {
                final String next;
                if (link.source().equals(current)) {
                    next = link.target();
                } else if (link.target().equals(current)) {
                    next = link.source();
                } else {
                    continue;
                }
                if (visited.add(next)) {
                    queue.add(next);
                }
            }
        }
        final Set<String> expected = new HashSet<>(nodesById.keySet());
        expected.add(externalNode);
        return visited.containsAll(expected);
    }

    public List<NetworkLinkSpec> linksFrom(final String source) {
        return links.stream()
                .filter(link -> link.source().equals(source) || link.target().equals(source))
                .toList();
    }

    public Optional<NetworkLinkSpec> linkBetween(final String a, final String b) {
        return links.stream()
                .filter(link -> (link.source().equals(a) && link.target().equals(b))
                        || (link.source().equals(b) && link.target().equals(a)))
                .findFirst();
    }

    /** Shortest path by additive one-way link delay. */
    public double shortestPathDelayMs(final String source, final String target) {
        final Map<String, Double> distance = new HashMap<>();
        nodesById.keySet().forEach(id -> distance.put(id, Double.POSITIVE_INFINITY));
        distance.put(externalNode, Double.POSITIVE_INFINITY);
        distance.put(source, 0.0);
        final PriorityQueue<PathNode> queue = new PriorityQueue<>(Comparator.comparingDouble(PathNode::distance));
        queue.add(new PathNode(source, 0));
        while (!queue.isEmpty()) {
            final PathNode current = queue.poll();
            if (current.distance() > distance.getOrDefault(current.id(), Double.POSITIVE_INFINITY)) {
                continue;
            }
            for (NetworkLinkSpec link : linksFrom(current.id())) {
                final String next = link.source().equals(current.id()) ? link.target() : link.source();
                final double candidate = current.distance() + link.delayMs();
                if (candidate < distance.getOrDefault(next, Double.POSITIVE_INFINITY)) {
                    distance.put(next, candidate);
                    queue.add(new PathNode(next, candidate));
                }
            }
        }
        final double result = distance.getOrDefault(target, Double.POSITIVE_INFINITY);
        if (!Double.isFinite(result)) {
            throw new IllegalArgumentException("No path between " + source + " and " + target);
        }
        return result;
    }

    public double bottleneckBandwidthMbps(final String source, final String target) {
        // The logical topology is a tree, so a single path exists between any pair.
        final Map<String, String> previous = new HashMap<>();
        final ArrayDeque<String> queue = new ArrayDeque<>();
        queue.add(source);
        previous.put(source, null);
        while (!queue.isEmpty() && !previous.containsKey(target)) {
            final String current = queue.removeFirst();
            for (NetworkLinkSpec link : linksFrom(current)) {
                final String next = link.source().equals(current) ? link.target() : link.source();
                if (!previous.containsKey(next)) {
                    previous.put(next, current);
                    queue.add(next);
                }
            }
        }
        if (!previous.containsKey(target)) {
            throw new IllegalArgumentException("No path between " + source + " and " + target);
        }
        double bottleneck = Double.POSITIVE_INFINITY;
        String cursor = target;
        while (previous.get(cursor) != null) {
            final String parent = previous.get(cursor);
            final NetworkLinkSpec link = linkBetween(parent, cursor).orElseThrow();
            bottleneck = Math.min(bottleneck, link.bandwidthMbps());
            cursor = parent;
        }
        return bottleneck == Double.POSITIVE_INFINITY ? 0 : bottleneck;
    }

    public List<NetworkNodeSpec> nodes() {
        return nodes;
    }

    public List<NetworkLinkSpec> links() {
        return links;
    }

    public String externalNode() {
        return externalNode;
    }

    public NetworkNodeSpec node(final String id) {
        final NetworkNodeSpec node = nodesById.get(id);
        if (node == null) {
            throw new IllegalArgumentException("Unknown logical node: " + id);
        }
        return node;
    }

    public List<String> nodeIds(final String securityZone) {
        return nodes.stream()
                .filter(node -> node.securityZone().equalsIgnoreCase(securityZone))
                .map(NetworkNodeSpec::nodeId)
                .sorted()
                .toList();
    }

    private record PathNode(String id, double distance) {
    }
}
