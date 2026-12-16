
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

public class HBaseConnectionTest {

    public static void main(String[] args) {

        try {
            Configuration config = HBaseConfiguration.create();

            config.set("hbase.zookeeper.quorum", "127.0.0.1");
            config.set("hbase.zookeeper.property.clientPort", "2181");

            Connection connection = ConnectionFactory.createConnection(config);

            Table table = connection.getTable(TableName.valueOf("traffic_data"));

            Get get = new Get(Bytes.toBytes("TEST_SENSOR#1330560000"));

            Result result = table.get(get);

            System.out.println("Connected to HBase successfully!");

            System.out.println("Speed: " +
                Bytes.toString(result.getValue(
                    Bytes.toBytes("traffic"),
                    Bytes.toBytes("speed")
                ))
            );

            System.out.println("Congestion Level: " +
                Bytes.toString(result.getValue(
                    Bytes.toBytes("traffic"),
                    Bytes.toBytes("congestion_level")
                ))
            );

            table.close();
            connection.close();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
