package io.github.sindhunaydu.dependencydoc.analysis;

import java.util.ArrayList;
import java.util.List;

import org.apache.maven.model.Model;
import org.eclipse.aether.graph.DependencyNode;
import org.eclipse.aether.util.graph.transformer.ConflictResolver;

import io.github.sindhunaydu.dependencydoc.analysis.model.ArtifactOccurrence;
import io.github.sindhunaydu.dependencydoc.analysis.model.ArtifactOccurrence.Status;

/**
 * Answers questions about a SINGLE artifact within an annotated graph:
 * every place it is requested, at what version, and why the resolved
 * version won (direct declaration / dependencyManagement / nearest-wins).
 */
public class ArtifactAnalyzer {

    /**
     * @param groupArtifact "groupId:artifactId", e.g. "org.apache.commons:commons-lang3"
     */
    public List<ArtifactOccurrence> findOccurrences(DependencyNode root, String groupArtifact) {
        List<ArtifactOccurrence> occurrences = new ArrayList<>();
        for (DependencyNode child : root.getChildren()) {
            walk(child, new ArrayList<>(), groupArtifact, occurrences);
        }
        return occurrences;
    }

    /**
     * Builds the human explanation for "why is this version on my classpath?"
     * Combines graph evidence (occurrences) with model evidence
     * (dependencyManagement) to name the rule that decided.
     */
    public String explain(Model model, DependencyNode root, String groupArtifact) {
        List<ArtifactOccurrence> occurrences = findOccurrences(root, groupArtifact);
        if (occurrences.isEmpty()) {
            return groupArtifact + " does not appear anywhere in the dependency graph of "
                    + model.getId() + ".";
        }

        String resolvedVersion = occurrences.stream()
                .filter(o -> o.status() == Status.RESOLVED)
                .map(ArtifactOccurrence::version)
                .findFirst()
                .orElseGet(() -> occurrences.stream()
                        .map(ArtifactOccurrence::winningVersion)
                        .filter(v -> v != null)
                        .findFirst()
                        .orElse("unknown"));

        String managedVersion = findManagedVersion(model, groupArtifact);
        boolean declaredDirectly = occurrences.stream()
                .anyMatch(o -> o.status() == Status.RESOLVED && o.path().size() == 1);

        StringBuilder sb = new StringBuilder();
        sb.append(groupArtifact).append(" in ").append(model.getId()).append('\n');
        sb.append("Resolved version: ").append(resolvedVersion).append('\n');

        // Name the rule that decided.
        sb.append("Why: ");
        if (declaredDirectly) {
            sb.append("your project declares it directly (depth 1). ")
                    .append("Maven's nearest-wins mediation means a direct declaration ")
                    .append("beats every transitive request — including newer versions.");
            if (managedVersion != null && !managedVersion.equals(resolvedVersion)) {
                sb.append(" Note: dependencyManagement pins ").append(managedVersion)
                        .append(", but an explicit direct declaration overrides management.");
            }
        } else if (managedVersion != null && managedVersion.equals(resolvedVersion)) {
            sb.append("dependencyManagement (your BOM or <dependencyManagement> section) ")
                    .append("pins this version. Transitive requests for other versions are ")
                    .append("rewritten before mediation even runs.");
        } else {
            sb.append("nearest-wins mediation: among all requests, the one closest ")
                    .append("to the root of the tree won. Maven does not pick the newest ")
                    .append("version — it picks the nearest one.");
        }
        sb.append("\n\nAll requests (").append(occurrences.size()).append("):\n");
        for (ArtifactOccurrence o : occurrences) {
            sb.append("  - ").append(o.describe()).append('\n');
        }
        return sb.toString();
    }

    /** Formats every path by which the artifact enters the graph. */
    public String formatPaths(Model model, DependencyNode root, String groupArtifact) {
        List<ArtifactOccurrence> occurrences = findOccurrences(root, groupArtifact);
        if (occurrences.isEmpty()) {
            return groupArtifact + " does not appear anywhere in the dependency graph of "
                    + model.getId() + ".";
        }
        StringBuilder sb = new StringBuilder();
        sb.append(groupArtifact).append(" enters ").append(model.getId())
                .append(" by ").append(occurrences.size()).append(" path(s):\n");
        for (ArtifactOccurrence o : occurrences) {
            sb.append("  - ").append(String.join(" -> ", o.path()))
                    .append("  [").append(o.version()).append(", ").append(o.scope())
                    .append(", ").append(o.status().name().toLowerCase().replace('_', ' '))
                    .append("]\n");
        }
        return sb.toString();
    }

    private void walk(DependencyNode node, List<String> pathSoFar,
                      String groupArtifact, List<ArtifactOccurrence> occurrences) {
        if (node.getArtifact() == null) {
            return;
        }

        List<String> path = new ArrayList<>(pathSoFar);
        path.add(node.getArtifact().getGroupId() + ":" + node.getArtifact().getArtifactId()
                + ":" + node.getArtifact().getVersion());

        String nodeGa = node.getArtifact().getGroupId() + ":" + node.getArtifact().getArtifactId();
        if (nodeGa.equals(groupArtifact)) {
            DependencyNode winner =
                    (DependencyNode) node.getData().get(ConflictResolver.NODE_DATA_WINNER);
            Status status;
            String winningVersion = null;
            if (winner == null) {
                status = Status.RESOLVED;
            } else if (winner.getArtifact().getVersion()
                    .equals(node.getArtifact().getVersion())) {
                status = Status.DUPLICATE;
            } else {
                status = Status.CONFLICT_LOSER;
                winningVersion = winner.getArtifact().getVersion();
            }
            occurrences.add(new ArtifactOccurrence(
                    node.getArtifact().getVersion(),
                    node.getDependency() != null ? node.getDependency().getScope() : "",
                    List.copyOf(path),
                    status,
                    winningVersion));
        }

        for (DependencyNode child : node.getChildren()) {
            walk(child, path, groupArtifact, occurrences);
        }
    }

    private String findManagedVersion(Model model, String groupArtifact) {
        if (model.getDependencyManagement() == null) {
            return null;
        }
        return model.getDependencyManagement().getDependencies().stream()
                .filter(d -> (d.getGroupId() + ":" + d.getArtifactId()).equals(groupArtifact))
                .map(org.apache.maven.model.Dependency::getVersion)
                .findFirst()
                .orElse(null);
    }
}