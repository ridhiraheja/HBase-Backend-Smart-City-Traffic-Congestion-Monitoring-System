
package com.traffic;

import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.hbase.HBaseConfiguration;
import org.apache.hadoop.hbase.TableName;
import org.apache.hadoop.hbase.client.Connection;
import org.apache.hadoop.hbase.client.ConnectionFactory;
import org.apache.hadoop.hbase.client.Result;
import org.apache.hadoop.hbase.client.ResultScanner;
import org.apache.hadoop.hbase.client.Scan;
import org.apache.hadoop.hbase.client.Table;
import org.apache.hadoop.hbase.util.Bytes;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class TrafficAnalyticsService {

    private static final double SUDDEN_SPEED_DROP = 10.0;
    private static final double TREND_CHANGE_THRESHOLD = 5.0;
    private static final int PERSISTENT_HIGH_READINGS = 2;
    private static final int HOTSPOT_RECENT_READINGS = 20;

    private Configuration getConfiguration() {

        Configuration config = HBaseConfiguration.create();

        config.set("hbase.zookeeper.quorum", "127.0.0.1");
        config.set("hbase.zookeeper.property.clientPort", "2181");

        return config;
    }

    // LIVE CONGESTION OVERVIEW

    public Map<String, Object> getLiveOverview() throws Exception {

        Map<String, Object> overview = new LinkedHashMap<>();

        long high = 0;
        long moderate = 0;
        long low = 0;
        long total = 0;
        long latestIngestionTime = 0;

        try (Connection connection =
                     ConnectionFactory.createConnection(getConfiguration());
             Table streamTable = connection.getTable(
                     TableName.valueOf("traffic_stream"));
             Table latestTable = connection.getTable(
                     TableName.valueOf("traffic_latest"))) {

            Scan streamScan = new Scan();

            streamScan.addColumn(
                    Bytes.toBytes("meta"),
                    Bytes.toBytes("ingestion_time"));

            try (ResultScanner scanner =
                         streamTable.getScanner(streamScan)) {

                for (Result result : scanner) {

                    total++;

                    byte[] value = result.getValue(
                            Bytes.toBytes("meta"),
                            Bytes.toBytes("ingestion_time"));

                    if (value != null) {

                        long time = Long.parseLong(
                                Bytes.toString(value));

                        if (time > latestIngestionTime) {
                            latestIngestionTime = time;
                        }
                    }
                }
            }

            Scan latestScan = new Scan();

            latestScan.addColumn(
                    Bytes.toBytes("traffic"),
                    Bytes.toBytes("congestion_level"));

            try (ResultScanner scanner =
                         latestTable.getScanner(latestScan)) {

                for (Result result : scanner) {

                    byte[] value = result.getValue(
                            Bytes.toBytes("traffic"),
                            Bytes.toBytes("congestion_level"));

                    if (value == null) {
                        continue;
                    }

                    String level = Bytes.toString(value);

                    if ("HIGH".equals(level)) {
                        high++;
                    } else if ("MODERATE".equals(level)) {
                        moderate++;
                    } else if ("LOW".equals(level)) {
                        low++;
                    }
                }
            }
        }

        overview.put("totalStreamedRecords", total);
        overview.put("uniqueSensors", high + moderate + low);
        overview.put("highCongestionSensors", high);
        overview.put("moderateCongestionSensors", moderate);
        overview.put("lowCongestionSensors", low);
        overview.put("lastIngestionTime", latestIngestionTime);

        return overview;
    }

    // LATEST SENSOR UPDATES

    public List<Map<String, String>> getLatestSensors()
            throws Exception {

        List<Map<String, String>> sensors = new ArrayList<>();

        try (Connection connection =
                     ConnectionFactory.createConnection(getConfiguration());
             Table table = connection.getTable(
                     TableName.valueOf("traffic_latest"))) {

            Scan scan = new Scan();

            String[] columns = {
                    "sensor_id",
                    "timestamp",
                    "datetime_utc",
                    "speed",
                    "congestion_level"
            };

            for (String column : columns) {

                scan.addColumn(
                        Bytes.toBytes("traffic"),
                        Bytes.toBytes(column));
            }

            scan.addColumn(
                    Bytes.toBytes("meta"),
                    Bytes.toBytes("ingestion_time"));

            try (ResultScanner scanner = table.getScanner(scan)) {

                for (Result result : scanner) {

                    Map<String, String> sensor =
                            new LinkedHashMap<>();

                    for (String column : columns) {

                        byte[] value = result.getValue(
                                Bytes.toBytes("traffic"),
                                Bytes.toBytes(column));

                        sensor.put(
                                column,
                                value == null
                                        ? null
                                        : Bytes.toString(value));
                    }

                    byte[] ingestionValue = result.getValue(
                            Bytes.toBytes("meta"),
                            Bytes.toBytes("ingestion_time"));

                    sensor.put(
                            "ingestion_time",
                            ingestionValue == null
                                    ? "0"
                                    : Bytes.toString(ingestionValue));

                    sensors.add(sensor);
                }
            }
        }

        sensors.sort((a, b) ->
                Long.compare(
                        Long.parseLong(b.get("ingestion_time")),
                        Long.parseLong(a.get("ingestion_time"))
                )
        );

        if (sensors.size() > 20) {
            return new ArrayList<>(sensors.subList(0, 20));
        }

        return sensors;
    }

    // TRAFFIC HOTSPOT DETECTION
    // Uses the latest 20 ingested readings per sensor.

    public List<Map<String, Object>> getTrafficHotspots()
            throws Exception {

        Map<String, List<Map<String, Object>>> sensorReadings =
                new HashMap<>();

        try (Connection connection =
                     ConnectionFactory.createConnection(getConfiguration());
             Table table = connection.getTable(
                     TableName.valueOf("traffic_stream"))) {

            Scan scan = new Scan();

            scan.addColumn(
                    Bytes.toBytes("traffic"),
                    Bytes.toBytes("sensor_id"));

            scan.addColumn(
                    Bytes.toBytes("traffic"),
                    Bytes.toBytes("timestamp"));

            scan.addColumn(
                    Bytes.toBytes("traffic"),
                    Bytes.toBytes("speed"));

            scan.addColumn(
                    Bytes.toBytes("traffic"),
                    Bytes.toBytes("congestion_level"));

            scan.addColumn(
                    Bytes.toBytes("meta"),
                    Bytes.toBytes("ingestion_time"));

            try (ResultScanner scanner = table.getScanner(scan)) {

                for (Result result : scanner) {

                    byte[] sensorValue = result.getValue(
                            Bytes.toBytes("traffic"),
                            Bytes.toBytes("sensor_id"));

                    byte[] timestampValue = result.getValue(
                            Bytes.toBytes("traffic"),
                            Bytes.toBytes("timestamp"));

                    byte[] speedValue = result.getValue(
                            Bytes.toBytes("traffic"),
                            Bytes.toBytes("speed"));

                    byte[] levelValue = result.getValue(
                            Bytes.toBytes("traffic"),
                            Bytes.toBytes("congestion_level"));

                    byte[] ingestionValue = result.getValue(
                            Bytes.toBytes("meta"),
                            Bytes.toBytes("ingestion_time"));

                    if (sensorValue == null ||
                            timestampValue == null ||
                            speedValue == null ||
                            levelValue == null ||
                            ingestionValue == null) {
                        continue;
                    }

                    try {

                        String sensorId = Bytes.toString(sensorValue);

                        long timestamp = Long.parseLong(
                                Bytes.toString(timestampValue));

                        long ingestionTime = Long.parseLong(
                                Bytes.toString(ingestionValue));

                        double speed = Double.parseDouble(
                                Bytes.toString(speedValue));

                        String level = Bytes.toString(levelValue);

                        Map<String, Object> reading =
                                new LinkedHashMap<>();

                        reading.put("timestamp", timestamp);
                        reading.put("ingestionTime", ingestionTime);
                        reading.put("speed", speed);
                        reading.put("level", level);

                        sensorReadings.computeIfAbsent(
                                sensorId,
                                key -> new ArrayList<>()
                        ).add(reading);

                    } catch (NumberFormatException e) {
                        // Skip records containing invalid numeric values.
                    }
                }
            }
        }

        List<Map<String, Object>> hotspots =
                new ArrayList<>();

        for (Map.Entry<String, List<Map<String, Object>>> entry
                : sensorReadings.entrySet()) {

            String sensorId = entry.getKey();

            List<Map<String, Object>> readings = entry.getValue();

            // Sort by ingestion time, newest first.

            readings.sort((a, b) -> {

                int comparison = Long.compare(
                        (Long) b.get("ingestionTime"),
                        (Long) a.get("ingestionTime")
                );

                if (comparison == 0) {
                    return Long.compare(
                            (Long) b.get("timestamp"),
                            (Long) a.get("timestamp")
                    );
                }

                return comparison;
            });

            // Select the latest 20 ingested readings.

            int recentCount = Math.min(
                    HOTSPOT_RECENT_READINGS,
                    readings.size()
            );

            if (recentCount == 0) {
                continue;
            }

            int highReadings = 0;
            double totalSpeed = 0.0;

            for (int i = 0; i < recentCount; i++) {

                Map<String, Object> reading = readings.get(i);

                double speed = (Double) reading.get("speed");

                String level = (String) reading.get("level");

                totalSpeed += speed;

                if ("HIGH".equals(level)) {
                    highReadings++;
                }
            }

            double highPercentage =
                    (highReadings * 100.0) / recentCount;

            double averageSpeed =
                    totalSpeed / recentCount;

            Map<String, Object> stats =
                    new LinkedHashMap<>();

            stats.put("sensorId", sensorId);
            stats.put("totalReadings", recentCount);
            stats.put("highReadings", highReadings);

            stats.put(
                    "highCongestionPercentage",
                    Math.round(highPercentage * 100.0) / 100.0
            );

            stats.put(
                    "averageSpeed",
                    Math.round(averageSpeed * 100.0) / 100.0
            );

            hotspots.add(stats);
        }

        // Rank by HIGH congestion percentage.
        // If percentages are equal, lower average speed ranks first.

        hotspots.sort((a, b) -> {

            double firstPercentage =
                    (Double) a.get("highCongestionPercentage");

            double secondPercentage =
                    (Double) b.get("highCongestionPercentage");

            int percentageComparison =
                    Double.compare(
                            secondPercentage,
                            firstPercentage
                    );

            if (percentageComparison != 0) {
                return percentageComparison;
            }

            double firstSpeed =
                    (Double) a.get("averageSpeed");

            double secondSpeed =
                    (Double) b.get("averageSpeed");

            return Double.compare(firstSpeed, secondSpeed);
        });

        if (hotspots.size() > 10) {
            return new ArrayList<>(hotspots.subList(0, 10));
        }

        return hotspots;
    }

    // CONGESTION TREND AND ALERT ENGINE
    // Compares the two most recently ingested readings per sensor.

    public Map<String, Object> getTrafficTrendsAndAlerts()
            throws Exception {

        Map<String, List<TrafficReading>> sensorReadings =
                new HashMap<>();

        try (Connection connection =
                     ConnectionFactory.createConnection(getConfiguration());
             Table table = connection.getTable(
                     TableName.valueOf("traffic_stream"))) {

            Scan scan = new Scan();

            scan.addColumn(
                    Bytes.toBytes("traffic"),
                    Bytes.toBytes("sensor_id"));

            scan.addColumn(
                    Bytes.toBytes("traffic"),
                    Bytes.toBytes("timestamp"));

            scan.addColumn(
                    Bytes.toBytes("traffic"),
                    Bytes.toBytes("speed"));

            scan.addColumn(
                    Bytes.toBytes("traffic"),
                    Bytes.toBytes("congestion_level"));

            scan.addColumn(
                    Bytes.toBytes("meta"),
                    Bytes.toBytes("ingestion_time"));

            try (ResultScanner scanner = table.getScanner(scan)) {

                for (Result result : scanner) {

                    byte[] sensorValue = result.getValue(
                            Bytes.toBytes("traffic"),
                            Bytes.toBytes("sensor_id"));

                    byte[] timestampValue = result.getValue(
                            Bytes.toBytes("traffic"),
                            Bytes.toBytes("timestamp"));

                    byte[] speedValue = result.getValue(
                            Bytes.toBytes("traffic"),
                            Bytes.toBytes("speed"));

                    byte[] levelValue = result.getValue(
                            Bytes.toBytes("traffic"),
                            Bytes.toBytes("congestion_level"));

                    byte[] ingestionValue = result.getValue(
                            Bytes.toBytes("meta"),
                            Bytes.toBytes("ingestion_time"));

                    if (sensorValue == null ||
                            timestampValue == null ||
                            speedValue == null ||
                            levelValue == null ||
                            ingestionValue == null) {
                        continue;
                    }

                    try {

                        String sensorId = Bytes.toString(sensorValue);

                        long timestamp = Long.parseLong(
                                Bytes.toString(timestampValue));

                        long ingestionTime = Long.parseLong(
                                Bytes.toString(ingestionValue));

                        double speed = Double.parseDouble(
                                Bytes.toString(speedValue));

                        String level = Bytes.toString(levelValue);

                        TrafficReading reading =
                                new TrafficReading(
                                        timestamp,
                                        ingestionTime,
                                        speed,
                                        level
                                );

                        sensorReadings.computeIfAbsent(
                                sensorId,
                                key -> new ArrayList<>()
                        ).add(reading);

                    } catch (NumberFormatException e) {
                        // Skip records containing invalid numeric values.
                    }
                }
            }
        }

        List<Map<String, Object>> alerts =
                new ArrayList<>();

        int analyzedSensors = 0;
        int suddenDrops = 0;
        int persistentCongestion = 0;
        int improvingSensors = 0;
        int worseningSensors = 0;
        int stableSensors = 0;

        // Analyze readings sensor by sensor.

        for (Map.Entry<String, List<TrafficReading>> entry :
                sensorReadings.entrySet()) {

            String sensorId = entry.getKey();

            List<TrafficReading> readings = entry.getValue();

            // Sort by ingestion time, oldest first.

            readings.sort((a, b) -> {

                int comparison = Long.compare(
                        a.ingestionTime,
                        b.ingestionTime
                );

                if (comparison == 0) {
                    return Long.compare(a.timestamp, b.timestamp);
                }

                return comparison;
            });

            // At least two readings are required for comparison.

            if (readings.size() < 2) {
                continue;
            }

            analyzedSensors++;

            TrafficReading previous =
                    readings.get(readings.size() - 2);

            TrafficReading current =
                    readings.get(readings.size() - 1);

            double speedChange = current.speed - previous.speed;

            // Check traffic trend.

            String trend;

            if (speedChange <= -TREND_CHANGE_THRESHOLD) {

                trend = "WORSENING";
                worseningSensors++;

            } else if (speedChange >= TREND_CHANGE_THRESHOLD) {

                trend = "IMPROVING";
                improvingSensors++;

            } else {

                trend = "STABLE";
                stableSensors++;
            }

            // Detect sudden speed drop.

            if (speedChange <= -SUDDEN_SPEED_DROP) {

                suddenDrops++;

                Map<String, Object> alert =
                        new LinkedHashMap<>();

                alert.put("sensorId", sensorId);
                alert.put("alertType", "SUDDEN_SPEED_DROP");

                alert.put(
                        "message",
                        "Vehicle speed dropped suddenly at sensor "
                                + sensorId
                );

                alert.put("previousSpeed", previous.speed);
                alert.put("currentSpeed", current.speed);
                alert.put("speedChange", speedChange);
                alert.put("timestamp", current.timestamp);

                alerts.add(alert);
            }

            // Detect persistent HIGH congestion.

            if ("HIGH".equals(previous.congestionLevel) &&
                    "HIGH".equals(current.congestionLevel)) {

                persistentCongestion++;

                Map<String, Object> alert =
                        new LinkedHashMap<>();

                alert.put("sensorId", sensorId);
                alert.put(
                        "alertType",
                        "PERSISTENT_HIGH_CONGESTION"
                );

                alert.put(
                        "message",
                        "HIGH congestion detected in consecutive readings "
                                + "at sensor " + sensorId
                );

                alert.put("previousSpeed", previous.speed);
                alert.put("currentSpeed", current.speed);
                alert.put("timestamp", current.timestamp);

                alerts.add(alert);
            }
        }

        // Limit the number of alerts returned to the dashboard.

        List<Map<String, Object>> displayedAlerts = alerts;

        if (alerts.size() > 50) {
            displayedAlerts =
                    new ArrayList<>(alerts.subList(0, 50));
        }

        Map<String, Object> result = new LinkedHashMap<>();

        result.put("totalSensors", sensorReadings.size());
        result.put("analyzedSensors", analyzedSensors);
        result.put("suddenSpeedDropSensors", suddenDrops);
        result.put(
                "persistentCongestionSensors",
                persistentCongestion
        );
        result.put("improvingSensors", improvingSensors);
        result.put("worseningSensors", worseningSensors);
        result.put("stableSensors", stableSensors);
        result.put("alerts", displayedAlerts);

        return result;
    }

    // HELPER CLASS FOR TRAFFIC READINGS

    private static class TrafficReading {

        private final long timestamp;
        private final long ingestionTime;
        private final double speed;
        private final String congestionLevel;

        private TrafficReading(
                long timestamp,
                long ingestionTime,
                double speed,
                String congestionLevel) {

            this.timestamp = timestamp;
            this.ingestionTime = ingestionTime;
            this.speed = speed;
            this.congestionLevel = congestionLevel;
        }
    }
}
