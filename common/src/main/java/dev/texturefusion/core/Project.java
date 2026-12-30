package dev.texturefusion.core;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** One saved mix: texture path to source pack file name. */
public final class Project {
    public final String name;
    public final Map<String, String> selections = new TreeMap<>();

    public Project(String name) { this.name = name; }

    public static String safeName(String name) {
        String s = name.replaceAll("[^\\p{L}\\p{N} _-]", "_").strip();
        return s.isEmpty() ? "My Pack" : s;
    }

    public static Project load(Path dir, String name) throws IOException {
        Project project = new Project(name);
        Path file = dir.resolve(safeName(name) + ".properties");
        if (Files.exists(file)) {
            Properties props = new Properties();
            try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) { props.load(in); }
            props.stringPropertyNames().forEach(k -> project.selections.put(k, props.getProperty(k)));
        }
        return project;
    }

    public void save(Path dir) throws IOException {
        Files.createDirectories(dir);
        Properties props = new Properties();
        props.putAll(selections);
        try (Writer out = Files.newBufferedWriter(dir.resolve(safeName(name) + ".properties"), StandardCharsets.UTF_8)) {
            props.store(out, "TextureFusion project");
        }
    }
}
