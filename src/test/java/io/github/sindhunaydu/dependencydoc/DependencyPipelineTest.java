package io.github.sindhunaydu.dependencydoc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;

import org.apache.maven.model.Model;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import io.github.sindhunaydu.dependencydoc.analysis.ArtifactAnalyzer;
import io.github.sindhunaydu.dependencydoc.analysis.GraphWalker;
import io.github.sindhunaydu.dependencydoc.analysis.model.Conflict;
import io.github.sindhunaydu.dependencydoc.analysis.model.TreeSummary;
import io.github.sindhunaydu.dependencydoc.resolver.DependencyGraphBuilder;
import io.github.sindhunaydu.dependencydoc.resolver.DependencyGraphBuilder.GraphResult;
import io.github.sindhunaydu.dependencydoc.resolver.ProjectModelLoader;
import io.github.sindhunaydu.dependencydoc.resolver.RepositorySystemFactory;

/**
 * End-to-end pipeline test against the nearest-wins-downgrade fixture.
 * Requires network access to Maven Central on first run (artifacts are
 * cached in ~/.m2 afterwards) — this is an integration test by nature.
 */
class DependencyPipelineTest {

    private static Model model;
    private static GraphResult graph;

    @BeforeAll
    static void buildGraphOnce() {
        RepositorySystemFactory factory = new RepositorySystemFactory();
        ProjectModelLoader loader = new ProjectModelLoader(
                factory.system(), factory.session(), factory.repositories());
        DependencyGraphBuilder builder = new DependencyGraphBuilder(
                factory.system(), factory.session(), factory.repositories());

        model = loader.load(Path.of(
                "src/test/resources/fixtures/nearest-wins-downgrade/pom.xml"));
        graph = builder.buildGraph(model);
    }

    @Test
    void collectionIsComplete() {
        // The war-story assertion: an analysis must never silently omit branches.
        assertTrue(graph.isComplete(),
                "collection reported problems: " + graph.warnings());
    }

    @Test
    void detectsTheNearestWinsDowngrade() {
        TreeSummary summary = new GraphWalker().summarize(model.getId(), graph.root());

        assertEquals(2, summary.conflictCount(),
                "expected exactly one conflict, got: " + summary.conflicts());

        Conflict conflict = summary.conflicts().get(0);
        assertEquals("org.apache.commons:commons-lang3", conflict.groupArtifact());
        assertEquals("3.9", conflict.winningVersion(),
                "the direct declaration must win by nearest-wins");
        assertTrue(conflict.pathToLoser().stream()
                        .anyMatch(p -> p.contains("commons-compress")),
                "loser must arrive via commons-compress, path was: "
                        + conflict.pathToLoser());
    }

    @Test
    void explainsTheRuleInPlainLanguage() {
        String explanation = new ArtifactAnalyzer()
                .explain(model, graph.root(), "org.apache.commons:commons-lang3");

        assertTrue(explanation.contains("Resolved version: 3.9"));
        assertTrue(explanation.contains("nearest-wins"),
                "explanation must name the rule, was:\n" + explanation);
        assertFalse(explanation.contains("does not appear"));
    }

    @Test
    void findsAllPathsForTheArtifact() {
        String paths = new ArtifactAnalyzer()
                .formatPaths(model, graph.root(), "org.apache.commons:commons-lang3");

        assertTrue(paths.contains("2 path(s)"),
                "expected the direct path and the transitive path, was:\n" + paths);
    }
}