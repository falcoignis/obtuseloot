package obtuseloot.bootstrap;

import obtuseloot.ObtuseLoot;
import obtuseloot.artifacts.ArtifactItemStorage;
import obtuseloot.artifacts.ArtifactManager;
import obtuseloot.evolution.EcosystemRoleClassifier;
import obtuseloot.evolution.EcosystemSaturationModel;
import obtuseloot.evolution.NicheBifurcationRegistry;
import obtuseloot.evolution.NichePopulationTracker;
import obtuseloot.persistence.PersistenceConfig;
import obtuseloot.persistence.PersistenceManager;
import obtuseloot.persistence.PlayerStateStore;
import obtuseloot.reputation.ReputationManager;
import org.bukkit.configuration.file.FileConfiguration;

public final class PersistenceBootstrap {
    private PersistenceBootstrap() {
    }

    public static boolean initialize(BootstrapContext context) {
        ObtuseLoot plugin = context.require(ObtuseLoot.class);
        FileConfiguration config = context.require(FileConfiguration.class);
        PersistenceManager persistenceManager = new PersistenceManager(plugin, PersistenceConfig.from(config, plugin.getDataFolder()));
        obtuseloot.ecology.LocalInheritancePool inheritancePool;
        obtuseloot.ecology.Marks marks;
        obtuseloot.species.SpeciesRegistrySnapshot speciesRegistry;
        NichePopulationTracker niches;
        String state = null;
        try {
            persistenceManager.initialize();
            boolean files = "yaml".equals(persistenceManager.backendName());
            state = files ? "ecology-state.yml" : "table ecology_state, record local-inheritance";
            inheritancePool = obtuseloot.ecology.LocalInheritancePool.decode(persistenceManager.stateStore().loadEcologyState());
            state = files ? "marks.txt" : "table ecology_state, record marks";
            marks = obtuseloot.ecology.Marks.decode(persistenceManager.stateStore().loadMarks());
            // The ecology runs on the pool's saved game time, so the time a server spends switched off does not count.
            niches = new NichePopulationTracker(new EcosystemRoleClassifier(), new EcosystemSaturationModel(),
                    new NicheBifurcationRegistry(inheritancePool::gameTimeMs));
            state = files ? "niche-state.yml" : "table ecology_state, record niches";
            niches.restoreState(persistenceManager.stateStore().loadNicheState());
            state = files ? "species-registry.yml" : "tables species_registry and lineage_species_roots";
            speciesRegistry = persistenceManager.stateStore().loadSpeciesSnapshot();
        } catch (RuntimeException ex) {
            plugin.getLogger().log(java.util.logging.Level.SEVERE, "[Persistence] Startup aborted"
                    + (state == null ? ": " : ", could not read " + state + ": ") + ex.getMessage(), ex);
            persistenceManager.close();
            return false;
        }

        PlayerStateStore playerStateStore = persistenceManager.stateStore();
        ArtifactManager artifactManager = new ArtifactManager(playerStateStore);
        ArtifactItemStorage artifactItemStorage = new ArtifactItemStorage(plugin);
        ReputationManager reputationManager = new ReputationManager(playerStateStore);

        context.register(obtuseloot.ecology.LocalInheritancePool.class, inheritancePool);
        context.register(obtuseloot.ecology.Marks.class, marks);
        context.register(NichePopulationTracker.class, niches);
        context.register(obtuseloot.species.SpeciesRegistrySnapshot.class, speciesRegistry != null ? speciesRegistry
                : new obtuseloot.species.SpeciesRegistrySnapshot(java.util.Map.of(), java.util.Map.of()));
        context.register(PersistenceManager.class, persistenceManager);
        context.register(PlayerStateStore.class, playerStateStore);
        context.register(ArtifactManager.class, artifactManager);
        context.register(ArtifactItemStorage.class, artifactItemStorage);
        context.register(ReputationManager.class, reputationManager);
        return true;
    }
}
