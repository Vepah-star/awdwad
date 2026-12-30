import dev.texturefusion.core.*;
import java.io.*;
import java.nio.file.*;
import java.util.zip.*;

public class CoreTest {
    static void zip(Path file, String... pairs) throws IOException {
        try (ZipOutputStream z = new ZipOutputStream(Files.newOutputStream(file))) {
            for (int i = 0; i < pairs.length; i += 2) {
                z.putNextEntry(new ZipEntry(pairs[i]));
                z.write(pairs[i + 1].getBytes());
            }
        }
    }
    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("tf");
        String sword = "assets/minecraft/textures/item/diamond_sword.png";
        String stone = "assets/minecraft/textures/block/stone.png";
        zip(dir.resolve("A.zip"), "pack.mcmeta", "{}", sword, "A-sword", sword + ".mcmeta", "anim");
        zip(dir.resolve("B.zip"), "nested/pack.mcmeta", "{}", "nested/" + stone, "B-stone", "nested/" + sword, "B-sword");
        Files.writeString(dir.resolve("broken.zip"), "not a zip");
        var scan = PackScanner.scan(dir);
        check(scan.packs().size() == 2 && scan.errors().size() == 1, "scan " + scan);

        Project p = new Project("My Mix");
        p.selections.put(sword, "A.zip");
        p.selections.put(stone, "B.zip");
        p.selections.put("assets/minecraft/textures/item/bow.png", "gone.zip");
        p.save(dir.resolve("cfg"));
        check(Project.load(dir.resolve("cfg"), "My Mix").selections.equals(p.selections), "reload");

        PackExporter.export(p, scan.packs(), dir, 88);
        var out = PackExporter.export(p, scan.packs(), dir, 88); // re-export over our own file
        check(out.written() == 2 && out.missing().size() == 1, "counts " + out);
        try (ZipFile z = new ZipFile(out.file().toFile())) {
            check(new String(z.getInputStream(z.getEntry(sword)).readAllBytes()).equals("A-sword"), "sword source");
            check(new String(z.getInputStream(z.getEntry(stone)).readAllBytes()).equals("B-stone"), "stone source");
            check(z.getEntry(sword + ".mcmeta") != null && z.getEntry("pack.mcmeta") != null, "metadata");
        }
        check(PackScanner.scan(dir).packs().size() == 2, "own output is hidden");
        zip(dir.resolve("TF - Keep.zip"), "pack.mcmeta", "{}");
        try { PackExporter.export(new Project("Keep"), scan.packs(), dir, 88); check(false, "overwrote"); }
        catch (IOException expected) {}
        System.out.println("All core tests passed");
    }
}
