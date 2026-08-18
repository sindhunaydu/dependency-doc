package io.github.sindhunaydu.dependencydoc.resolver;

import java.util.ArrayList;
import java.util.List;

import org.apache.maven.model.Model;
import org.eclipse.aether.RepositorySystem;
import org.eclipse.aether.RepositorySystemSession;
import org.eclipse.aether.artifact.DefaultArtifact;
import org.eclipse.aether.collection.CollectRequest;
import org.eclipse.aether.collection.CollectResult;
import org.eclipse.aether.collection.DependencyCollectionException;
import org.eclipse.aether.graph.Dependency;
import org.eclipse.aether.graph.DependencyNode;
import org.eclipse.aether.graph.Exclusion;
import org.eclipse.aether.repository.RemoteRepository;

/**
 * Takes an effective Model (from ProjectModelLoader) and produces the
 * fully resolved dependency graph, with conflict losers preserved and
 * marked (because the session has ConflictResolver verbose mode on).
 *
 * Rule 3 enters the graph here: the model's dependencyManagement is
 * passed to the collector as managed dependencies.
 *
 * IMPORTANT: the collector does NOT throw when it fails to read a single
 * artifact's descriptor mid-traversal — it records the exception in the
 * CollectResult, leaves that node CHILDLESS, and continues. An analysis
 * that silently omits branches is worse than one that fails loudly, so
 * collection problems are captured and must be surfaced to callers.
 */
public class DependencyGraphBuilder {

    private final RepositorySystem system;
    private final RepositorySystemSession session;
    private final List<RemoteRepository> repositories;

    public DependencyGraphBuilder(RepositorySystem system,
                                  RepositorySystemSession session,
                                  List<RemoteRepository> repositories) {
        this.system = system;
        this.session = session;
        this.repositories = repositories;
    }

    /**
     * @param model the effective model of the project to analyze
     * @return the graph result: root node plus any collection warnings
     */
    public GraphResult buildGraph(Model model) {
        CollectRequest request = new CollectRequest();

        // The project's direct dependencies, translated Maven-model -> Aether.
        List<Dependency> directDependencies = new ArrayList<>();
        for (org.apache.maven.model.Dependency d : model.getDependencies()) {
            directDependencies.add(toAetherDependency(d));
        }
        request.setDependencies(directDependencies);

        // Rule 3: dependencyManagement (BOM decrees) enters the resolution here.
        if (model.getDependencyManagement() != null) {
            List<Dependency> managed = new ArrayList<>();
            for (org.apache.maven.model.Dependency d
                    : model.getDependencyManagement().getDependencies()) {
                managed.add(toAetherDependency(d));
            }
            request.setManagedDependencies(managed);
        }

        request.setRepositories(repositories);

        try {
            CollectResult result = system.collectDependencies(session, request);

            // Do NOT discard partial-failure evidence. A childless node with
            // no warning is a lie; a childless node with a warning is a fact.
            List<String> warnings = new ArrayList<>();
            for (Exception e : result.getExceptions()) {
                warnings.add(e.getMessage() != null ? e.getMessage() : e.toString());
            }

            return new GraphResult(result.getRoot(), List.copyOf(warnings));
        } catch (DependencyCollectionException e) {
            throw new GraphBuildException(
                    "Failed to build dependency graph for " + model.getId()
                            + ": " + e.getMessage(), e);
        }
    }

    /** Maven-model Dependency -> Aether Dependency (the border crossing). */
    private Dependency toAetherDependency(org.apache.maven.model.Dependency d) {
        org.eclipse.aether.artifact.Artifact artifact = new DefaultArtifact(
                d.getGroupId(),
                d.getArtifactId(),
                d.getClassifier(),
                d.getType() == null ? "jar" : d.getType(),
                d.getVersion());
        List<Exclusion> exclusions = d.getExclusions().stream()
                .map(e -> new Exclusion(e.getGroupId(), e.getArtifactId(), "*", "*"))
                .toList();
        return new Dependency(
                artifact,
                d.getScope(),
                d.isOptional(),
                exclusions);
    }

    /**
     * The graph plus any non-fatal collection problems encountered while
     * building it. Callers (and eventually MCP tool responses) must check
     * and surface the warnings — an empty warnings list is the only state
     * in which the tree can claim completeness.
     */
    public record GraphResult(DependencyNode root, List<String> warnings) {

        public boolean isComplete() {
            return warnings.isEmpty();
        }
    }

    /** Human-readable failure, suitable for surfacing through an MCP tool later. */
    public static class GraphBuildException extends RuntimeException {
        public GraphBuildException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}