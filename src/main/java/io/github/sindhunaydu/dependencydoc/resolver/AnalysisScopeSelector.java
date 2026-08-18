package io.github.sindhunaydu.dependencydoc.resolver;

import java.util.Set;

import org.eclipse.aether.collection.DependencyCollectionContext;
import org.eclipse.aether.collection.DependencySelector;
import org.eclipse.aether.graph.Dependency;

/**
 * Scope filtering with Maven's own semantics, stated explicitly:
 *
 *  - The project's DIRECT dependencies are always admitted, whatever their
 *    scope (your own test deps are part of your project's truth).
 *  - Below that, test- and provided-scoped dependencies are pruned
 *    (other libraries' test deps are not your business, and Maven never
 *    resolves them either).
 *
 * Depth counting: this selector is installed on the session (depth 0).
 * deriveChildSelector is called each time collection descends a level,
 * so the instance selecting a node's dependencies knows how deep it is.
 */
public class AnalysisScopeSelector implements DependencySelector {

    private static final Set<String> PRUNED_SCOPES = Set.of("test", "provided");

    private final int depth;

    public AnalysisScopeSelector() {
        this(0);
    }

    private AnalysisScopeSelector(int depth) {
        this.depth = depth;
    }

    @Override
    public boolean selectDependency(Dependency dependency) {
        if (depth <= 1) {
            // Selecting the project's own direct dependencies: admit all scopes.
            return true;
        }
        // Transitive positions: prune test/provided, like Maven does.
        return !PRUNED_SCOPES.contains(dependency.getScope());
    }

    @Override
    public DependencySelector deriveChildSelector(DependencyCollectionContext context) {
        return new AnalysisScopeSelector(depth + 1);
    }
}