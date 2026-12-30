# TextureFusion (milestone 1)

## Build on GitHub
1. Create a repository on github.com.
2. Unzip this project. In the repository choose "uploading an existing file" (or Add file > Upload files) and drag in everything inside the TextureFusion folder. Commit.
3. Check that `.github/workflows/build.yml` is there. It is a hidden folder on some computers; if missing, use Add file > Create new file, type that path and paste the contents.
4. Open the Actions tab and the latest "Build" run. Download the JAR under Artifacts.
5. If a job fails, open the red step and send me the error text.

## Use
1. Install Fabric Loader and Fabric API, and put the JAR for your version in `mods`.
2. Put resource packs (ZIP or folder) in `resourcepacks`.
3. In a world, press K. Click a texture's button to cycle through the packs that have it.
4. Press Export, then enable "TF - name" under Options > Resource Packs.
5. To re-export, disable that pack first. After re-enabling it, the new textures load.

## Not in this milestone
GUI, sounds, fonts, entity and armor textures, custom models, previews, the styled dark UI, pack creator and library.
