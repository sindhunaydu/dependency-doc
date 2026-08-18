package io.github.sindhunaydu.dependencydoc.tools;

import java.nio.file.Path;

import org.apache.maven.model.Model;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Service;

import io.github.sindhunaydu.dependencydoc.analysis.ArtifactAnalyzer;
import io.github.sindhunaydu.dependencydoc.analysis.GraphWalker;
import io.github.sindhunaydu.dependencydoc.analysis.model.TreeSummary;
import io.github.sindhunaydu.dependencydoc.resolver.DependencyGraphBuilder;
import io.github.sindhunaydu.dependencydoc.resolver.DependencyGraphBuilder.GraphResult;
import io.github.sindhunaydu.dependencydoc.resolver.ProjectModelLoader;
import io.github.sindhunaydu.dependencydoc.resolver.RepositorySystemFactory;

/**
 * The MCP-facing layer. Every method here is a thin wrapper:
 * parse params -> engine -> formatted answer. All intelligence lives
 * in resolver/ and analysis/, where it is testable without an AI attached.
 */
@Service
public class DependencyTools {

    private final ProjectModelLoader loader;
    private final DependencyGraphBuilder graphBuilder;
    private final GraphWalker walker = new GraphWalker();
    private final ArtifactAnalyzer artifactAnalyzer = new ArtifactAnalyzer();

    public DependencyTools() {
        RepositorySystemFactory factory = new RepositorySystemFactory();
        this.loader = new ProjectModelLoader(
                factory.system(), factory.session(), factory.repositories());
        this.graphBuilder = new DependencyGraphBuilder(
                factory.system(), factory.session(), factory.repositories());
    }

    @Tool(description = """
            Analyze a Maven project's full dependency tree. Takes an absolute
            path to a pom.xml. Returns a summary: dependency counts and every
            version conflict, each with the losing version, winning version,
            scope, and the full path explaining which dependency dragged it in.
            Use this for a general dependency health check or when the user
            asks about conflicts without naming a specific library.""")
    public String analyzeDependencies(String pomPath) {
        return withGraph(pomPath, (model, graph) -> {
            TreeSummary summary = walker.summarize(model.getId(), graph.root());
            return summary.format();
        });
    }

    @Tool(description = """
            Explain why a specific library resolved to the version it did in a
            Maven project. Takes an absolute path to a pom.xml and the library
            as "groupId:artifactId" (e.g. "org.apache.commons:commons-lang3").
            Returns the resolved version, the Maven rule that decided it
            (direct declaration / dependencyManagement pin / nearest-wins),
            and every request for the library with its full path and outcome.
            Use this when the user asks "why is X at version Y", "why didn't
            my upgrade take effect", or "which version of X do I get".""")
    public String explainVersion(String pomPath, String groupArtifact) {
        return withGraph(pomPath, (model, graph) ->
                artifactAnalyzer.explain(model, graph.root(), groupArtifact.trim()));
    }

    @Tool(description = """
            List every path by which a library enters a Maven project's
            dependency graph. Takes an absolute path to a pom.xml and the
            library as "groupId:artifactId". Returns each chain from the
            project root to the library, with version, scope, and whether
            that occurrence won resolution. Use this when the user asks
            "what is pulling in X", "how does X get into my build", or wants
            to plan an exclusion.""")
    public String findDependencyPaths(String pomPath, String groupArtifact) {
        return withGraph(pomPath, (model, graph) ->
                artifactAnalyzer.formatPaths(model, graph.root(), groupArtifact.trim()));
    }

    // ---- shared plumbing ----

    private interface GraphQuery {
        String run(Model model, GraphResult graph);
    }

    private String withGraph(String pomPath, GraphQuery query) {
        try {
            Model model = loader.load(Path.of(pomPath));
            GraphResult graph = graphBuilder.buildGraph(model);

            String result = query.run(model, graph);
            if (!graph.isComplete()) {
                result += "\n⚠ Analysis incomplete — collection problems:\n  "
                        + String.join("\n  ", graph.warnings());
            }
            return result;
        } catch (Exception e) {
            return "Analysis failed: " + e.getMessage();
        }
    }
}