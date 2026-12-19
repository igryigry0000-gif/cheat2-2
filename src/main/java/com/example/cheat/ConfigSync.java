package com.example.cheat;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

/** Читает настройки из внешнего приложения и отдаёт ему статус мода. */
public class ConfigSync {
    private static final Path CFG = FabricLoader.getInstance().getConfigDir().resolve("spcheats.json");
    private static final Path STATUS = FabricLoader.getInstance().getConfigDir().resolve("spcheats_status.json");
    private static long lastModified = -1;
    private static int counter = 0;

    public static void poll(boolean singleplayer) {
        counter++;
        try {
            if (Files.exists(CFG)) {
                long m = Files.getLastModifiedTime(CFG).toMillis();
                if (m != lastModified) {
                    lastModified = m;
                    JsonObject o = JsonParser.parseString(Files.readString(CFG)).getAsJsonObject();
                    if (o.has("aim")) Settings.aim = o.get("aim").getAsBoolean();
                    if (o.has("aura")) Settings.aura = o.get("aura").getAsBoolean();
                    if (o.has("esp")) Settings.esp = o.get("esp").getAsBoolean();
                    if (o.has("range")) Settings.range = Math.max(2f, Math.min(6f, o.get("range").getAsFloat()));
                    if (o.has("espRange")) Settings.espRange = Math.max(8f, Math.min(64f, o.get("espRange").getAsFloat()));
                    if (o.has("aimSmooth")) Settings.aimSmooth = Math.max(0.05f, Math.min(1f, o.get("aimSmooth").getAsFloat()));
                    if (o.has("rotMode")) Settings.rotMode = Math.floorMod(o.get("rotMode").getAsInt(), 3);
                    if (o.has("turnSpeed")) Settings.turnSpeed = Math.max(5f, Math.min(90f, o.get("turnSpeed").getAsFloat()));
                    if (o.has("mods")) {
                        Modules.ON.clear();
                        for (com.google.gson.JsonElement e : o.getAsJsonArray("mods")) Modules.ON.add(e.getAsString());
                    }
                    if (o.has("targetMode")) Settings.targetMode = Math.floorMod(o.get("targetMode").getAsInt(), 3);
                }
            }
            if (counter % 4 == 0) {
                Files.writeString(STATUS, "{\"alive\":true,\"singleplayer\":" + singleplayer
                        + ",\"time\":" + System.currentTimeMillis() + "}");
            }
        } catch (Exception ignored) {
        }
    }
}
