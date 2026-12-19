package io.github.savamiso2.bowconquest.skill;

import io.github.savamiso2.bowconquest.BowConquestPlugin;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

public final class SkillRegistry {
    private final Map<String, Skill> skills = new LinkedHashMap<>();
    public final ShotSkills shots;
    public final Ultimates ultimates;

    public SkillRegistry(BowConquestPlugin plugin) {
        MovementSkills.register(this, plugin);
        IntelSkills.register(this, plugin);
        TerrainSkills.register(this, plugin);
        DisruptSkills.register(this, plugin);
        SupportSkills.register(this, plugin);
        shots = new ShotSkills(this, plugin);
        ultimates = new Ultimates(this, plugin);
    }

    void add(Skill s) {
        if (skills.put(s.id, s) != null) throw new IllegalStateException("duplicate skill " + s.id);
    }

    public Skill get(String id) {
        return skills.get(id);
    }

    public Collection<Skill> all() {
        return skills.values();
    }
}
