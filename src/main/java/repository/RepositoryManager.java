package repository;

public class RepositoryManager {
    private static final Storage<String, String> storage =
            new LazyStorageProxy<>(InMemoryStorage::new);

    private RepositoryManager() {}

    public static Storage<String, String> getInstance() {
        return storage;
    }
}
