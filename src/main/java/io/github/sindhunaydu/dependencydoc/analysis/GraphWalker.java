package io.github.sindhunaydu.dependencydoc.analysis;

import java.util.ArrayList;
import java.util.List;

import org.eclipse.aether.graph.DependencyNode;
import org.eclipse.aether.util.graph.transformer.ConflictResolver;

import io.github.sindhunaydu.dependencydoc.analysis.model.Conflict;
import io.github.sindhunaydu.dependencydoc.analysis.model.TreeSummary;

/**
 * Walks an annotated dependency graph (built with ConflictResolver verbose
 * mode on) and produces a TreeSummary: counts plus one Conflict per
 * genuine version fight.
 *
 * printTree's logic reborn: instead of printing, it counts and collects.
 */
public class GraphWalker {

    public TreeSummary summarize(String projectId, DependencyNode root) {
        Counters counters = new Counters();
        List<Conflict> conflicts = new ArrayList<>();

        // Root is synthetic (null artifact); its children are the directs.
        int directCount = root.getChildren().size();
        for (DependencyNode child : root.getChildren()) {
            walk(child, new ArrayList<>(), counters, conflicts);
        }

        return new TreeSummary(
                projectId,
                counters.totalNodes,
                directCount,
                counters.duplicates,
                conflicts.size(),
                conflicts);
    }

    private void walk(DependencyNode node,
                      List<String> pathSoFar,
                      Counters counters,
                      List<Conflict> conflicts) {
        if (node.getArtifact() == null) {
            return; // defensive; only the root should ever lack an artifact
        }

        counters.totalNodes++;

        String coordinates = node.getArtifact().toString();

        // Path for THIS node's children includes this node.
        List<String> path = new ArrayList<>(pathSoFar);
        path.add(coordinates);

        DependencyNode winner =
                (DependencyNode) node.getData().get(ConflictResolver.NODE_DATA_WINNER);
        if (winner != null) {
            String losingVersion = node.getArtifact().getVersion();
            String winningVersion = winner.getArtifact().getVersion();
            if (losingVersion.equals(winningVersion)) {
                counters.duplicates++;
            } else {
                conflicts.add(new Conflict(
                        node.getArtifact().getGroupId()
                                + ":" + node.getArtifact().getArtifactId(),
                        losingVersion,
                        winningVersion,
                        node.getDependency() != null
                                ? node.getDependency().getScope() : "",
                        List.copyOf(path)));
            }
            // Losers have no children (their subtree was never resolved),
            // so recursion below is naturally a no-op for them.
        }

        for (DependencyNode child : node.getChildren()) {
            walk(child, path, counters, conflicts);
        }
    }

    /** Tiny mutable holder so the recursion can count without returning tuples. */
    private static class Counters {
        int totalNodes;
        int duplicates;
    }
}