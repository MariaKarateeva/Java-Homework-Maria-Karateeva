package dataservice;

import dataservice.api.DataService;
import dataservice.cache.CachePolicies;
import dataservice.cache.CachingDataServiceDecorator;
import dataservice.core.InMemoryDataService;
import dataservice.decorator.LoggingDataServiceDecorator;
import dataservice.decorator.MetricsDataServiceDecorator;
import dataservice.decorator.ValidationDataServiceDecorator;
import dataservice.event.ObservableDataServiceDecorator;
import dataservice.sink.LogSink;
import dataservice.sink.MetricSink;

public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        LogSink logs = System.out::println;
        MetricSink metrics = (operation, elapsed) -> System.out.printf("%s: %d ns%n", operation, elapsed);
        DataService storage = new InMemoryDataService();
        DataService cached = new CachingDataServiceDecorator(storage, CachePolicies.presentResultsOnly());
        ObservableDataServiceDecorator observable = new ObservableDataServiceDecorator(cached);
        DataService service = new ValidationDataServiceDecorator(
                new LoggingDataServiceDecorator(
                        new MetricsDataServiceDecorator(observable, System::nanoTime, metrics),
                        logs));

        observable.addListener(event -> System.out.println(event));
        service.saveData("language", "Java 25");
        service.findDataByKey("language");
        service.deleteData("language");
    }
}