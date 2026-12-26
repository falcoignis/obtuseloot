package obtuseloot.artifacts;

import obtuseloot.ObtuseLoot;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.Objects;
import java.util.UUID;

public final class ArtifactItemStorage {
    private final ObtuseLoot plugin;
    private final ArtifactPdcKeys keys;
    private final ArtifactStateCodec codec;

    public ArtifactItemStorage(ObtuseLoot plugin) {
        this.plugin = plugin;
        this.keys = new ArtifactPdcKeys(plugin);
        this.codec = new ArtifactStateCodec(keys);
    }

    public boolean isArtifactItem(ItemStack item) {
        return readStorageKey(item) != null;
    }

    /**
     * Which stored item this is, or null. Read from the item's data as it lies there: {@code getItemMeta()} copies
     * the name, the lore and everything else each time, and this is asked for every worn slot of every player
     * several times a second and again at every hit.
     */
    public String readStorageKey(ItemStack item) {
        if (item == null || item.isEmpty()) return null;
        return item.getPersistentDataContainer().get(keys.artifactStorageKey(), PersistentDataType.STRING);
    }

    /** Equipment that becomes an artifact when a player takes it. Nothing is stored before, as most of it is never taken. */
    public void promise(ItemStack item) {
        item.editMeta(meta -> meta.getPersistentDataContainer().set(keys.monsterDropKey(), PersistentDataType.BOOLEAN, true));
    }
    public boolean isPromised(ItemStack item) {
        return item != null && !item.isEmpty() && item.getPersistentDataContainer().has(keys.monsterDropKey());
    }

    public void stampMinimalIdentity(ItemStack item, Artifact artifact) {
        if (item == null || artifact == null) {
            return;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return;
        }
        codec.write(meta, artifact);
        item.setItemMeta(meta);
    }

    /**
     * Stamps the identity tags and what a player needs to see: the artifact's name, its lore and its abilities with
     * a short usage hint each. A presentation failure is logged and never blocks the identity stamp.
     */
    public void stampIdentity(ItemStack item, Artifact artifact) {
        if (item == null || artifact == null) {
            return;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return;
        }
        try {
            applyPresentation(meta, artifact);
        } catch (RuntimeException exception) {
            plugin.getLogger().log(java.util.logging.Level.WARNING,
                    "Could not render artifact name/lore for " + artifact.getArtifactStorageKey(), exception);
        }
        codec.write(meta, artifact);
        item.setItemMeta(meta);
    }

    /**
     * Re-renders every carried copy of {@code artifact} (hands and armor) for an online holder, e.g. after its
     * abilities changed. Items whose rendering is already current are left untouched.
     */
    public void refreshCarried(UUID holderId, Artifact artifact) {
        if (holderId == null || artifact == null || !ArtifactStorageKeys.isItem(artifact.getArtifactStorageKey())) {
            return;
        }
        Player player = plugin.getServer().getPlayer(holderId);
        if (player == null) {
            return;
        }
        var inventory = player.getInventory();
        for (org.bukkit.inventory.EquipmentSlot slot : CARRIED_SLOTS) {
            ItemStack item = inventory.getItem(slot);
            if (item == null || !artifact.getArtifactStorageKey().equals(readStorageKey(item))) {
                continue;
            }
            ItemMeta meta = item.getItemMeta();
            String nameBefore = meta.hasDisplayName() ? meta.getDisplayName() : null;
            java.util.List<String> loreBefore = meta.getLore();
            applyPresentation(meta, artifact);
            String nameAfter = meta.hasDisplayName() ? meta.getDisplayName() : null;
            if (Objects.equals(nameBefore, nameAfter) && Objects.equals(loreBefore, meta.getLore())) {
                continue;
            }
            item.setItemMeta(meta);
            inventory.setItem(slot, item);
        }
    }

    private static final java.util.List<org.bukkit.inventory.EquipmentSlot> CARRIED_SLOTS = java.util.List.of(
            org.bukkit.inventory.EquipmentSlot.HAND, org.bukkit.inventory.EquipmentSlot.OFF_HAND,
            org.bukkit.inventory.EquipmentSlot.HEAD, org.bukkit.inventory.EquipmentSlot.CHEST,
            org.bukkit.inventory.EquipmentSlot.LEGS, org.bukkit.inventory.EquipmentSlot.FEET);

    private void applyPresentation(ItemMeta meta, Artifact artifact) {
        var reputation = artifact.getItemReputation();
        java.util.List<obtuseloot.abilities.AbilityDefinition> abilities = plugin.getItemAbilityManager() == null
                ? java.util.List.of() : plugin.getItemAbilityManager().profileFor(artifact, reputation).abilities();
        rank(artifact, abilities);
        PersistentDataContainer names = meta.getPersistentDataContainer();
        // Keep a name the player gave the item in an anvil; replace only our own rendering.
        if (ArtifactPresentation.ours(meta.hasDisplayName() ? meta.getDisplayName() : null, names.get(keys.renderedNameKey(), PersistentDataType.STRING))) {
            meta.setDisplayName(ArtifactPresentation.name(artifact));
            names.set(keys.renderedNameKey(), PersistentDataType.STRING, artifact.getDisplayName());
        }
        // The game's own rarity goes with it, for whatever else reads it.
        try { meta.setRarity(org.bukkit.inventory.ItemRarity.valueOf(artifact.getRarity().name())); }
        catch (RuntimeException | LinkageError unsupported) { /* the name and the first line still say it */ }
        java.util.List<String> narrative = plugin.getLoreEngine() == null
                ? java.util.List.of() : plugin.getLoreEngine().buildLoreLines(artifact, reputation);
        java.util.List<String> rendered = ArtifactPresentation.loreLines(narrative, abilities,
                ability -> plugin.getItemAbilityManager().registry().itemHint(ability, "/ol info lists them all."));
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        Integer previous = pdc.get(keys.renderedLoreLinesKey(), PersistentDataType.INTEGER);
        meta.setLore(ArtifactPresentation.mergeLore(meta.getLore(), previous == null ? 0 : previous, rendered));
        pdc.set(keys.renderedLoreLinesKey(), PersistentDataType.INTEGER, rendered.size());
    }

    /** Ranks an item when its abilities are first known and again when they have changed. */
    private void rank(Artifact artifact, java.util.List<obtuseloot.abilities.AbilityDefinition> abilities) {
        int much = obtuseloot.ecology.Makes.much(abilities);
        if (much < 1 || artifact.ranked(much) || plugin.getLocalEcosystem() == null) return;
        artifact.setRarity(plugin.getLocalEcosystem().pool().makes().rank(much), much);
        if (plugin.getArtifactManager() != null) plugin.getArtifactManager().markDirty(artifact);
    }

    public Artifact resolve(ItemStack item, UUID fallbackOwner) {
        String storageKey = readStorageKey(item);
        if (storageKey != null) {
            if (!ArtifactStorageKeys.isItem(storageKey)) return null;
            Artifact resolved = plugin.getArtifactManager().resolveByStorageKey(storageKey);
            return resolved; // a missing tracked identity must never fall back to another artifact
        }
        if (fallbackOwner != null) {
            return plugin.getArtifactManager().tryGet(fallbackOwner);
        }
        return null;
    }

    /** Bind the held physical item before gameplay. Switching never transfers its history to another item. */
    public Artifact activateHeld(Player player) {
        if (plugin.getEquipmentAbilities() != null) return plugin.getEquipmentAbilities().mainHand(player);
        ItemStack held = player.getInventory().getItemInMainHand();
        if (!isArtifactItem(held)) {
            Artifact previous = plugin.getArtifactManager().getLoadedArtifacts().get(player.getUniqueId());
            if (previous != null && ArtifactStorageKeys.isItem(previous.getArtifactStorageKey())) {
                plugin.getEngineScheduler().flushEvolution(player.getUniqueId());
                plugin.getArtifactManager().unload(player.getUniqueId());
                plugin.getReputationManager().unbindItem(player.getUniqueId());
                plugin.getItemAbilityManager().clearSubscriptions(player.getUniqueId());
                plugin.getCombatContextManager().remove(player.getUniqueId());
            }
            return null;
        }
        try {
            Artifact artifact = resolve(held, null);
            if (artifact == null) return null;
            if (!ArtifactStorageKeys.isItem(artifact.getArtifactStorageKey())) return artifact;
            UUID holder = player.getUniqueId();
            Artifact current = plugin.getArtifactManager().getLoadedArtifacts().get(holder);
            if (current != artifact || !holder.equals(artifact.getOwnerId())
                    || plugin.getReputationManager().getLoadedReputations().get(holder) != artifact.getItemReputation()) {
                UUID previousHolder = artifact.getOwnerId();
                plugin.getEngineScheduler().flushEvolution(holder);
                if (!previousHolder.equals(holder)
                        && plugin.getArtifactManager().getLoadedArtifacts().get(previousHolder) == artifact) {
                    plugin.getEngineScheduler().flushEvolution(previousHolder);
                    plugin.getReputationManager().unbindItem(previousHolder);
                    plugin.getItemAbilityManager().clearSubscriptions(previousHolder);
                    plugin.getCombatContextManager().remove(previousHolder);
                }
                plugin.getArtifactManager().activateItem(holder, artifact);
                plugin.getReputationManager().bindItem(holder, artifact);
                if (current != artifact) plugin.getCombatContextManager().remove(holder);
                plugin.getItemAbilityManager().clearSubscriptions(holder);
                plugin.getItemAbilityManager().rebuildSubscriptions(holder, artifact, artifact.getItemReputation(), "physical-item-activation");
                stampMinimalIdentity(held, artifact);
            }
            return artifact;
        } catch (obtuseloot.persistence.PlayerStateLoadException exception) {
            return null; // the shared load guard reports failures and applies retry backoff
        } catch (RuntimeException exception) {
            plugin.getLogger().log(java.util.logging.Level.SEVERE, "Refusing held artifact for " + player.getUniqueId(), exception);
            return null;
        }
    }


    public String describeItemStorage(ItemStack item) {
        if (item == null) {
            return "none";
        }
        String key = readStorageKey(item);
        if (key == null) {
            return "untracked";
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return "untracked";
        }
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        Integer version = pdc.get(keys.artifactVersionKey(), PersistentDataType.INTEGER);
        return "key=" + key + ", version=" + Objects.toString(version, "?");
    }
}
