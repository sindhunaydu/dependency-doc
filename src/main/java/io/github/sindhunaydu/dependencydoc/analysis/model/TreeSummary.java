package io.github.sindhunaydu.dependencydoc.analysis.model;

import java.util.List;

/**
 * The default answer shape: small numbers plus only the interesting findings.
 * Never the firehose — a full petclinic tree is thousands of nodes; this is
 * what an MCP tool (and a human) can actually digest.
 *
 * @param projectId             e.g. "org.springframework.samples:spring-petclinic:jar:4.0.0-SNAPSHOT"
 * @param totalNodes            every node visited, winners and losers alike
 * @param directDependencyCount depth-1 children of the root
 * @param duplicateCount        superseded nodes at the SAME version (structural noise)
 * @param conflictCount         superseded nodes at a DIFFERENT version (the interesting ones)
 * @param conflicts             one entry per conflict, with full explanation
 */
public record TreeSummary(
        String projectId,
        int totalNodes,
        int directDependencyCount,
        int duplicateCount,
        int conflictCount,
        List<Conflict> conflicts) {

    /** Human-readable, glanceable report. */
    public String format() {
        StringBuilder sb = new StringBuilder();
        sb.append("Project: ").append(projectId).append('\n');
        sb.append("Nodes: ").append(totalNodes)
                .append(" | Direct dependencies: ").append(directDependencyCount)
                .append(" | Duplicates: ").append(duplicateCount)
                .append(" | Conflicts: ").append(conflictCount).append('\n');
        if (conflicts.isEmpty()) {
            sb.append("No version conflicts found.");
        } else {
            sb.append("Conflicts:\n");
            for (Conflict c : conflicts) {
                sb.append("  - ").append(c.describe()).append('\n');
            }
        }
        return sb.toString();
    }
}