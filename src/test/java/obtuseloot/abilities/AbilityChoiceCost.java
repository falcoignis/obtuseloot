package obtuseloot.abilities;

import obtuseloot.artifacts.Artifact;
import obtuseloot.artifacts.ArtifactSeedFactory;
import obtuseloot.artifacts.EquipmentArchetype;
import obtuseloot.memory.ArtifactMemoryProfile;

import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

/**
 * What choosing a new item's abilities costs, and whether a change to how it is done changed what is chosen.
 *
 * <p>The choice runs on the server's main thread, once for each new item and once more whenever an item's genome
 * changes. Run it by hand with the test classes on the class path:
 * {@code java obtuseloot.abilities.AbilityChoiceCost 3000}. It prints the time one item takes on one thread, and a
 * digest of the abilities given to a fixed run of items: two builds that print the same digest give every one of
 * those items the same abilities. Not a test: a time on one machine says nothing a build could pass or fail on.
 */
public final class AbilityChoiceCost {
    private static final List<EquipmentArchetype> KINDS = List.of(EquipmentArchetype.DIAMOND_AXE, EquipmentArchetype.DIAMOND_SWORD,
            EquipmentArchetype.IRON_PICKAXE, EquipmentArchetype.BOW, EquipmentArchetype.DIAMOND_BOOTS, EquipmentArchetype.IRON_CHESTPLATE,
            EquipmentArchetype.SHIELD, EquipmentArchetype.TRIDENT);

    private AbilityChoiceCost() {
    }

    public static void main(String[] args) throws Exception {
        int count = args.length > 0 ? Integer.parseInt(args[0]) : 3000;
        ProceduralAbilityGenerator generator = new ProceduralAbilityGenerator(new AbilityRegistry().implementedOnly());
        ArtifactMemoryProfile memory = new ArtifactMemoryProfile(0, 0, 0, 0, 0, 0, 0, 0);
        UUID owner = new UUID(1, 2);
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        long[] took = new long[count];
        for (int i = 0; i < count; i++) {
            Artifact item = new Artifact(owner, KINDS.get(i % KINDS.size()));
            item.setArtifactStorageKey("artifact:" + new UUID(7, i));
            new ArtifactSeedFactory().applySeedProfile(item, 1000 + i);
            item.setLatentLineage("lineage-" + (i % 40));
            long from = System.nanoTime();
            List<AbilityDefinition> chosen = generator.generate(item, 3, memory).abilities();
            took[i] = System.nanoTime() - from;
            for (AbilityDefinition ability : chosen) digest.update((ability.id() + "|" + ability.name() + ";").getBytes(java.nio.charset.StandardCharsets.UTF_8));
            digest.update((byte) '\n');
        }
        // The first tenth is the machine warming up and is left out of the times, not of the digest.
        long[] warm = Arrays.copyOfRange(took, count / 10, count);
        Arrays.sort(warm);
        System.out.printf("items %d  digest %s%n", count, HexFormat.of().formatHex(digest.digest()).substring(0, 24));
        System.out.printf("one item: mean %.3f ms  median %.3f ms  95th %.3f ms  99th %.3f ms  longest %.3f ms%n",
                Arrays.stream(warm).average().orElse(0) / 1e6, warm[warm.length / 2] / 1e6, warm[(int) (warm.length * .95)] / 1e6,
                warm[(int) (warm.length * .99)] / 1e6, warm[warm.length - 1] / 1e6);
    }
}
