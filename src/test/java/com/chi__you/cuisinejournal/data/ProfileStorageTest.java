package com.chi__you.cuisinejournal.data;

import com.chi__you.cuisinejournal.culinary.CulinaryProfile;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.UUID;

public final class ProfileStorageTest {
    private static int checks;

    public static void main(String[] args) throws Exception {
        Path world = Files.createTempDirectory("cuisinejournal-profile-protection");
        UUID player = UUID.randomUUID();
        Path profileFile = world.resolve("cuisinejournal/players").resolve(player + ".dat");
        Files.createDirectories(profileFile.getParent());
        byte[] unreadable = { 1, 2, 3, 4 };
        Files.write(profileFile, unreadable);

        ProfileStorage blocked = new ProfileStorage(world,
                (file, backup) -> { throw new AccessDeniedException(file.toString()); });
        CulinaryProfile fallback = blocked.load(player);
        check(!blocked.save(fallback), "unreadable profile cannot be replaced if isolation fails");
        check(Arrays.equals(unreadable, Files.readAllBytes(profileFile)), "failed isolation preserves the source bytes");
        fallback.markDirty();
        check(!blocked.save(fallback), "later autosaves remain blocked for the unreadable profile");
        check(blocked.preserveUnsaved(fallback), "new progress can be saved to a separate recovery file");
        check(Arrays.equals(unreadable, Files.readAllBytes(profileFile)), "recovery copy does not replace the source");

        try (var copies = Files.list(profileFile.getParent())) {
            Path saved = copies.filter(p -> p.getFileName().toString().startsWith(player + ".unsaved-")).findFirst().orElseThrow();
            try (var input = Files.newInputStream(saved)) {
                check(net.minecraft.nbt.NbtIo.readCompressed(input, net.minecraft.nbt.NbtAccounter.create(64L * 1024 * 1024)).equals(fallback.save()), "recovery file contains the complete fallback profile");
            }
        }

        Path temporarilyMoved = profileFile.resolveSibling(profileFile.getFileName() + ".held");
        Files.move(profileFile, temporarilyMoved);
        check(blocked.load(player).playerId().equals(player), "missing protected profile returns a fallback");
        check(!blocked.save(fallback), "a temporarily missing protected profile remains write-protected");
        Files.move(temporarilyMoved, profileFile);

        UUID validPlayer = UUID.randomUUID();
        Path validFile = profileFile.resolveSibling(validPlayer + ".dat");
        Files.write(validFile, unreadable);
        CulinaryProfile validFallback = blocked.load(validPlayer);
        check(!blocked.save(validFallback), "second failed isolation is write-protected");
        ProfileStorage externalWriter = new ProfileStorage(world);
        check(externalWriter.save(new CulinaryProfile(validPlayer)), "a separate storage can create a valid profile fixture");
        blocked.load(validPlayer); // The manager can still hold the original fallback.
        byte[] validProfileBytes = Files.readAllBytes(validFile);
        validFallback.markDirty();
        check(!blocked.save(validFallback), "a later successful load does not unprotect a cached fallback");
        check(Arrays.equals(validProfileBytes, Files.readAllBytes(validFile)), "protected save leaves the valid file unchanged");
        check(blocked.delete(validPlayer), "explicit profile deletion clears the write protection");
        check(blocked.save(validFallback), "a new profile can be saved after explicit deletion");

        final boolean[] quarantineInvoked = { false };
        ProfileStorage recovered = new ProfileStorage(world, (file, backup) -> {
            quarantineInvoked[0] = true;
            Files.move(file, backup);
        });
        CulinaryProfile replacement = recovered.load(player);
        check(quarantineInvoked[0], "quarantine uses the configured mover");
        try (var files = Files.list(profileFile.getParent())) {
            check(files.anyMatch(path -> path.getFileName().toString().startsWith(player + ".dat.corrupt-")),
                    "successful isolation retains the unreadable source under a unique name");
        }
        check(recovered.save(replacement), "profile can be saved after isolation succeeds");
        check(recovered.load(player).playerId().equals(player), "replacement profile remains readable");
        System.out.println("ProfileStorageTest: " + checks + " checks passed");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        checks++;
    }
}
