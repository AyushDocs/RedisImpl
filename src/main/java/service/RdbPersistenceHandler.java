package service;

import conf.ConfigurationConstants;
import repository.RdbCodec;
import repository.Storage;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;

public final class RdbPersistenceHandler {

    private RdbPersistenceHandler() {}

    public static boolean loadIfPresent(Storage<String, String> storage) throws IOException {
        return loadIfPresent(storage, Path.of(ConfigurationConstants.RDB_FILE_PATH));
    }

    public static boolean isNewerThan(Path otherPath) throws IOException {
        Path rdbPath = Path.of(ConfigurationConstants.RDB_FILE_PATH);
        return Files.exists(rdbPath)
                && (!Files.exists(otherPath)
                || Files.getLastModifiedTime(rdbPath).compareTo(Files.getLastModifiedTime(otherPath)) > 0);
    }

    public static boolean loadIfPresent(Storage<String, String> storage, Path path) throws IOException {
        Objects.requireNonNull(storage, "storage");
        Objects.requireNonNull(path, "path");
        if (!Files.exists(path)) {
            return false;
        }

        storage.restoreSnapshot(RdbCodec.decode(Files.readAllBytes(path)));
        return true;
    }

    public static void save(Storage<String, String> storage) throws IOException {
        save(storage, Path.of(ConfigurationConstants.RDB_FILE_PATH));
    }

    public static void save(Storage<String, String> storage, Path path) throws IOException {
        Objects.requireNonNull(storage, "storage");
        Objects.requireNonNull(path, "path");
        Path absolutePath = path.toAbsolutePath();
        Path parent = absolutePath.getParent();
        Files.createDirectories(parent);

        Path temporaryFile = Files.createTempFile(parent, absolutePath.getFileName().toString(), ".tmp");
        try {
            Files.write(temporaryFile, RdbCodec.encode(storage.saveSnapshot()));
            try {
                Files.move(temporaryFile, absolutePath,
                        StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporaryFile, absolutePath, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporaryFile);
        }
    }
}
