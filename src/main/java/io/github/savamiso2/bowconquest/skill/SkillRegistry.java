package io.github.savamiso2.bowconquest.skill;

import io.github.savamiso2.bowconquest.BowConquestPlugin;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

public final class SkillRegistry {
    private final Map<String, Skill> skills = new LinkedHashMap<>();
    public final Kits kits;

    public SkillRegistry(BowConquestPlugin plugin) {
        kits = new Kits(this, plugin);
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
