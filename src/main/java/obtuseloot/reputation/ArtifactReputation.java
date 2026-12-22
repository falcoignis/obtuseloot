package obtuseloot.reputation;

import obtuseloot.abilities.AbilityFamily;
import java.util.EnumMap;
import java.util.stream.Collectors;

public class ArtifactReputation {
    private final EnumMap<AbilityFamily, Double> utilityExperience =
            new EnumMap<>(AbilityFamily.class);

    /** Carry fractional utility and penalties across windows/restarts; one net utility unit earns one point. */
    public void recordUtilityExperience(AbilityFamily family, double delta) {
        if (!Double.isFinite(delta)) throw new IllegalArgumentException("Non-finite utility experience");
        double credit = utilityExperience.getOrDefault(family, 0.0D) + delta;
        if (!Double.isFinite(credit)) throw new IllegalArgumentException("Utility experience overflow");
        int points = credit > 0 ? Math.toIntExact((long) Math.floor(credit)) : 0;
        switch (family) {
            case PRECISION -> precision = Math.addExact(precision, points);
            case BRUTALITY -> brutality = Math.addExact(brutality, points);
            case SURVIVAL -> survival = Math.addExact(survival, points);
            case MOBILITY -> mobility = Math.addExact(mobility, points);
            case CHAOS -> chaos = Math.addExact(chaos, points);
            case CONSISTENCY -> consistency = Math.addExact(consistency, points);
        }
        utilityExperience.put(family, credit - points);
    }

    public String encodeUtilityExperience() {
        return utilityExperience.entrySet().stream().map(entry -> entry.getKey().name() + "=" + entry.getValue())
                .collect(Collectors.joining(";"));
    }

    public void restoreUtilityExperience(String encoded) {
        var restored = new EnumMap<AbilityFamily, Double>(AbilityFamily.class);
        if (encoded != null && !encoded.isBlank()) {
            for (String segment : encoded.split(";")) {
                String[] fields = segment.split("=", -1);
                if (fields.length != 2) throw new IllegalArgumentException("Malformed utility experience");
                var family = AbilityFamily.valueOf(fields[0]);
                double value = Double.parseDouble(fields[1]);
                if (!Double.isFinite(value) || value >= 1 || restored.putIfAbsent(family, value) != null) {
                    throw new IllegalArgumentException("Invalid utility experience balance");
                }
            }
        }
        utilityExperience.clear();
        utilityExperience.putAll(restored);
    }
    private int precision;
    private int brutality;
    private int survival;
    private int mobility;
    private int chaos;
    private int consistency;
    private int kills;
    private int bossKills;
    private int recentKillChain;
    private long lastKillTimestamp;
    private long lastCombatTimestamp;
    private int survivalStreak;

    public void recordPrecision() { precision++; }
    public void recordBrutality() { brutality++; }
    public void recordSurvival() { survival++; survivalStreak++; }
    public void recordMobility() { mobility++; }
    public void recordChaos() { chaos++; }
    public void recordConsistency() { consistency++; }
    public void recordKill() { kills++; lastKillTimestamp = System.currentTimeMillis(); }
    public void recordBossKill() { bossKills++; }
    public void recordKillChain(int chainSize) { recentKillChain = Math.max(recentKillChain, chainSize); }

    public void decayVolatileStats(double factor) {
        precision = (int) Math.floor(precision * factor);
        brutality = (int) Math.floor(brutality * factor);
        survival = (int) Math.floor(survival * factor);
        mobility = (int) Math.floor(mobility * factor);
        chaos = (int) Math.floor(chaos * factor);
        consistency = (int) Math.floor(consistency * factor);
    }

    public void applySoftFloor() {
        precision = Math.max(precision, 0);
        brutality = Math.max(brutality, 0);
        survival = Math.max(survival, 0);
        mobility = Math.max(mobility, 0);
        chaos = Math.max(chaos, 0);
        consistency = Math.max(consistency, 0);
    }

    // The item's current fight. Not saved: a fight does not outlive a restart.
    private long fightStartedAt;
    private int preciseHits;
    private final java.util.Set<obtuseloot.memory.ArtifactMemoryEvent> fightMemories =
            java.util.EnumSet.noneOf(obtuseloot.memory.ArtifactMemoryEvent.class);

    /** Combat with this item. A fight ends once a whole combat window passes without any; true when this starts one. */
    public boolean enterFight(long now, long combatWindowMs) {
        boolean starts = fightStartedAt == 0L || now - lastCombatTimestamp > combatWindowMs;
        if (starts) {
            fightStartedAt = now;
            preciseHits = 0;
            fightMemories.clear();
        }
        lastCombatTimestamp = now;
        return starts;
    }
    public long fightDuration(long now) { return now - fightStartedAt; }
    /** Precise hits in a row, this one included. */
    public int recordAimedHit(boolean precise) { return preciseHits = precise ? preciseHits + 1 : 0; }
    /** True only once in each fight. */
    public boolean firstInFight(obtuseloot.memory.ArtifactMemoryEvent event) { return fightMemories.add(event); }

    public void resetOnDeath() {
        fightStartedAt = 0L;
        recentKillChain = 0;
        survivalStreak = 0;
        chaos += 2;
        consistency = Math.max(0, consistency - 1);
    }

    public int getTotalScore() {
        return precision + brutality + survival + mobility + chaos + consistency + (kills * 2) + (bossKills * 5);
    }

    // Compatibility accessors.
    public int precision() { return precision; }
    public int brutality() { return brutality; }
    public int survival() { return survival; }
    public int mobility() { return mobility; }
    public int chaos() { return chaos; }
    public int consistency() { return consistency; }
    public int kills() { return kills; }
    public int bossKills() { return bossKills; }
    public int score() { return getTotalScore(); }

    public int getPrecision() { return precision; }
    public void setPrecision(int precision) { this.precision = precision; }
    public int getBrutality() { return brutality; }
    public void setBrutality(int brutality) { this.brutality = brutality; }
    public int getSurvival() { return survival; }
    public void setSurvival(int survival) { this.survival = survival; }
    public int getMobility() { return mobility; }
    public void setMobility(int mobility) { this.mobility = mobility; }
    public int getChaos() { return chaos; }
    public void setChaos(int chaos) { this.chaos = chaos; }
    public int getConsistency() { return consistency; }
    public void setConsistency(int consistency) { this.consistency = consistency; }
    public int getKills() { return kills; }
    public void setKills(int kills) { this.kills = kills; }
    public int getBossKills() { return bossKills; }
    public void setBossKills(int bossKills) { this.bossKills = bossKills; }
    public int getRecentKillChain() { return recentKillChain; }
    public void setRecentKillChain(int recentKillChain) { this.recentKillChain = recentKillChain; }
    public long getLastKillTimestamp() { return lastKillTimestamp; }
    public void setLastKillTimestamp(long lastKillTimestamp) { this.lastKillTimestamp = lastKillTimestamp; }
    public long getLastCombatTimestamp() { return lastCombatTimestamp; }
    public void setLastCombatTimestamp(long lastCombatTimestamp) { this.lastCombatTimestamp = lastCombatTimestamp; }
    public int getSurvivalStreak() { return survivalStreak; }
    public void setSurvivalStreak(int survivalStreak) { this.survivalStreak = survivalStreak; }
}
