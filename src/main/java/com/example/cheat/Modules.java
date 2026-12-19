package com.example.cheat;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class Modules {
    public record M(String cat, String name) {}

    public static final String[] CATS = {"Combat", "Movement", "Visuals", "Player"};
    public static final List<M> ALL = List.of(
            new M("Combat", "Aim"), new M("Combat", "KillAura"), new M("Combat", "TriggerBot"),
            new M("Movement", "Fly"), new M("Movement", "Speed"), new M("Movement", "Sprint"), new M("Movement", "HighJump"),
            new M("Visuals", "ESP"), new M("Visuals", "Fullbright"),
            new M("Player", "God"), new M("Player", "NoFall"), new M("Player", "AutoRespawn"));
    public static final Set<String> ON = new HashSet<>();

    public static boolean get(String n) {
        return switch (n) {
            case "Aim" -> Settings.aim;
            case "KillAura" -> Settings.aura;
            case "ESP" -> Settings.esp;
            default -> ON.contains(n);
        };
    }

    public static void set(String n, boolean v) {
        switch (n) {
            case "Aim" -> Settings.aim = v;
            case "KillAura" -> Settings.aura = v;
            case "ESP" -> Settings.esp = v;
            default -> {
                if (v) ON.add(n); else ON.remove(n);
            }
        }
    }

    public static boolean anyOn() {
        return Settings.aim || Settings.aura || Settings.esp || !ON.isEmpty();
    }
}
