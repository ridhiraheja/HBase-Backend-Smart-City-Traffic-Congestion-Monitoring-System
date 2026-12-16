
package com.traffic;

import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.hbase.HBaseConfiguration;
import org.apache.hadoop.hbase.TableName;
import org.apache.hadoop.hbase.client.BufferedMutator;
import org.apache.hadoop.hbase.client.BufferedMutatorParams;
import org.apache.hadoop.hbase.client.Connection;
import org.apache.hadoop.hbase.client.ConnectionFactory;
import org.apache.hadoop.hbase.client.Mutation;
import org.apache.hadoop.hbase.client.Put;
import org.apache.hadoop.hbase.util.Bytes;

import java.io.BufferedReader;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.List;

public class TrafficDataLoader {

    public static void main(String[] args) {

        String csvFile = "../dataset/processed/traffic_data.csv";
        int batchSize = 1000;

        try {
            Configuration config = HBaseConfiguration.create();

            config.set("hbase.zookeeper.quorum", "127.0.0.1");
            config.set("hbase.zookeeper.property.clientPort", "2181");

            Connection connection =
                ConnectionFactory.createConnection(config);

            BufferedMutatorParams params =
                new BufferedMutatorParams(
                    TableName.valueOf("traffic_data")
                ).writeBufferSize(4 * 1024 * 1024);

            BufferedMutator mutator =
                connection.getBufferedMutator(params);

            BufferedReader reader =
                new BufferedReader(new FileReader(csvFile));

            String line;
            reader.readLine();

            List<Mutation> batch = new ArrayList<>();
            int count = 0;

            while ((line = reader.readLine()) != null) {

                String[] data = line.split(",");

                String sensorId = data[0];
                String timestamp = data[1];
                String datetime = data[2];
                String speed = data[3];
                String congestion = data[4];

                String rowKey = sensorId + "#" + timestamp;

                Put put = new Put(Bytes.toBytes(rowKey));

                put.addColumn(Bytes.toBytes("traffic"),
                    Bytes.toBytes("sensor_id"),
                    Bytes.toBytes(sensorId));

                put.addColumn(Bytes.toBytes("traffic"),
                    Bytes.toBytes("timestamp"),
                    Bytes.toBytes(timestamp));

                put.addColumn(Bytes.toBytes("traffic"),
                    Bytes.toBytes("datetime_utc"),
                    Bytes.toBytes(datetime));

                put.addColumn(Bytes.toBytes("traffic"),
                    Bytes.toBytes("speed"),
                    Bytes.toBytes(speed));

                put.addColumn(Bytes.toBytes("traffic"),
                    Bytes.toBytes("congestion_level"),
                    Bytes.toBytes(congestion));

                batch.add(put);

                if (batch.size() >= batchSize) {
                    mutator.mutate(batch);
                    mutator.flush();

                    count += batch.size();
                    batch.clear();

                    System.out.println("Records successfully written: " + count);
                }
            }

            if (!batch.isEmpty()) {
                mutator.mutate(batch);
                count += batch.size();
            }

            mutator.flush();

            System.out.println("Total records inserted: " + count);

            reader.close();
            mutator.close();
            connection.close();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
