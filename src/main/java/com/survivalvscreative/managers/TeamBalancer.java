package com.survivalvscreative.managers;

import com.survivalvscreative.models.Team;

import java.util.*;

/** Logika murni pembagian tim. Selisih maksimal 1, kecuali admin memaksa lewat forceteam. */
public final class TeamBalancer {
    private TeamBalancer() {
    }

    public static Map<UUID, Team> assign(Collection<UUID> players, Map<UUID, Team> forced, Random random) {
        Map<UUID, Team> result = new LinkedHashMap<>();
        List<UUID> free = new ArrayList<>();
        int survival = 0;
        int creative = 0;
        for (UUID id : players) {
            Team team = forced.get(id);
            if (team == null) {
                free.add(id);
                continue;
            }
            result.put(id, team);
            if (team == Team.SURVIVAL) survival++;
            else creative++;
        }
        Collections.shuffle(free, random);
        for (UUID id : free) {
            Team team;
            if (survival < creative) team = Team.SURVIVAL;
            else if (creative < survival) team = Team.CREATIVE;
            else team = random.nextBoolean() ? Team.SURVIVAL : Team.CREATIVE;
            result.put(id, team);
            if (team == Team.SURVIVAL) survival++;
            else creative++;
        }
        return result;
    }
}
