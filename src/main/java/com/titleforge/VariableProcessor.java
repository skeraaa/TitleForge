package com.titleforge;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.Random;

public class VariableProcessor {
    private static final Random RANDOM = new Random();

    public static String applyVariables(String input, MinecraftClient client) {
        if (input == null || input.isEmpty()) return "";
        String res = input;

        res = res.replace("{rltime}", LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")));
        while (res.contains("{d20}")) res = res.replaceFirst("\\{d20\\}", String.valueOf(RANDOM.nextInt(20) + 1));
        while (res.contains("{d100}")) res = res.replaceFirst("\\{d100\\}", String.valueOf(RANDOM.nextInt(100) + 1));
        while (res.contains("{d6}")) res = res.replaceFirst("\\{d6\\}", String.valueOf(RANDOM.nextInt(6) + 1));

        if (client != null && client.player != null) {
            PlayerEntity p = client.player;
            res = res.replace("{me}", p.getName().getString());
            res = res.replace("{x}", String.valueOf(p.getBlockX()));
            res = res.replace("{y}", String.valueOf(p.getBlockY()));
            res = res.replace("{z}", String.valueOf(p.getBlockZ()));

            if (client.world != null) {
                String nearest = client.world.getPlayers().stream()
                        .filter(other -> other != p)
                        .min(Comparator.comparingDouble(other -> other.squaredDistanceTo(p)))
                        .map(other -> other.getName().getString())
                        .orElse("None");
                res = res.replace("{nearest}", nearest);

                long ticks = (client.world.getTimeOfDay() + 6000) % 24000;
                int hours = (int) (ticks / 1000);
                int mins = (int) ((ticks % 1000) * 60 / 1000);
                res = res.replace("{time}", String.format("%02d:%02d", hours, mins));

                String dimPath = client.world.getRegistryKey().getValue().getPath();
                String worldName = switch (dimPath) {
                    case "overworld" -> "Overworld";
                    case "the_nether" -> "The Nether";
                    case "the_end" -> "The End";
                    default -> dimPath;
                };
                res = res.replace("{world}", worldName);

                var biomeEntry = client.world.getBiome(p.getBlockPos());
                Identifier biomeId = client.world.getRegistryManager()
                        .getOrThrow(RegistryKeys.BIOME)
                        .getId(biomeEntry.value());
                res = res.replace("{biome}", biomeId != null ? biomeId.getPath() : "unknown");
            }
        }
        return res;
    }

    public static String buildJsonComponent(ForgeStorage.MessageTemplate tpl, String resolvedPrefix, String resolvedText) {
        JsonArray root = new JsonArray();
        root.add("");

        if (!resolvedPrefix.isEmpty()) {
            JsonObject prefObj = new JsonObject();
            prefObj.addProperty("text", resolvedPrefix);
            if (!tpl.prefixColor.isEmpty()) prefObj.addProperty("color", tpl.prefixColor);
            if (tpl.prefixBold) prefObj.addProperty("bold", true);
            root.add(prefObj);
        }

        JsonObject textObj = new JsonObject();
        textObj.addProperty("text", resolvedText);
        if (!tpl.textColor.isEmpty()) textObj.addProperty("color", tpl.textColor);
        if (tpl.textBold) textObj.addProperty("bold", true);
        if (tpl.textItalic) textObj.addProperty("italic", true);
        root.add(textObj);

        return root.toString();
    }
}
