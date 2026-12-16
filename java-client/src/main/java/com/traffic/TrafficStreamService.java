
package com.traffic;

import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.hbase.HBaseConfiguration;
import org.apache.hadoop.hbase.TableName;
import org.apache.hadoop.hbase.client.Connection;
import org.apache.hadoop.hbase.client.ConnectionFactory;
import org.apache.hadoop.hbase.client.Put;
import org.apache.hadoop.hbase.client.Table;
import org.apache.hadoop.hbase.util.Bytes;
import org.springframework.stereotype.Service;

import javax.annotation.PreDestroy;
import java.io.RandomAccessFile;
import java.io.File;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class TrafficStreamService {

    private static final String CSV_FILE =
            "../dataset/processed/traffic_data.csv";

    private static final long MAX_RECORDS = 10000;

    private final AtomicBoolean running =
            new AtomicBoolean(false);

    private final AtomicBoolean paused =
            new AtomicBoolean(false);

    private volatile Thread replayThread;
    private volatile int delayMillis = 1000;

    private volatile long recordsProcessed = 0;
    private volatile String replayId = "";

    public synchronized String startReplay() {

        if (running.get()) {
            return "Replay is already running.";
        }

        recordsProcessed = 0;
        replayId = UUID.randomUUID().toString();

        running.set(true);
        paused.set(false);

        replayThread = new Thread(this::runReplay);
        replayThread.setName("traffic-replay-thread");
        replayThread.setDaemon(true);
        replayThread.start();

        return "Traffic replay started with a new random dataset position. Session limit: 10000 records.";
    }

    private void runReplay() {

        try {
            Configuration config = HBaseConfiguration.create();

            config.set("hbase.zookeeper.quorum", "127.0.0.1");
            config.set("hbase.zookeeper.property.clientPort", "2181");

            File csvFile = new File(CSV_FILE);

            try (Connection connection =
                         ConnectionFactory.createConnection(config);
                 Table streamTable = connection.getTable(
                         TableName.valueOf("traffic_stream"));
                 Table latestTable = connection.getTable(
                         TableName.valueOf("traffic_latest"));
                 RandomAccessFile reader =
                         new RandomAccessFile(csvFile, "r")) {

                long fileLength = reader.length();

                reader.readLine();
                long dataStart = reader.getFilePointer();

                if (fileLength <= dataStart) {
                    throw new Exception("CSV dataset is empty.");
                }

                long randomPosition =
                        ThreadLocalRandom.current().nextLong(
                                dataStart, fileLength);

                reader.seek(randomPosition);

                // Skip the incomplete row at the random position.
                reader.readLine();

                System.out.println(
                        "Replay started from CSV byte position: "
                        + randomPosition);

                long sequence = 0;
                String line;

                while (running.get()
                        && recordsProcessed < MAX_RECORDS
                        && (line = reader.readLine()) != null) {

                    while (paused.get() && running.get()) {
                        Thread.sleep(200);
                    }

                    if (!running.get()) {
                        break;
                    }

                    String[] data = line.split(",");

                    if (data.length < 5) {
                        continue;
                    }

                    String sensorId = data[0];
                    String timestamp = data[1];
                    String datetime = data[2];
                    String speed = data[3];
                    String congestion = data[4];

                    long ingestionTime =
                            System.currentTimeMillis();

                    sequence++;

                    String streamRowKey =
                            sensorId + "#" + timestamp + "#"
                            + replayId + "#" + sequence;

                    Put streamPut =
                            new Put(Bytes.toBytes(streamRowKey));

                    addTrafficColumns(
                            streamPut, sensorId, timestamp,
                            datetime, speed, congestion);

                    streamPut.addColumn(
                            Bytes.toBytes("meta"),
                            Bytes.toBytes("ingestion_time"),
                            Bytes.toBytes(String.valueOf(ingestionTime)));

                    streamPut.addColumn(
                            Bytes.toBytes("meta"),
                            Bytes.toBytes("replay_id"),
                            Bytes.toBytes(replayId));

                    streamPut.addColumn(
                            Bytes.toBytes("meta"),
                            Bytes.toBytes("sequence"),
                            Bytes.toBytes(String.valueOf(sequence)));

                    streamTable.put(streamPut);

                    Put latestPut =
                            new Put(Bytes.toBytes(sensorId));

                    addTrafficColumns(
                            latestPut, sensorId, timestamp,
                            datetime, speed, congestion);

                    latestPut.addColumn(
                            Bytes.toBytes("meta"),
                            Bytes.toBytes("ingestion_time"),
                            Bytes.toBytes(String.valueOf(ingestionTime)));

                    latestPut.addColumn(
                            Bytes.toBytes("meta"),
                            Bytes.toBytes("replay_id"),
                            Bytes.toBytes(replayId));

                    latestTable.put(latestPut);

                    recordsProcessed++;

                    if (recordsProcessed % 500 == 0) {
                        System.out.println(
                                "Replay records processed: "
                                + recordsProcessed);
                    }

                    Thread.sleep(delayMillis);
                }
            }

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();

        } catch (Exception e) {
            e.printStackTrace();

        } finally {
            running.set(false);
            paused.set(false);

            System.out.println(
                    "Replay stopped. Total records processed: "
                    + recordsProcessed);
        }
    }

    private void addTrafficColumns(
            Put put,
            String sensorId,
            String timestamp,
            String datetime,
            String speed,
            String congestion) {

        put.addColumn(
                Bytes.toBytes("traffic"),
                Bytes.toBytes("sensor_id"),
                Bytes.toBytes(sensorId));

        put.addColumn(
                Bytes.toBytes("traffic"),
                Bytes.toBytes("timestamp"),
                Bytes.toBytes(timestamp));

        put.addColumn(
                Bytes.toBytes("traffic"),
                Bytes.toBytes("datetime_utc"),
                Bytes.toBytes(datetime));

        put.addColumn(
                Bytes.toBytes("traffic"),
                Bytes.toBytes("speed"),
                Bytes.toBytes(speed));

        put.addColumn(
                Bytes.toBytes("traffic"),
                Bytes.toBytes("congestion_level"),
                Bytes.toBytes(congestion));
    }

    public String pauseReplay() {

        if (!running.get()) {
            return "No replay is running.";
        }

        paused.set(true);
        return "Replay paused.";
    }

    public String resumeReplay() {

        if (!running.get()) {
            return "No replay is running.";
        }

        paused.set(false);
        return "Replay resumed.";
    }

    public synchronized String stopReplay() {

        running.set(false);
        paused.set(false);

        if (replayThread != null) {
            replayThread.interrupt();
        }

        return "Replay stop requested.";
    }

    public String setReplaySpeed(int speed) {

        if (speed != 1 && speed != 5 && speed != 10) {
            return "Supported speeds are 1x, 5x and 10x.";
        }

        delayMillis = 1000 / speed;

        return "Replay speed set to " + speed + "x.";
    }

    public boolean isRunning() {
        return running.get();
    }

    public boolean isPaused() {
        return paused.get();
    }

    public long getRecordsProcessed() {
        return recordsProcessed;
    }

    public String getReplayId() {
        return replayId;
    }

    @PreDestroy
    public void shutdown() {
        stopReplay();
    }
}
