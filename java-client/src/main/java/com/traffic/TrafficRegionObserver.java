
package com.traffic;

import org.apache.hadoop.hbase.CoprocessorEnvironment;
import org.apache.hadoop.hbase.client.Put;
import org.apache.hadoop.hbase.coprocessor.ObserverContext;
import org.apache.hadoop.hbase.coprocessor.RegionCoprocessor;
import org.apache.hadoop.hbase.coprocessor.RegionCoprocessorEnvironment;
import org.apache.hadoop.hbase.coprocessor.RegionObserver;
import org.apache.hadoop.hbase.wal.WALEdit;

import java.io.IOException;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

public class TrafficRegionObserver
        implements RegionCoprocessor, RegionObserver {

    private static final AtomicLong PUT_COUNTER =
            new AtomicLong(0);

    @Override
    public Optional<RegionObserver> getRegionObserver() {
        return Optional.of(this);
    }

    @Override
    public void start(CoprocessorEnvironment environment)
            throws IOException {

        System.out.println(
                "TrafficRegionObserver started successfully."
        );
    }

    @Override
    public void stop(CoprocessorEnvironment environment)
            throws IOException {

        System.out.println(
                "TrafficRegionObserver stopped."
        );
    }

    @Override
    public void prePut(
            ObserverContext<RegionCoprocessorEnvironment> context,
            Put put,
            WALEdit edit) throws IOException {

        long count = PUT_COUNTER.incrementAndGet();

        System.out.println(
                "Traffic Region Observer: Put operation received. Total observed puts: "
                        + count
        );
    }
}
