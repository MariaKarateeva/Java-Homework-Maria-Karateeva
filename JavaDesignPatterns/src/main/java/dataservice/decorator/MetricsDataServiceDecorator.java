package dataservice.decorator;

import dataservice.api.DataService;
import java.util.Objects;
import java.util.Optional;
import dataservice.sink.MetricSink;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

public final class MetricsDataServiceDecorator extends DataServiceDecorator {
    private final LongSupplier nanoTime;
    private final MetricSink metricSink;

    public MetricsDataServiceDecorator(DataService delegate, LongSupplier nanoTime, MetricSink metricSink) {
        super(delegate);
        this.nanoTime = Objects.requireNonNull(nanoTime, "nanoTime");
        this.metricSink = Objects.requireNonNull(metricSink, "metricSink");
    }

    @Override
    public Optional<String> findDataByKey(String key) {
        return measure("find", () -> delegate.findDataByKey(key));
    }

    @Override
    public void saveData(String key, String data) {
        measure("save", () -> {
            delegate.saveData(key, data);
            return null;
        });
    }

    @Override
    public boolean deleteData(String key) {
        return measure("delete", () -> delegate.deleteData(key));
    }

    private <T> T measure(String operation, Supplier<T> action) {
        long start = nanoTime.getAsLong();
        Throwable delegateFailure = null;
        try {
            return action.get();
        } catch (RuntimeException | Error failure) {
            delegateFailure = failure;
            throw failure;
        } finally {
            try {
                metricSink.record(operation, nanoTime.getAsLong() - start);
            } catch (RuntimeException | Error reportingFailure) {
                if (delegateFailure == null) {
                    throw reportingFailure;
                }
                if (delegateFailure != reportingFailure) {
                    delegateFailure.addSuppressed(reportingFailure);
                }
            }
        }
    }
}