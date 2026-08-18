package io.github.sindhunaydu.dependencydoc.analysis.model;

import java.util.List;

/**
 * One explained surprise: an artifact that was requested at one version
 * but lost dependency mediation to another.
 *
 * This is the atomic unit of the whole product. Its fields ARE the answer
 * to "why is this version on my classpath?"
 *
 * @param groupArtifact  "org.apache.commons:commons-lang3"
 * @param losingVersion  the version that was requested but omitted, e.g. "3.20.0"
 * @param winningVersion the version that actually landed, e.g. "3.9"
 * @param scope          scope of the losing request, e.g. "test"
 * @param pathToLoser    coordinates from the project root down to the losing
 *                       request — the "who dragged this in" trail
 */
public record Conflict(
        String groupArtifact,
        String losingVersion,
        String winningVersion,
        String scope,
        List<String> pathToLoser) {

    /** One human-readable line, e.g. for logs or quick display. */
    public String describe() {
        return groupArtifact + ": requested " + losingVersion
                + " (via " + String.join(" -> ", pathToLoser) + ", scope " + scope + ")"
                + " but resolved to " + winningVersion;
    }
}