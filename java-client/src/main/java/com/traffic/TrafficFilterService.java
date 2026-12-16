
package com.traffic;

import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.hbase.HBaseConfiguration;
import org.apache.hadoop.hbase.CompareOperator;
import org.apache.hadoop.hbase.TableName;
import org.apache.hadoop.hbase.client.Connection;
import org.apache.hadoop.hbase.client.ConnectionFactory;
import org.apache.hadoop.hbase.client.Result;
import org.apache.hadoop.hbase.client.ResultScanner;
import org.apache.hadoop.hbase.client.Scan;
import org.apache.hadoop.hbase.client.Table;
import org.apache.hadoop.hbase.filter.BinaryComparator;
import org.apache.hadoop.hbase.filter.SingleColumnValueFilter;
import org.apache.hadoop.hbase.util.Bytes;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class TrafficFilterService {

    private Configuration getConfiguration() {

        Configuration config = HBaseConfiguration.create();

        config.set("hbase.zookeeper.quorum", "127.0.0.1");
        config.set("hbase.zookeeper.property.clientPort", "2181");

        return config;
    }

    // SERVER-SIDE FILTER: HIGH CONGESTION READINGS

    public List<Map<String, String>> getHighCongestionReadings()
            throws Exception {

        List<Map<String, String>> readings = new ArrayList<>();

        try (Connection connection =
                     ConnectionFactory.createConnection(getConfiguration());
             Table table = connection.getTable(
                     TableName.valueOf("traffic_stream"))) {

            Scan scan = new Scan();

            // Retrieve only the required columns.

            String[] columns = {
                    "sensor_id",
                    "timestamp",
                    "speed",
                    "congestion_level"
            };

            for (String column : columns) {

                scan.addColumn(
                        Bytes.toBytes("traffic"),
                        Bytes.toBytes(column)
                );
            }

            scan.addColumn(
                    Bytes.toBytes("meta"),
                    Bytes.toBytes("ingestion_time")
            );

            // HBase server-side filter.
            // Only rows with congestion_level = HIGH are returned.

            SingleColumnValueFilter highFilter =
                    new SingleColumnValueFilter(
                            Bytes.toBytes("traffic"),
                            Bytes.toBytes("congestion_level"),
                            CompareOperator.EQUAL,
                            new BinaryComparator(Bytes.toBytes("HIGH"))
                    );

            // Exclude rows where the congestion column is missing.

            highFilter.setFilterIfMissing(true);

            scan.setFilter(highFilter);

            scan.setCaching(100);

            try (ResultScanner scanner = table.getScanner(scan)) {

                for (Result result : scanner) {

                    Map<String, String> reading =
                            new LinkedHashMap<>();

                    for (String column : columns) {

                        byte[] value = result.getValue(
                                Bytes.toBytes("traffic"),
                                Bytes.toBytes(column)
                        );

                        reading.put(
                                column,
                                value == null
                                        ? null
                                        : Bytes.toString(value)
                        );
                    }

                    byte[] ingestionValue = result.getValue(
                            Bytes.toBytes("meta"),
                            Bytes.toBytes("ingestion_time")
                    );

                    reading.put(
                            "ingestion_time",
                            ingestionValue == null
                                    ? null
                                    : Bytes.toString(ingestionValue)
                    );

                    readings.add(reading);
                }
            }
        }

        return readings;
    }
}
