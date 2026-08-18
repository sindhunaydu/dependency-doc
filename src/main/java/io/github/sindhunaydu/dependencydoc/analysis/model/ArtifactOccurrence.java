package io.github.sindhunaydu.dependencydoc.analysis.model;

import java.util.List;

/**
 * One appearance of an artifact in the dependency graph: where it was
 * requested, at what version, and what happened to that request.
 *
 * @param version   the version requested at this position
 * @param scope     effective scope at this position (e.g. "compile", "test")
 * @param path      coordinates from the project root down to this occurrence
 * @param status    RESOLVED (this occurrence won placement),
 *                  DUPLICATE (superseded by the same version elsewhere),
 *                  or CONFLICT_LOSER (superseded by a different version)
 * @param winningVersion for CONFLICT_LOSER, the version that beat it; null otherwise
 */
public record ArtifactOccurrence(
        String version,
        String scope,
        List<String> path,
        Status status,
        String winningVersion) {

    public enum Status { RESOLVED, DUPLICATE, CONFLICT_LOSER }

    public String describe() {
        String via = path.size() <= 1
                ? "direct declaration"
                : "via " + String.join(" -> ", path.subList(0, path.size() - 1));
        return switch (status) {
            case RESOLVED -> version + " [" + scope + "] — " + via + "  (RESOLVED — this is what lands on the classpath)";
            case DUPLICATE -> version + " [" + scope + "] — " + via + "  (duplicate — same version placed elsewhere)";
            case CONFLICT_LOSER -> version + " [" + scope + "] — " + via + "  (LOST to " + winningVersion + ")";
        };
    }
}