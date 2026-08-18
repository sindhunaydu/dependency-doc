package io.github.sindhunaydu.dependencydoc;

import java.io.PrintWriter;
import java.nio.file.Path;

import org.apache.maven.model.Model;
import org.eclipse.aether.graph.DependencyNode;
import org.eclipse.aether.util.graph.transformer.ConflictResolver;

import io.github.sindhunaydu.dependencydoc.analysis.GraphWalker;
import io.github.sindhunaydu.dependencydoc.analysis.model.TreeSummary;
import io.github.sindhunaydu.dependencydoc.resolver.DependencyGraphBuilder;
import io.github.sindhunaydu.dependencydoc.resolver.ProjectModelLoader;
import io.github.sindhunaydu.dependencydoc.resolver.RepositorySystemFactory;

public class HelloTree {

    public static void main(String[] args) throws Exception {

        RepositorySystemFactory factory = new RepositorySystemFactory();

        ProjectModelLoader loader = new ProjectModelLoader(
                factory.system(), factory.session(), factory.repositories());
        DependencyGraphBuilder graphBuilder = new DependencyGraphBuilder(
                factory.system(), factory.session(), factory.repositories());

        Model model = loader.load(
                Path.of("/path/pom.xml"));

        DependencyGraphBuilder.GraphResult graph = graphBuilder.buildGraph(model);
        if (!graph.isComplete()) {
            System.err.println("⚠ Collection problems:");
            graph.warnings().forEach(w -> System.err.println("  - " + w));
        }
        DependencyNode root = graph.root();

        // Full tree -> file (the debugging instrument; consoles truncate).
        Path treeFile = Path.of("tree.txt").toAbsolutePath();
        try (PrintWriter out = new PrintWriter(treeFile.toFile())) {
            printTree(root, 0, out);
        }
        System.out.println("Tree written to: " + treeFile);

        // Summary -> console (the product's voice).
        TreeSummary summary = new GraphWalker().summarize(model.getId(), root);
        System.out.println(summary.format());
    }

    private static void printTree(DependencyNode node, int depth, PrintWriter out) {
        if (node.getArtifact() == null) {
            node.getChildren().forEach(child -> printTree(child, depth, out));
            return;
        }

        StringBuilder line = new StringBuilder();
        line.append("  ".repeat(depth));
        line.append(node.getArtifact());
        if (node.getDependency() != null) {
            line.append(" [").append(node.getDependency().getScope()).append("]");
        }

        DependencyNode winner =
                (DependencyNode) node.getData().get(ConflictResolver.NODE_DATA_WINNER);
        if (winner != null) {
            String losing = node.getArtifact().getVersion();
            String winning = winner.getArtifact().getVersion();
            if (!losing.equals(winning)) {
                line.append("   <-- LOSER, conflicts with ").append(winner.getArtifact());
            } else {
                line.append("   <-- LOSER, duplicate");
            }
        }

        out.println(line);

        node.getChildren().forEach(child -> printTree(child, depth + 1, out));
    }
}