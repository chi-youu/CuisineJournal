package com.chi__you.cuisinejournal.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.chi__you.cuisinejournal.CuisineJournalLog;
import com.chi__you.cuisinejournal.recipe.CulinaryTags;
import com.chi__you.cuisinejournal.recipe.EligibilityRules;
import net.minecraft.resources.ResourceLocation;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reads and writes the two config documents.
 *
 * <p>Loading is defensive on purpose. A malformed file is renamed aside and
 * replaced with defaults rather than crashing the server, because a config
 * typo must never cost anyone their world; the original is kept so the mistake
 * can be found and fixed.</p>
 */
public final class ConfigManager {
    private static final String SERVER_FILE = "cuisinejournal-server.toml";
    private static final String CLIENT_FILE = "cuisinejournal-client.toml";
    private static final String LEGACY_SERVER_FILE = "cuisinejournal-server.json";
    private static final String LEGACY_CLIENT_FILE = "cuisinejournal-client.json";

    private static final List<String> SERVER_HEADER = List.of(
            "Cuisine Journal - server settings",
            "",
            "Authoritative on the server. In multiplayer only the server's copy",
            "matters; a client's file cannot change progression.",
            "",
            "Values outside a supported range are clamped, not rejected - a typo",
            "must never cost anyone their world. Corrections are written back and",
            "named in the log. A file that cannot be parsed at all is renamed to",
            "*.invalid and replaced with defaults, so the original is recoverable.",
            "",
            "Apply journal/progression changes: /cuisinejournal reload (or /cj reload).",
            "For recipe/tag/datapack changes use Minecraft /reload first.");

    private static final List<String> CLIENT_HEADER = List.of(
            "Cuisine Journal - client settings",
            "",
            "Presentation only. These settings do not change server progression.",
            "foodHud: food slot icons; cookingHud: optional cooking level/XP bar.",
            "recipeHud and sidePanelHud: independent tracker and workstation layouts.",
            "journal: browser preferences; notifications: progression messages.",
            "The old [hud] section is migrated automatically; explicit new keys take precedence.",
            "Edit this file while the game is closed; see CONFIGURATION_AND_COMMANDS.md.");

    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .disableHtmlEscaping()
            .create();

    private static volatile ServerConfig server = new ServerConfig();
    private static volatile ClientConfig client = new ClientConfig();
    private static volatile Path directory;
    private static final Set<Path> writeProtectedFiles = ConcurrentHashMap.newKeySet();
    private static volatile ConfigFileMover configFileMover = Files::move;

    private ConfigManager() {
    }

    public static ServerConfig server() {
        return server;
    }
    public static void restoreRuntime(ServerConfig config){server=config;}
    public static Runnable rollbackPoint() {
        var previous=Toml.read(Toml.write(server,List.of()),ServerConfig.class);
        return () -> server=previous;
    }

    public static ClientConfig client() {
        return client;
    }

    public static void initialize(Path configDirectory) {
        directory = configDirectory;
        reload();
    }

    public static void reload() {
        Path dir = directory;
        if (dir == null) {
            return;
        }
        server = load(dir.resolve(SERVER_FILE), dir.resolve(LEGACY_SERVER_FILE),
                ServerConfig.class, ServerConfig::new, ServerConfig::validate, SERVER_HEADER);
        client = load(dir.resolve(CLIENT_FILE), dir.resolve(LEGACY_CLIENT_FILE),
                ClientConfig.class, ClientConfig::new, ClientConfig::validate, CLIENT_HEADER);
    }

    public static void saveServer(ServerConfig config) {
        if(!saveServerChecked(config))throw new IllegalStateException("Cannot persist server configuration");
    }
    public static void reloadServer() {
        Path dir=directory;if(dir==null)return;
        server=load(dir.resolve(SERVER_FILE),dir.resolve(LEGACY_SERVER_FILE),
                ServerConfig.class,ServerConfig::new,ServerConfig::validate,SERVER_HEADER);
    }

    public static void saveClient(ClientConfig config) {
        config.validate();
        client = config;
        write(CLIENT_FILE, config, CLIENT_HEADER);
    }

    /** Transactional settings must be able to detect persistence failure before committing. */
    public static boolean saveServerChecked(ServerConfig config) {
        config.validate();
        Path dir = directory;
        if (dir == null) return false;
        Path file = dir.resolve(SERVER_FILE);
        if (!write(file, config, SERVER_HEADER)) return false;
        server = config;
        return true;
    }

    @FunctionalInterface
    interface ConfigFileMover {
        void move(Path source, Path target) throws IOException;
    }

    private record MigrationResult<T>(T config, boolean imported) {}

    private interface Validator<T> {
        List<String> validate(T config);
    }

    private static <T> T load(Path file, Path legacy, Class<T> type,
                              java.util.function.Supplier<T> factory,
                              Validator<T> validator, List<String> header) {
        T config;
        if (Files.notExists(file)) {
            // A JSON file from before the format changed is read once and
            // rewritten as TOML, so nobody loses a tuned server by updating.
            boolean existed = Files.exists(legacy);
            MigrationResult<T> migration = existed
                    ? migrate(legacy, type, factory)
                    : new MigrationResult<>(factory.get(), false);
            config = migration.config;
            validator.validate(config);
            if (migration.imported) preserveModeDefaults(type, config);
            else applyNewModeDefaults(type,config);
            if (write(file, config, header) && existed) preserveLegacy(legacy);
            return config;
        }
        try {
            config = Toml.read(Files.readString(file, StandardCharsets.UTF_8), type);
        } catch (IOException | RuntimeException failure) {
            CuisineJournalLog.LOGGER.error("Could not read {}; falling back to defaults.",
                    file.getFileName(), failure);
            quarantine(file);
            config = factory.get();
            validator.validate(config);
            applyNewModeDefaults(type,config);
            write(file, config, header);
            return config;
        }

        List<String> issues = validator.validate(config);
        preserveModeDefaults(type,config);
        if (!issues.isEmpty()) {
            CuisineJournalLog.LOGGER.warn("{} contained {} value(s) outside the supported range:",
                    file.getFileName(), issues.size());
            issues.forEach(issue -> CuisineJournalLog.LOGGER.warn("  {}", issue));
        }
        // Always write back, not only on a correction. A file written by an
        // older build is missing whatever sections have been added since, and
        // leaving it alone means the player silently runs new defaults they
        // cannot see or edit. Rewriting adds the new keys and the comments
        // explaining them, and preserves every value they had already set.
        write(file, config, header);
        return config;
    }
    private static void applyNewModeDefaults(Class<?> type,Object value) {
        if(type==ServerConfig.class) {
            // Mark fresh defaults before a later client/server initialization reads this file as existing.
            FoodModeDefaults.apply((ServerConfig)value,
                    com.chi__you.cuisinejournal.food.CuisineFoodRuntime.active()?"valheim":"vanilla");
        }
    }
    private static void preserveModeDefaults(Class<?> type,Object value) {
        if(type==ServerConfig.class) {
            var config=(ServerConfig)value;
            if(config.foodModeDefaults.lastAppliedMode.isBlank()) {
                FoodModeDefaults.initializeExisting(config,com.chi__you.cuisinejournal.food.CuisineFoodRuntime.active()?"valheim":"vanilla");
                CuisineJournalLog.LOGGER.info("Existing server configuration: preserving flavor/nutrition choices during mode-default migration");
            }
        }
    }

    /**
     * Reads a pre-TOML JSON file, then renames it aside.
     *
     * <p>The old file is kept rather than deleted: if the conversion misreads
     * something, the only copy of a server's tuning should not be gone.</p>
     */
    private static <T> MigrationResult<T> migrate(Path legacy, Class<T> type, java.util.function.Supplier<T> factory) {
        T config;
        boolean imported;
        try (Reader reader = Files.newBufferedReader(legacy, StandardCharsets.UTF_8)) {
            config = GSON.fromJson(reader, type);
            if (type == ClientConfig.class) {
                try (Reader migrationReader = Files.newBufferedReader(legacy, StandardCharsets.UTF_8)) {
                    java.util.Map<String, Object> values = GSON.fromJson(migrationReader,
                            new com.google.gson.reflect.TypeToken<java.util.Map<String, Object>>() {}.getType());
                    if (values != null) {
                        ClientConfig.migrateSections(values);
                        config = GSON.fromJson(GSON.toJson(values), type);
                    }
                }
            }
            if(type==ServerConfig.class)try(Reader migrationReader=Files.newBufferedReader(legacy,StandardCharsets.UTF_8)){
                java.util.Map<String,Object> values=GSON.fromJson(migrationReader,
                        new com.google.gson.reflect.TypeToken<java.util.Map<String,Object>>(){}.getType());
                if(values!=null){ServerConfig.migrateSections(values);config=GSON.fromJson(GSON.toJson(values),type);}
            }
            if (config == null) {
                throw new JsonSyntaxException("file was empty");
            }
            imported = true;
        } catch (IOException | RuntimeException failure) {
            CuisineJournalLog.LOGGER.error("Could not convert {}; starting from defaults.",
                    legacy.getFileName(), failure);
            config = factory.get();
            imported = false;
        }
        return new MigrationResult<>(config, imported);
    }

    private static void quarantine(Path file) {
        try {
            Path backup = file.resolveSibling(file.getFileName() + ".invalid-" + UUID.randomUUID());
            configFileMover.move(file, backup);
            CuisineJournalLog.LOGGER.error("The unreadable file was kept as {}", backup.getFileName());
        } catch (IOException failure) {
            writeProtectedFiles.add(file.toAbsolutePath().normalize());
            CuisineJournalLog.LOGGER.error("Could not set unreadable config {} aside; writes are disabled",
                    file.getFileName(), failure);
        }
    }

    private static void preserveLegacy(Path legacy) {
        Path backup = legacy.resolveSibling(legacy.getFileName() + ".bak");
        try {
            try {
                configFileMover.move(legacy, backup);
            } catch (FileAlreadyExistsException occupied) {
                backup = legacy.resolveSibling(legacy.getFileName() + ".bak-" + UUID.randomUUID());
                configFileMover.move(legacy, backup);
            }
            CuisineJournalLog.LOGGER.info("Preserved legacy config as {}", backup.getFileName());
        } catch (IOException failure) {
            CuisineJournalLog.LOGGER.warn("Could not preserve legacy config {}; source file remains in place",
                    legacy.getFileName(), failure);
        }
    }

    private static boolean isWriteProtected(Path file) {
        return writeProtectedFiles.contains(file.toAbsolutePath().normalize());
    }

    private static void write(String fileName, Object config, List<String> header) {
        Path dir = directory;
        if (dir != null) {
            write(dir.resolve(fileName), config, header);
        }
    }

    private static boolean write(Path file, Object config, List<String> header) {
        if (isWriteProtected(file)) {
            CuisineJournalLog.LOGGER.error("Refusing to overwrite unreadable config {}", file.getFileName());
            return false;
        }
        return com.chi__you.cuisinejournal.recipe.FlavorPresets.writeAtomically(file, Toml.write(config, header));
    }

    /**
     * Translates the compatibility section into recipe-eligibility rules.
     *
     * <p>Ids that fail to parse are reported and dropped rather than silently
     * ignored: a typo in an exclusion list is exactly the kind of thing that
     * otherwise gets blamed on the addon.</p>
     */
    public static EligibilityRules toEligibilityRules(ServerConfig config) {
        EligibilityRules.Builder builder = EligibilityRules.builder()
                .requireEdibleOutput(config.compatibility.requireEdibleOutput)
                .ignoreUnpacking(config.compatibility.ignoreUnpackingRecipes);

        for (String raw : config.compatibility.excludedRecipeTypes) {
            parseId(raw, "excludedRecipeTypes").ifPresent(builder::denyRecipeType);
        }
        for (String raw : config.compatibility.excludedItems) {
            parseId(raw, "excludedItems").ifPresent(builder::denyItem);
        }
        for (String raw : config.compatibility.excludedDishItems) {
            parseId(raw, "excludedDishItems").ifPresent(builder::denyItem);
        }
        config.compatibility.excludedDishPathSuffixes.forEach(builder::denyItemPathSuffix);
        for (String raw : config.compatibility.excludedDishTags) {
            parseId(raw, "excludedDishTags").ifPresent(id ->
                    builder.denyTag(CulinaryTags.item(id.getNamespace(), id.getPath())));
        }
        if (!config.compatibility.trackVanillaRecipes) {
            builder.denyMod("minecraft");
        }
        for (String raw : config.compatibility.excludedMods) {
            builder.denyMod(raw);
        }
        for (String raw : config.compatibility.includedOnlyMods) {
            builder.allowMod(raw);
        }
        for (String raw : config.compatibility.requiredItemTags) {
            parseId(raw, "requiredItemTags")
                    .ifPresent(id -> builder.requireTag(CulinaryTags.item(id.getNamespace(), id.getPath())));
        }
        return builder.build();
    }

    private static java.util.Optional<ResourceLocation> parseId(String raw, String field) {
        ResourceLocation id = ResourceLocation.tryParse(raw);
        if (id == null) {
            CuisineJournalLog.LOGGER.warn("compatibility.{} contains an unparseable id: '{}'", field, raw);
            return java.util.Optional.empty();
        }
        return java.util.Optional.of(id);
    }
}
