package dev.texturefusion.core;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/** Writes a standalone resource pack ZIP. Source packs are only read. */
public final class PackExporter {
    private static final long MAX_FILE = 32L << 20;

    public record Result(Path file, int written, List<String> missing) {}

    public static Result export(Project project, Map<String, PackScanner.Pack> packs, Path outDir, int format) throws IOException {
        Path target = outDir.resolve("TF - " + Project.safeName(project.name) + ".zip");
        if (Files.exists(target)) {
            try (ZipFile old = new ZipFile(target.toFile())) {
                if (old.getEntry(PackScanner.MARKER) == null)
                    throw new IOException(target.getFileName() + " was not made by TextureFusion, so it was not overwritten");
            }
        }
        Map<String, List<String>> bySource = new TreeMap<>();
        project.selections.forEach((texture, source) -> bySource.computeIfAbsent(source, k -> new ArrayList<>()).add(texture));

        List<String> missing = new ArrayList<>();
        int[] written = {0};
        Files.createDirectories(outDir);
        Path temp = Files.createTempFile(outDir, "tf-", ".tmp");
        try {
            try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(temp))) {
                String description = ("TextureFusion: " + project.name).replace("\\", "\\\\").replace("\"", "\\\"");
                put(zip, "pack.mcmeta", ("{\"pack\":{\"description\":\"" + description + "\",\"min_format\":" + format
                        + ",\"max_format\":" + format + "}}").getBytes(StandardCharsets.UTF_8));
                put(zip, PackScanner.MARKER, new byte[0]);
                for (var group : bySource.entrySet()) {
                    PackScanner.Pack pack = packs.get(group.getKey());
                    if (pack == null) { missing.addAll(group.getValue()); continue; }
                    PackScanner.open(pack.path(), root -> {
                        for (String texture : group.getValue()) {
                            Path file = root.resolve(texture);
                            if (!pack.textures().contains(texture) || !Files.isRegularFile(file) || Files.size(file) > MAX_FILE) {
                                missing.add(texture);
                                continue;
                            }
                            put(zip, texture, Files.readAllBytes(file));
                            Path meta = root.resolve(texture + ".mcmeta"); // animation and other metadata
                            if (Files.isRegularFile(meta) && Files.size(meta) <= MAX_FILE) put(zip, texture + ".mcmeta", Files.readAllBytes(meta));
                            written[0]++;
                        }
                        return null;
                    });
                }
            }
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
        return new Result(target, written[0], missing);
    }

    private static void put(ZipOutputStream zip, String name, byte[] data) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(data);
        zip.closeEntry();
    }
}
