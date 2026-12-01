package dataservice;

import dataservice.cache.CachePolicies;
import dataservice.cache.CachingDataServiceDecorator;
import dataservice.core.InMemoryDataService;
import dataservice.decorator.LoggingDataServiceDecorator;
import dataservice.decorator.MetricsDataServiceDecorator;
import dataservice.decorator.ValidationDataServiceDecorator;
import dataservice.event.DataEvent;
import dataservice.event.DataOperation;
import dataservice.event.DataServiceListener;
import dataservice.event.ObservableDataServiceDecorator;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class DataServiceTest {
    @Test
    void savesChangesAndDeletesData() {
        var service = new InMemoryDataService();
        assertTrue(service.findDataByKey("name").isEmpty());

        service.saveData("name", "Anna");
        assertEquals(Optional.of("Anna"), service.findDataByKey("name"));

        service.saveData("name", "Maria");
        assertEquals(Optional.of("Maria"), service.findDataByKey("name"));
        assertTrue(service.deleteData("name"));
        assertFalse(service.deleteData("name"));
        assertThrows(NullPointerException.class, () -> service.findDataByKey(null));
    }

    @Test
    void checksKeyAndValue() {
        var storage = new InMemoryDataService();
        var service = new ValidationDataServiceDecorator(storage);

        assertThrows(NullPointerException.class, () -> service.saveData(null, "value"));
        assertThrows(IllegalArgumentException.class, () -> service.saveData("", "value"));
        assertThrows(IllegalArgumentException.class, () -> service.saveData(" ", "value"));
        assertThrows(IllegalArgumentException.class, () -> service.saveData("key", " "));
        assertThrows(IllegalArgumentException.class, () -> service.saveData("key", "a".repeat(1001)));
        assertTrue(storage.findDataByKey("key").isEmpty());

        String value = "a".repeat(1000);
        service.saveData("key", value);
        assertEquals(Optional.of(value), storage.findDataByKey("key"));
    }

    @Test
    void cacheKeepsLookupAndUpdatesAfterWrite() {
        var storage = new InMemoryDataService();
        var service = new CachingDataServiceDecorator(storage, CachePolicies.presentResultsOnly());
        storage.saveData("key", "old");

        assertEquals(Optional.of("old"), service.findDataByKey("key"));
        storage.saveData("key", "new");
        assertEquals(Optional.of("old"), service.findDataByKey("key"));

        service.saveData("key", "updated");
        assertEquals(Optional.of("updated"), service.findDataByKey("key"));
        assertTrue(service.deleteData("key"));
        assertTrue(service.findDataByKey("key").isEmpty());
    }

    @Test
    void policiesTreatMissingValuesDifferently() {
        var storage = new InMemoryDataService();
        var all = new CachingDataServiceDecorator(storage, CachePolicies.allResults());
        var found = new CachingDataServiceDecorator(storage, CachePolicies.presentResultsOnly());

        assertTrue(all.findDataByKey("key").isEmpty());
        assertTrue(found.findDataByKey("key").isEmpty());
        storage.saveData("key", "value");

        assertTrue(all.findDataByKey("key").isEmpty());
        assertEquals(Optional.of("value"), found.findDataByKey("key"));
    }

    @Test
    void logsAndTimesServiceCalls() {
        var logs = new ArrayList<String>();
        var durations = new ArrayList<String>();
        var clock = new AtomicLong();
        var measured = new MetricsDataServiceDecorator(new InMemoryDataService(),
                () -> clock.getAndAdd(5), (operation, time) -> durations.add(operation + "=" + time));
        var service = new LoggingDataServiceDecorator(measured, logs::add);

        service.saveData("key", "value");
        service.findDataByKey("key");
        service.deleteData("key");
        assertThrows(NullPointerException.class, () -> service.findDataByKey(null));

        assertEquals(List.of("save key=key", "find key=key found=true", "delete key=key deleted=true"), logs);
        assertEquals(List.of("save=5", "find=5", "delete=5", "find=5"), durations);
    }

    @Test
    void sendsEventsToSubscribedListener() {
        var service = new ObservableDataServiceDecorator(new InMemoryDataService());
        var events = new ArrayList<DataEvent>();
        DataServiceListener listener = events::add;

        assertTrue(service.addListener(listener));
        assertFalse(service.addListener(listener));
        service.saveData("key", "value");
        service.findDataByKey("key");
        assertTrue(service.deleteData("key"));
        assertFalse(service.deleteData("key"));

        assertEquals(List.of(
                new DataEvent(DataOperation.SAVED, "key", Optional.of("value")),
                new DataEvent(DataOperation.DELETED, "key", Optional.empty())
        ), events);

        assertTrue(service.removeListener(listener));
        service.saveData("key", "another");
        assertEquals(2, events.size());
    }

    @Test
    void decoratorsWorkTogether() {
        var logs = new ArrayList<String>();
        var metrics = new ArrayList<String>();
        var events = new ArrayList<DataEvent>();
        var cache = new CachingDataServiceDecorator(new InMemoryDataService(), CachePolicies.allResults());
        var observable = new ObservableDataServiceDecorator(cache);
        observable.addListener(events::add);
        var measured = new MetricsDataServiceDecorator(observable, () -> 0, (op, time) -> metrics.add(op));
        var service = new ValidationDataServiceDecorator(new LoggingDataServiceDecorator(measured, logs::add));

        assertThrows(IllegalArgumentException.class, () -> service.saveData(" ", "value"));
        assertTrue(logs.isEmpty() && metrics.isEmpty() && events.isEmpty());

        service.saveData("key", "value");
        assertEquals(List.of("save key=key"), logs);
        assertEquals(List.of("save"), metrics);
        assertEquals(List.of(new DataEvent(DataOperation.SAVED, "key", Optional.of("value"))), events);
        assertTrue(service.deleteData("key"));
        assertTrue(service.findDataByKey("key").isEmpty());
        assertEquals(new DataEvent(DataOperation.DELETED, "key", Optional.empty()), events.getLast());
    }
}