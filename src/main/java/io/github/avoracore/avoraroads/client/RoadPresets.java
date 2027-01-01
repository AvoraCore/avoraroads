// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads.client;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.JsonOps;
import io.github.avoracore.avoraroads.AvoraRoads;
import io.github.avoracore.avoraroads.planner.RoadPreset;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;

/** The player's presets: one JSON file each in {@code config/avoraroads/presets}, so they can be passed on. */
final class RoadPresets {
    private static final Logger LOGGER = LogUtils.getLogger();
    static final int MAX_NAME = 32;
    private static final String END = ".json";

    private RoadPresets() {}

    static boolean validName(String name) {
        return name.length() <= MAX_NAME && name.matches("[\\p{L}\\p{N}_-]([\\p{L}\\p{N} _-]*[\\p{L}\\p{N}_-])?");
    }

    /** Names in alphabetical order. */
    static List<String> names() {
        try {
            Path folder = folder();
            Files.createDirectories(folder);
            try (Stream<Path> files = Files.list(folder)) {
                return files.map(f -> f.getFileName().toString()).filter(n -> n.endsWith(END))
                        .map(n -> n.substring(0, n.length() - END.length())).filter(RoadPresets::validName)
                        .sorted(String.CASE_INSENSITIVE_ORDER).toList();
            }
        } catch (IOException e) {
            LOGGER.error("Cannot read the road presets", e);
            return List.of();
        }
    }

    static RoadPreset load(String name) throws IOException {
        try {
            return RoadPreset.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(file(name)))).getOrThrow(IOException::new);
        } catch (JsonParseException e) {
            throw new IOException(e);
        }
    }

    static void save(String name, RoadPreset preset) throws IOException {
        String json = new GsonBuilder().setPrettyPrinting().create().toJson(RoadPreset.CODEC.encodeStart(JsonOps.INSTANCE, preset).getOrThrow());
        Files.createDirectories(folder());
        Files.writeString(file(name), json);
    }

    /** Fails if {@code to} exists already. */
    static void rename(String from, String to) throws IOException {
        Files.move(file(from), file(to));
    }

    static void delete(String name) throws IOException {
        Files.delete(file(name));
    }

    private static Path folder() {
        return FMLPaths.CONFIGDIR.get().resolve(AvoraRoads.MODID).resolve("presets");
    }

    private static Path file(String name) throws IOException {
        if (!validName(name)) {
            throw new IOException("Invalid preset name: " + name);
        }
        return folder().resolve(name + END);
    }
}
