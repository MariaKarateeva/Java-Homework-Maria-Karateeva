package dataservice.decorator;

import dataservice.api.DataService;
import java.util.Objects;
import java.util.Optional;

public final class ValidationDataServiceDecorator extends DataServiceDecorator {
    private static final int MAX_DATA_LENGTH = 1000;

    public ValidationDataServiceDecorator(DataService delegate) {
        super(delegate);
    }

    @Override
    public Optional<String> findDataByKey(String key) {
        requireNonBlank(key, "key");
        return delegate.findDataByKey(key);
    }

    @Override
    public void saveData(String key, String data) {
        requireNonBlank(key, "key");
        requireNonBlank(data, "data");
        if (data.length() > MAX_DATA_LENGTH) {
            throw new IllegalArgumentException("data must not exceed 1000 characters");
        }
        delegate.saveData(key, data);
    }

    @Override
    public boolean deleteData(String key) {
        requireNonBlank(key, "key");
        return delegate.deleteData(key);
    }

    private static void requireNonBlank(String value, String field) {
        if (Objects.requireNonNull(value, field).isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
    }
}