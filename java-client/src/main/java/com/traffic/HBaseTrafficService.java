
package com.traffic;

import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.hbase.HBaseConfiguration;
import org.apache.hadoop.hbase.TableName;
import org.apache.hadoop.hbase.client.Connection;
import org.apache.hadoop.hbase.client.ConnectionFactory;
import org.apache.hadoop.hbase.client.Get;
import org.apache.hadoop.hbase.client.Result;
import org.apache.hadoop.hbase.client.Table;
import org.apache.hadoop.hbase.util.Bytes;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

import org.apache.hadoop.hbase.CompareOperator;
import org.apache.hadoop.hbase.filter.BinaryComparator;
import org.apache.hadoop.hbase.filter.FilterList;
import org.apache.hadoop.hbase.filter.PageFilter;
import org.apache.hadoop.hbase.filter.SingleColumnValueFilter;
import org.apache.hadoop.hbase.client.Scan;
import org.apache.hadoop.hbase.client.ResultScanner;
import java.util.ArrayList;
import java.util.List;

@Service
public class HBaseTrafficService {

    public Map<String, String> getRecord(String rowKey) throws Exception {

        Configuration config = HBaseConfiguration.create();

        config.set("hbase.zookeeper.quorum", "127.0.0.1");
        config.set("hbase.zookeeper.property.clientPort", "2181");

        try (Connection connection =
                     ConnectionFactory.createConnection(config);
             Table table =
                     connection.getTable(TableName.valueOf("traffic_data"))) {

            Get get = new Get(Bytes.toBytes(rowKey));
            Result result = table.get(get);

            if (result.isEmpty()) {
                return null;
            }

            Map<String, String> record = new LinkedHashMap<>();

            String[] columns = {
                "sensor_id",
                "timestamp",
                "datetime_utc",
                "speed",
                "congestion_level"
            };

            for (String column : columns) {
                byte[] value = result.getValue(
                    Bytes.toBytes("traffic"),
                    Bytes.toBytes(column)
                );

                record.put(
                    column,
                    value == null ? null : Bytes.toString(value)
                );
            }

            return record;
        }
    }
    public List<Map<String, String>> getRecordsByCongestion(
        String level) throws Exception {

    Configuration config = HBaseConfiguration.create();

    config.set("hbase.zookeeper.quorum", "127.0.0.1");
    config.set("hbase.zookeeper.property.clientPort", "2181");

    List<Map<String, String>> records = new ArrayList<>();

    try (Connection connection =
                 ConnectionFactory.createConnection(config);
         Table table =
                 connection.getTable(TableName.valueOf("traffic_data"))) {

        Scan scan = new Scan();

        SingleColumnValueFilter congestionFilter =
                new SingleColumnValueFilter(
                    Bytes.toBytes("traffic"),
                    Bytes.toBytes("congestion_level"),
                    CompareOperator.EQUAL,
                    new BinaryComparator(Bytes.toBytes(level))
                );

        congestionFilter.setFilterIfMissing(true);

        FilterList filters = new FilterList(
                FilterList.Operator.MUST_PASS_ALL,
                congestionFilter,
                new PageFilter(10)
        );

        scan.setFilter(filters);

        try (ResultScanner scanner = table.getScanner(scan)) {

            for (Result result : scanner) {

                Map<String, String> record = new LinkedHashMap<>();

                String[] columns = {
                    "sensor_id",
                    "timestamp",
                    "datetime_utc",
                    "speed",
                    "congestion_level"
                };

                for (String column : columns) {
                    byte[] value = result.getValue(
                        Bytes.toBytes("traffic"),
                        Bytes.toBytes(column)
                    );

                    record.put(
                        column,
                        value == null ? null : Bytes.toString(value)
                    );
                }

                records.add(record);
            }
        }
    }

    return records;
}
}
