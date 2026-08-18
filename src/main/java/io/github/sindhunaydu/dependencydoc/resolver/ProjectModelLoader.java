package io.github.sindhunaydu.dependencydoc.resolver;

import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

import org.apache.maven.model.Model;
import org.apache.maven.model.building.DefaultModelBuilderFactory;
import org.apache.maven.model.building.DefaultModelBuildingRequest;
import org.apache.maven.model.building.ModelBuilder;
import org.apache.maven.model.building.ModelBuildingException;
import org.apache.maven.model.building.ModelBuildingRequest;
import org.eclipse.aether.RepositorySystem;
import org.eclipse.aether.RepositorySystemSession;
import org.eclipse.aether.repository.RemoteRepository;

/**
 * Loads a pom.xml from disk and produces the EFFECTIVE model:
 * parents inherited, BOMs imported, properties interpolated.
 *
 * Pure Maven machinery — no Spring, no MCP (by design).
 */
public class ProjectModelLoader {

    private final RepositorySystem system;
    private final RepositorySystemSession session;
    private final List<RemoteRepository> repositories;
    private final ModelBuilder modelBuilder;

    public ProjectModelLoader(RepositorySystem system,
                              RepositorySystemSession session,
                              List<RemoteRepository> repositories) {
        this.system = system;
        this.session = session;
        this.repositories = repositories;
        this.modelBuilder = new DefaultModelBuilderFactory().newInstance();
    }

    /**
     * @param pomFile path to a pom.xml on disk
     * @return the effective model (never null)
     * @throws ModelLoadException with human-readable problems on failure
     */
    public Model load(Path pomFile) {
        DefaultModelBuildingRequest request = new DefaultModelBuildingRequest();
        request.setPomFile(pomFile.toFile());

        // We analyze poms, we don't build them — accept what Maven would tolerate.
        request.setValidationLevel(ModelBuildingRequest.VALIDATION_LEVEL_MINIMAL);

        // Pom interpolation may reference ${java.version} and friends.
        request.setSystemProperties(System.getProperties());

        // We don't care about plugin configuration for dependency analysis.
        request.setProcessPlugins(false);

        // The hook that fetches parent poms and imported BOMs from repositories.
        request.setModelResolver(
                new InternalModelResolver(system, session, repositories));

        try {
            return modelBuilder.build(request).getEffectiveModel();
        } catch (ModelBuildingException e) {
            String problems = e.getProblems().stream()
                    .map(p -> "- " + p.getMessage())
                    .collect(Collectors.joining("\n"));
            throw new ModelLoadException(
                    "Failed to build effective model for " + pomFile + ":\n" + problems, e);
        }
    }

    /** Human-readable failure, suitable for surfacing through an MCP tool later. */
    public static class ModelLoadException extends RuntimeException {
        public ModelLoadException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}