package dev.texturefusion.core;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Stream;

/** Finds item and block textures in ZIP and folder resource packs. */
public final class PackScanner {
    public static final String MARKER = "texturefusion.txt";

    public record Pack(String name, Path path, Set<String> textures) {}
    public record Result(Map<String, Pack> packs, List<String> errors) {}
    interface Action<T> { T run(Path root) throws IOException; }

    /** Opens a pack and passes its root (the directory holding pack.mcmeta) to the action. */
    static <T> T open(Path pack, Action<T> action) throws IOException {
        if (Files.isDirectory(pack)) return action.run(root(pack));
        try (FileSystem fs = FileSystems.newFileSystem(pack, (ClassLoader) null)) {
            return action.run(root(fs.getPath("/")));
        }
    }

    private static Path root(Path top) throws IOException {
        if (Files.exists(top.resolve("pack.mcmeta"))) return top;
        try (Stream<Path> children = Files.list(top)) {
            return children.filter(c -> Files.exists(c.resolve("pack.mcmeta"))).findFirst()
                    .orElseThrow(() -> new IOException("no pack.mcmeta found"));
        }
    }

    public static Result scan(Path dir) throws IOException {
        Map<String, Pack> packs = new TreeMap<>();
        List<String> errors = new ArrayList<>();
        Files.createDirectories(dir);
        List<Path> candidates;
        try (Stream<Path> s = Files.list(dir)) {
            candidates = s.filter(p -> Files.isDirectory(p) || p.toString().toLowerCase(Locale.ROOT).endsWith(".zip")).toList();
        }
        for (Path p : candidates) {
            String name = p.getFileName().toString();
            try {
                Set<String> textures = open(p, root -> {
                    if (Files.exists(root.resolve(MARKER))) return null; // our own output
                    Set<String> found = new TreeSet<>();
                    Path assets = root.resolve("assets");
                    if (!Files.isDirectory(assets)) return found;
                    try (Stream<Path> files = Files.walk(assets)) {
                        files.filter(Files::isRegularFile).forEach(f -> {
                            String rel = root.relativize(f).toString().replace('\\', '/');
                            if (rel.matches("assets/[a-z0-9_.-]+/textures/(item|block)/[a-z0-9_./-]+\\.png")) found.add(rel);
                        });
                    }
                    return found;
                });
                if (textures != null) packs.put(name, new Pack(name, p, textures));
            } catch (IOException | RuntimeException e) {
                errors.add(name + ": " + e.getMessage());
            }
        }
        return new Result(packs, errors);
    }
}
