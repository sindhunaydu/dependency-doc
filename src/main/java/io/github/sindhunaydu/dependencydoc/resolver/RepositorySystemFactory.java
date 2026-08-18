package io.github.sindhunaydu.dependencydoc.resolver;

import org.apache.maven.repository.internal.MavenRepositorySystemUtils;
import org.eclipse.aether.DefaultRepositorySystemSession;
import org.eclipse.aether.RepositorySystem;
import org.eclipse.aether.RepositorySystemSession;
import org.eclipse.aether.artifact.DefaultArtifact;
import org.eclipse.aether.collection.CollectRequest;
import org.eclipse.aether.collection.CollectResult;
import org.eclipse.aether.collection.DependencyCollectionException;
import org.eclipse.aether.graph.Dependency;
import org.eclipse.aether.repository.LocalRepository;
import org.eclipse.aether.repository.RemoteRepository;
import org.eclipse.aether.supplier.RepositorySystemSupplier;
import org.eclipse.aether.util.graph.selector.AndDependencySelector;
import org.eclipse.aether.util.graph.selector.ExclusionDependencySelector;
import org.eclipse.aether.util.graph.selector.OptionalDependencySelector;
import org.eclipse.aether.util.graph.selector.ScopeDependencySelector;
import org.eclipse.aether.util.graph.transformer.ConflictResolver;

import java.util.List;

public class RepositorySystemFactory {

    private final RepositorySystem system;
    private final DefaultRepositorySystemSession session;
    private final List<RemoteRepository> repositories;

    public RepositorySystemFactory() {
        this.system = new RepositorySystemSupplier().get();
        this.session = MavenRepositorySystemUtils.newSession();
        this.session.setSystemProperties(System.getProperties());

        session.setDependencySelector(new AndDependencySelector(
                new AnalysisScopeSelector(),
                new OptionalDependencySelector(),
                new ExclusionDependencySelector()));
        LocalRepository localRepo = new LocalRepository(
                System.getProperty("user.home") + "/.m2/repository");
        session.setLocalRepositoryManager(
                system.newLocalRepositoryManager(session, localRepo));
        session.setConfigProperty(ConflictResolver.CONFIG_PROP_VERBOSE, true);
        session.setConfigProperty("aether.dependencyCollector.impl", "df");
        session.setArtifactDescriptorPolicy(
                new org.eclipse.aether.util.repository.SimpleArtifactDescriptorPolicy(false, false));
        this.repositories = List.of(new RemoteRepository.Builder(
                "central", "default", "https://repo.maven.apache.org/maven2/").build());
    }

    public RepositorySystem system() { return system; }
    public RepositorySystemSession session() { return session; }
    public List<RemoteRepository> repositories() { return repositories; }
}
