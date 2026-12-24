package obtuseloot.integrations;

import dev.aurelium.auraskills.api.AuraSkillsApi;
import dev.aurelium.auraskills.api.user.SkillsUser;
import org.bukkit.entity.Player;

import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/** Only touched with AuraSkills enabled. Its own call shows the text and holds back its health and mana line meanwhile. */
final class AuraSkillsStateLine implements StateLine.Owner {
    static final int SECONDS = 3;
    private final Function<UUID, SkillsUser> users;
    AuraSkillsStateLine() { this(id -> AuraSkillsApi.get().getUser(id)); }
    AuraSkillsStateLine(Function<UUID, SkillsUser> users) { this.users = users; }
    @Override public boolean show(Player player, String legacyText) {
        var user = users.apply(player.getUniqueId());
        if (user == null || !user.isLoaded()) return false;
        user.sendActionBar(legacyText, SECONDS, TimeUnit.SECONDS);
        return true;
    }
}
