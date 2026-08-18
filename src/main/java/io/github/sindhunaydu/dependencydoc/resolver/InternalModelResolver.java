package io.github.sindhunaydu.dependencydoc.resolver;

import java.util.ArrayList;
import java.util.List;

import org.apache.maven.model.Dependency;
import org.apache.maven.model.Parent;
import org.apache.maven.model.Repository;
import org.apache.maven.model.building.FileModelSource;
import org.apache.maven.model.building.ModelSource;
import org.apache.maven.model.resolution.InvalidRepositoryException;
import org.apache.maven.model.resolution.ModelResolver;
import org.apache.maven.model.resolution.UnresolvableModelException;
import org.apache.maven.repository.internal.ArtifactDescriptorUtils;
import org.eclipse.aether.RepositorySystem;
import org.eclipse.aether.RepositorySystemSession;
import org.eclipse.aether.artifact.DefaultArtifact;
import org.eclipse.aether.repository.RemoteRepository;
import org.eclipse.aether.resolution.ArtifactRequest;
import org.eclipse.aether.resolution.ArtifactResolutionException;
import org.eclipse.aether.resolution.ArtifactResult;

/**
 * Answers the model builder's question: "this pom references a parent /
 * imported BOM — go fetch that pom for me."
 *
 * Reuses the same RepositorySystem machinery as the graph building.
 */
public class InternalModelResolver implements ModelResolver {

    private final RepositorySystem system;
    private final RepositorySystemSession session;
    private final List<RemoteRepository> repositories;

    public InternalModelResolver(RepositorySystem system,
                                 RepositorySystemSession session,
                                 List<RemoteRepository> repositories) {
        this.system = system;
        this.session = session;
        // own copy — addRepository() mutates it
        this.repositories = new ArrayList<>(repositories);
    }

    @Override
    public ModelSource resolveModel(String groupId, String artifactId, String version)
            throws UnresolvableModelException {
        // Note the "pom" extension: we want the pom file, not the jar.
        DefaultArtifact pomArtifact =
                new DefaultArtifact(groupId, artifactId, "pom", version);

        ArtifactRequest request =
                new ArtifactRequest(pomArtifact, repositories, "model-resolution");
        try {
            ArtifactResult result = system.resolveArtifact(session, request);
            return new FileModelSource(result.getArtifact().getFile());
        } catch (ArtifactResolutionException e) {
            throw new UnresolvableModelException(
                    e.getMessage(), groupId, artifactId, version, e);
        }
    }

    @Override
    public ModelSource resolveModel(Parent parent) throws UnresolvableModelException {
        return resolveModel(parent.getGroupId(), parent.getArtifactId(), parent.getVersion());
    }

    @Override
    public ModelSource resolveModel(Dependency dependency) throws UnresolvableModelException {
        return resolveModel(dependency.getGroupId(), dependency.getArtifactId(),
                dependency.getVersion());
    }

    @Override
    public void addRepository(Repository repository) throws InvalidRepositoryException {
        addRepository(repository, false);
    }

    @Override
    public void addRepository(Repository repository, boolean replace)
            throws InvalidRepositoryException {
        RemoteRepository incoming = ArtifactDescriptorUtils.toRemoteRepository(repository);
        for (int i = 0; i < repositories.size(); i++) {
            if (repositories.get(i).getId().equals(incoming.getId())) {
                if (replace) {
                    repositories.set(i, incoming);
                }
                return; // already known
            }
        }
        repositories.add(incoming);
    }

    @Override
    public ModelResolver newCopy() {
        return new InternalModelResolver(system, session, repositories);
    }
}