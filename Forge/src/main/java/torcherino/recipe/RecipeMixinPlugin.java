package torcherino.recipe;

import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/** Reads untransformed resources only. Loading GT classes here would interfere with Mixin. */
public final class RecipeMixinPlugin implements IMixinConfigPlugin {
    private static final System.Logger LOG = System.getLogger("torcherino-recipe");
    private static final String TARGET = "com.gregtechceu.gtceu.api.machine.trait.RecipeLogic";
    // Pin the inspected method bodies as well as their signatures, including the predicate and iterator.
    private static final Map<String, String> CLASSES = Map.of(
            "machine/trait/RecipeLogic", "90f17ba0deaf466b58b7d6ab94dae9d1f9d585f9802f5b9a7094fb558efd7f27",
            "recipe/GTRecipeType", "cb952fcc62bde0bba93160122b802056f4abdd05856ae296465746619ed79010",
            "recipe/lookup/RecipeIterator", "c0c3fc65e7fa7b26a43d06bde14d50d7a48ddc7123ec4f2cbe90b33242a3fc4e",
            "recipe/RecipeHelper", "ba016924408d9538c3714c5ce451f9e01cafd552d089f6b914c47e3c1296a5b8");

    @Override
    public boolean shouldApplyMixin(String target, String mixin) {
        if (mixin.equals("CwuMixin") || mixin.endsWith(".CwuMixin")) {
            try {
                var gt = LoadingModList.get().getMods().stream()
                        .filter(mod -> mod.getModId().equals("gtceu")).findFirst().orElse(null);
                boolean eligible = gt != null && "7.4.1".equals(gt.getVersion().toString());
                LOG.log(System.Logger.Level.INFO, "Torcherino GT Cwu mixin eligible: " + eligible);
                return eligible;
            } catch (Exception | LinkageError failure) {
                LOG.log(System.Logger.Level.WARNING, "Skipping Torcherino GT Cwu mixin", failure);
                return false;
            }
        }
        if (!TARGET.equals(target)) return false;
        try {
            var gt = LoadingModList.get().getMods().stream()
                    .filter(mod -> mod.getModId().equals("gtceu")).findFirst().orElse(null);
            if (gt == null) return false;
            var file = gt.getOwningFile().getFile();
            boolean enabled = compatible(gt.getVersion().toString(),
                    FMLPaths.CONFIGDIR.get().resolve("torcherino-recipe.toml"), path -> file.findResource(path));
            LOG.log(System.Logger.Level.INFO, "Torcherino GT recipe optimization eligible: " + enabled);
            return enabled;
        } catch (Exception | LinkageError failure) {
            LOG.log(System.Logger.Level.WARNING, "Skipping Torcherino GT recipe optimization", failure);
            return false;
        }
    }

    static boolean compatible(String version, Path config, Function<String, Path> resource)
            throws IOException, NoSuchAlgorithmException {
        if (!"7.4.1".equals(version)) return false;
        if (Files.notExists(config)) {
            Files.writeString(config, "# Restart after changing this option.\nenableGTRecipeOptimization = true\n",
                    StandardOpenOption.CREATE_NEW);
        }
        // Accept exactly one supported key. Malformed or duplicate settings disable this optional mixin.
        List<String> settings = Files.readAllLines(config).stream()
                .map(line -> line.split("#", 2)[0].strip()).filter(line -> !line.isEmpty()).toList();
        if (settings.size() != 1 || !settings.get(0).matches("enableGTRecipeOptimization\\s*=\\s*true")) {
            return false;
        }
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        for (var entry : CLASSES.entrySet()) {
            Path path = resource.apply("com/gregtechceu/gtceu/api/" + entry.getKey() + ".class");
            if (!Files.isRegularFile(path)) return false;
            byte[] hash = digest.digest(Files.readAllBytes(path));
            if (!HexFormat.of().formatHex(hash).equals(entry.getValue())) return false;
        }
        return true;
    }

    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String name, ClassNode node, String mixin, IMixinInfo info) {}
    @Override public void postApply(String name, ClassNode node, String mixin, IMixinInfo info) {}
}
