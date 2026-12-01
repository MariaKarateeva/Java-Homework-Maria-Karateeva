package dataservice.core;

import dataservice.api.DataService;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class InMemoryDataService implements DataService {
    private final Map<String, String> storage = new HashMap<>();

    @Override
    public Optional<String> findDataByKey(String key) {
        return Optional.ofNullable(storage.get(Objects.requireNonNull(key, "key")));
    }

    @Override
    public void saveData(String key, String data) {
        storage.put(Objects.requireNonNull(key, "key"), Objects.requireNonNull(data, "data"));
    }

    @Override
    public boolean deleteData(String key) {
        return storage.remove(Objects.requireNonNull(key, "key")) != null;
    }
}