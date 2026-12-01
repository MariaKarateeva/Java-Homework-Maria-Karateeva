package dataservice.event;

import dataservice.api.DataService;
import java.util.Objects;
import java.util.Optional;
import dataservice.decorator.DataServiceDecorator;
import java.util.ArrayList;
import java.util.List;

public final class ObservableDataServiceDecorator extends DataServiceDecorator {
    private final List<DataServiceListener> listeners = new ArrayList<>();

    public ObservableDataServiceDecorator(DataService delegate) {
        super(delegate);
    }

    public boolean addListener(DataServiceListener listener) {
        Objects.requireNonNull(listener, "listener");
        if (listeners.stream().anyMatch(registered -> registered == listener)) {
            return false;
        }
        return listeners.add(listener);
    }

    public boolean removeListener(DataServiceListener listener) {
        Objects.requireNonNull(listener, "listener");
        return listeners.removeIf(registered -> registered == listener);
    }

    @Override
    public Optional<String> findDataByKey(String key) {
        return delegate.findDataByKey(key);
    }

    @Override
    public void saveData(String key, String data) {
        delegate.saveData(key, data);
        publish(new DataEvent(DataOperation.SAVED, key, Optional.of(data)));
    }

    @Override
    public boolean deleteData(String key) {
        boolean deleted = delegate.deleteData(key);
        if (deleted) {
            publish(new DataEvent(DataOperation.DELETED, key, Optional.empty()));
        }
        return deleted;
    }

    private void publish(DataEvent event) {
        for (DataServiceListener listener : List.copyOf(listeners)) {
            listener.onDataChanged(event);
        }
    }
}