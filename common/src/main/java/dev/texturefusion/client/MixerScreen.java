package dev.texturefusion.client;

import dev.texturefusion.core.*;
import java.io.IOException;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Milestone 1 mixer: standard widgets only, shared by both versions. */
public class MixerScreen extends Screen {
    private final int format;
    private final Path packDir = FabricLoader.getInstance().getGameDir().resolve("resourcepacks");
    private final Path projectDir = FabricLoader.getInstance().getConfigDir().resolve("texturefusion");
    private final List<AbstractWidget> rows = new ArrayList<>();
    private Map<String, PackScanner.Pack> packs = Map.of();
    private Project project = new Project("My Pack");
    private String category = "item", query = "", status = "";
    private int page;
    private StringWidget statusLine;

    public MixerScreen(int format) {
        super(Component.literal("TextureFusion"));
        this.format = format;
    }

    private Button button(String label, int x, int y, int w, Runnable action) {
        return addRenderableWidget(Button.builder(Component.literal(label), b -> action.run()).bounds(x, y, w, 20).build());
    }

    @Override
    protected void init() {
        rows.clear();
        int left = width / 2 - 155;
        EditBox name = addRenderableWidget(new EditBox(font, left, 8, 200, 20, Component.literal("Pack name")));
        name.setValue(project.name);
        button("Save / Load", left + 205, 8, 105, () -> switchProject(name.getValue()));
        button("Items", left, 32, 50, () -> category("item"));
        button("Blocks", left + 52, 32, 50, () -> category("block"));
        EditBox search = addRenderableWidget(new EditBox(font, left + 106, 32, 204, 20, Component.literal("Search")));
        search.setHint(Component.literal("Search textures"));
        search.setValue(query);
        search.setResponder(value -> { query = value.toLowerCase(Locale.ROOT); page = 0; refresh(); });
        int y = height - 26;
        button("<", left, y, 24, () -> { page--; refresh(); });
        button(">", left + 26, y, 24, () -> { page++; refresh(); });
        button("Reset tab", left + 54, y, 76, this::resetTab);
        button("Rescan", left + 134, y, 60, this::scan);
        button("Export", left + 198, y, 112, this::export);
        statusLine = addRenderableWidget(new StringWidget(left, height - 40, 310, 10, Component.literal(status), font));
        if (packs.isEmpty()) scan(); else refresh();
    }

    private void say(String message) {
        status = message;
        statusLine.setMessage(Component.literal(message));
    }

    private void category(String next) { category = next; page = 0; refresh(); }

    private void resetTab() {
        project.selections.keySet().removeIf(t -> t.contains("/textures/" + category + "/"));
        save();
        refresh();
    }

    private boolean save() {
        try { project.save(projectDir); return true; }
        catch (IOException e) { say("Could not save: " + e.getMessage()); return false; }
    }

    private void switchProject(String name) {
        if (!save()) return;
        try {
            project = Project.load(projectDir, name);
            say("Editing " + name);
            refresh();
        } catch (IOException | IllegalArgumentException e) { say("Could not load: " + e.getMessage()); }
    }

    private void scan() {
        say("Scanning resource packs...");
        CompletableFuture.supplyAsync(() -> {
            try { return PackScanner.scan(packDir); }
            catch (IOException e) { throw new java.io.UncheckedIOException(e); }
        }).whenComplete((result, error) -> minecraft.execute(() -> {
            if (error != null) { say("Scan failed: " + error.getMessage()); return; }
            packs = result.packs();
            say(packs.size() + " packs found" + (result.errors().isEmpty() ? "" : ", " + result.errors().size() + " unreadable (see log)"));
            result.errors().forEach(e -> System.err.println("[TextureFusion] " + e));
            refresh();
        }));
    }

    private void export() {
        if (!save()) return;
        Project copy = new Project(project.name);
        copy.selections.putAll(project.selections);
        Map<String, PackScanner.Pack> available = packs;
        say("Exporting...");
        CompletableFuture.runAsync(() -> {
            String message;
            try {
                PackExporter.Result r = PackExporter.export(copy, available, packDir, format);
                message = "Exported " + r.written() + " textures, " + r.missing().size() + " missing. Enable it in Resource Packs.";
            } catch (IOException | RuntimeException e) {
                message = "Export failed (disable this pack first): " + e.getMessage();
                System.err.println("[TextureFusion] " + e);
            }
            String done = message;
            minecraft.execute(() -> say(done));
        });
    }

    /** Rebuilds only the texture list, so the search box keeps focus. */
    private void refresh() {
        rows.forEach(this::removeWidget);
        rows.clear();
        Map<String, List<String>> sources = new TreeMap<>();
        packs.values().forEach(p -> p.textures().stream()
                .filter(t -> t.contains("/textures/" + category + "/") && t.contains(query))
                .forEach(t -> sources.computeIfAbsent(t, k -> new ArrayList<>()).add(p.name())));
        List<String> textures = new ArrayList<>(sources.keySet());
        int perPage = Math.max(1, (height - 100) / 22);
        page = Math.max(0, Math.min(page, (textures.size() - 1) / perPage));
        int left = width / 2 - 155, y = 56;
        for (String texture : textures.stream().skip((long) page * perPage).limit(perPage).toList()) {
            String shortName = texture.substring(texture.indexOf("/textures/") + 10 + category.length() + 1, texture.length() - 4);
            rows.add(addRenderableWidget(new StringWidget(left, y + 5, 150, 10, Component.literal(shortName), font)));
            String chosen = project.selections.get(texture);
            rows.add(button(chosen == null ? "Default" : chosen, left + 155, y, 155, () -> cycle(texture, sources.get(texture))));
            y += 22;
        }
    }

    private void cycle(String texture, List<String> options) {
        String current = project.selections.get(texture);
        int next = options.indexOf(current) + 1;
        if (next >= options.size()) project.selections.remove(texture);
        else project.selections.put(texture, options.get(next));
        save();
        refresh();
    }

    @Override
    public void onClose() {
        save();
        super.onClose();
    }
}
