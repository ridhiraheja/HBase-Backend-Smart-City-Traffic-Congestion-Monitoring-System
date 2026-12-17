# HBase-Backed Smart City Traffic Congestion Monitoring System

## 🌐 Live Deployment

The project includes a web-based dashboard deployed using **Cloudflare Workers**.

**Live Dashboard:**  
https://hbase-traffic-congestion-monitor.ridhiraheja3.workers.dev

The dashboard communicates with a Spring Boot REST API connected to Apache HBase. It provides traffic overview statistics, sensor monitoring, congestion filtering, hotspot detection, traffic trends, and alerts.

**Deployment technologies:**
- Frontend: HTML, CSS, and JavaScript
- Hosting: Cloudflare Workers
- Backend: Java Spring Boot REST API
- Database: Apache HBase 2.6.7

**Deployment note:** The live dashboard depends on the backend service and its Cloudflare Tunnel being available. Traffic readings are generated through progressive replay of historical METR-LA data, not physical traffic sensors.


## 1. Project Overview

The **HBase-Backed Smart City Traffic Congestion Monitoring System** is a Big Data project designed to store, retrieve, analyze, and monitor large-scale traffic sensor data using Apache HBase.

The project uses the METR-LA traffic dataset, containing vehicle-speed readings collected from 207 traffic sensors in Los Angeles. The data is preprocessed, classified into congestion categories, and stored in HBase tables.

A Java-based Spring Boot REST API provides access to the stored records, while a web dashboard allows users to explore congestion information, search for individual sensor readings, monitor incoming traffic records, and analyze congestion patterns.

The system also demonstrates advanced HBase capabilities such as server-side filtering, snapshots and restoration, region pre-splitting, atomic counters, and custom coprocessors.

The main objective is to demonstrate how Apache HBase can manage large volumes of structured, time-series traffic data while supporting efficient retrieval, filtering, and server-side data operations.

**Important:** The project uses historical METR-LA data. Progressive replay of historical records into HBase is used to simulate incoming traffic readings. It does not use physical traffic sensors or an external live traffic API.

## 2. Project Objectives

- Process a large traffic sensor dataset.
- Clean and classify traffic-speed readings.
- Store millions of records in Apache HBase.
- Design suitable row keys and column families.
- Implement Java-based communication with HBase.
- Perform record retrieval and congestion-level filtering.
- Develop REST APIs using Spring Boot.
- Create a web dashboard for visualizing and searching traffic records.
- Demonstrate server-side filtering using HBase filters.
- Implement HBase snapshots and restoration.
- Demonstrate region pre-splitting.
- Implement atomic counters.
- Develop and register a custom HBase coprocessor.
- Apply data compression to reduce storage requirements.
- Demonstrate practical Big Data storage and retrieval operations.

## 3. Technologies Used

| Technology | Purpose |
|---|---|
| Apache HBase 2.6.7 | NoSQL database for traffic data |
| Hadoop libraries | HBase infrastructure and dependencies |
| Docker | Containerized HBase environment |
| Java 8 | Java client and Spring Boot application |
| Spring Boot 2.7.18 | REST API development |
| Maven | Dependency and build management |
| Python | Dataset preprocessing |
| Pandas | Data transformation |
| NumPy | Numerical operations |
| h5py | Reading the original HDF5 dataset |
| HTML | Dashboard structure |
| CSS | Dashboard styling |
| JavaScript | Frontend functionality and API communication |

## 4. Dataset Description

The project uses the **METR-LA dataset**, stored in `metr-la.h5`.

Dataset characteristics:

- 207 traffic sensors.
- 34,272 timestamps.
- Five-minute sampling intervals.
- 7,094,304 original sensor readings.
- Data collected between March and June 2012.

### 4.1 Dataset Preprocessing

The original dataset contains 7,094,304 readings.

During preprocessing:

- Zero-valued readings were excluded based on the project assumption that they represent unavailable or invalid measurements.
- The remaining 6,519,002 readings were retained.
- Each valid reading was assigned a congestion category.
- The processed records were exported to `traffic_data.csv`.

### 4.2 Congestion Classification

Percentile-based thresholds were calculated using valid speed readings.

| Category | Condition |
|---|---|
| HIGH | Speed <= 57.125 |
| MODERATE | 57.125 < Speed <= 63.2222 |
| LOW | Speed > 63.2222 |

These categories are defined for this project and are not official traffic authority classifications.

### 4.3 Preprocessing Results

| Description | Count |
|---|---:|
| Original readings | 7,094,304 |
| Zero readings excluded | 575,302 |
| Valid readings retained | 6,519,002 |
| HIGH | 1,638,760 |
| MODERATE | 1,634,079 |
| LOW | 3,246,163 |

The preprocessing script is available at:

`scripts/preprocess_metr_la.py`

Output files:

- `dataset/processed/traffic_data.csv`
- `dataset/processed/preprocessing_audit.txt`

## 5. HBase Architecture and Table Design

The project uses Apache HBase 2.6.7 running inside a Docker container.

**Deployment note:** The current implementation uses HBase in standalone mode with one active Master and one RegionServer. It demonstrates HBase storage and query operations but is not a multi-node distributed cluster.

### 5.1 Main HBase Table

Table name: `traffic_data`

Column family: `traffic`

| Qualifier | Description |
|---|---|
| sensor_id | Traffic sensor identifier |
| timestamp | Unix timestamp of observation |
| datetime_utc | Observation date and time in UTC |
| speed | Recorded traffic speed |
| congestion_level | HIGH, MODERATE, or LOW |

### 5.2 Row Key Design

The row key is generated using:

` sensor_id#timestamp `

Example:

`773869#1330560000`

This combines the sensor identifier and observation timestamp to create a unique key for each sensor-time reading.

Grouping records by sensor ID also allows sensor-specific row-key ranges to be scanned.

### 5.3 HBase Configuration

- HBase version: 2.6.7
- Deployment: Standalone mode
- Container: `traffic-hbase`
- Docker image: `traffic-hbase:2.6.7`
- Column-family compression: GZIP
- Persistent storage: Host-mounted `hbase-data/` directory

## 6. Docker and HBase Setup

The HBase environment uses a custom Docker image based on the Apache HBase 2.6.7 binary distribution.

The container uses Java 17 internally, while the host-side Java client uses Java 8.

### 6.1 Start the Existing Container

From the project root:

```bash
docker start traffic-hbase
```

Check its status:

```bash
docker ps --filter "name=traffic-hbase"
```

### 6.2 HBase Web UI

Open:

`http://localhost:16010`

The web interface provides information about the HBase Master, RegionServer, tables, and storage statistics.

### 6.3 Open the HBase Shell

```bash
MSYS_NO_PATHCONV=1 docker exec -it traffic-hbase /opt/hbase/bin/hbase shell
```

## 7. Java Client and Data Ingestion

The Java client is located inside `java-client/`.

It uses the HBase client dependency configured through Maven.

### 7.1 HBaseConnectionTest.java

This class verifies that the Java application can connect to HBase and retrieve a stored record.

It demonstrates retrieving values such as speed and congestion level.

### 7.2 TrafficDataLoader.java

This class loads processed CSV records into HBase.

It uses:

- `ConnectionFactory` to establish the connection.
- `Put` to create individual row mutations.
- `BufferedMutator` to write batches of records.
- A batch size of 1,000 records.

Batch processing reduces the overhead of writing records individually.

### 7.3 Build the Java Project

From the project root:

```bash
cd java-client
mvn clean package
```

### 7.4 Test the Java-HBase Connection

```bash
mvn exec:java -Dexec.mainClass="com.traffic.HBaseConnectionTest"
```

Previously verified output:

```text
Connected to HBase successfully!
Speed: 65.4
Congestion Level: LOW
```

### 7.5 Data Ingestion

The one-time ingestion command is:

```bash
mvn exec:java -Dexec.mainClass="com.traffic.TrafficDataLoader"
```

**Important:** The complete dataset has already been ingested. Do not run this command again merely to verify the project.

## 8. Spring Boot REST API

The project includes a Spring Boot application that acts as an intermediary between the web dashboard and HBase.

The backend source files are located in:

`java-client/src/main/java/com/traffic/`

Main classes include:

| Class | Responsibility |
|---|---|
| TrafficApiApplication.java | Starts the Spring Boot application |
| TrafficController.java | Handles traffic-related REST endpoints |
| HBaseTrafficService.java | Connects to HBase and executes queries |
| TrafficAnalyticsController.java | Provides traffic analytics endpoints |
| TrafficFilterService.java | Implements HBase server-side filtering |
| TrafficDataLoader.java | Loads processed data into HBase |
| TrafficRegionObserver.java | Implements the custom HBase coprocessor |
| HBaseConnectionTest.java | Tests HBase connectivity |

### 8.1 Start the API

From the `java-client` directory:

```bash
mvn spring-boot:run
```

The application starts on port `8080`.

The startup log confirms:

```text
Tomcat started on port(s): 8080 (http)
Started TrafficApiApplication
```

Keep the terminal running while using the dashboard.

### 8.2 Retrieve a Specific Traffic Record

```http
GET /api/traffic/record/{sensorId}/{timestamp}
```

Example:

```text
http://localhost:8080/api/traffic/record/773869/1330560000
```

This endpoint constructs the HBase row key using the sensor ID and timestamp and retrieves the corresponding record.

### 8.3 Retrieve Records by Congestion Level

```http
GET /api/traffic/congestion/{level}
```

Examples:

```text
http://localhost:8080/api/traffic/congestion/HIGH
```

```text
http://localhost:8080/api/traffic/congestion/MODERATE
```

```text
http://localhost:8080/api/traffic/congestion/LOW
```

The service uses a `SingleColumnValueFilter` to retrieve records matching the requested congestion category.

A `PageFilter(10)` limits each response to a maximum of 10 matching records.

Invalid congestion levels return a bad-request response, while missing individual records return HTTP 404.

### 8.4 Latest Sensor Congestion Analytics Endpoints

The project provides three dedicated endpoints for retrieving the latest congestion reading for each sensor. These endpoints query the `traffic_latest` HBase table, which stores the most recently replayed reading for each sensor.

**Available endpoints:**

| Congestion level | Endpoint |
|---|---|
| HIGH | `GET /api/traffic/analytics/high-congestion` |
| MODERATE | `GET /api/traffic/analytics/moderate-congestion` |
| LOW | `GET /api/traffic/analytics/low-congestion` |

Example URLs when the backend is running locally:

```text
http://localhost:8080/api/traffic/analytics/high-congestion
http://localhost:8080/api/traffic/analytics/moderate-congestion
http://localhost:8080/api/traffic/analytics/low-congestion
```

The `TrafficFilterService` uses HBase server-side filtering with `SingleColumnValueFilter` to match the requested value of `traffic:congestion_level`.

The filter is applied during the HBase scan. The API returns only the latest sensor readings matching the selected congestion category, rather than filtering the historical replay table.

**Verification:** The HIGH, MODERATE, and LOW endpoints were tested. The MODERATE endpoint was also checked independently and returned records classified as MODERATE.

### 8.5 API Testing Results

The following operations have been tested:

- Retrieval of an individual traffic record.
- Retrieval of HIGH congestion records.
- Retrieval of MODERATE congestion records.
- Retrieval of LOW congestion records.
- Retrieval of HIGH congestion readings using the dedicated server-side filter endpoint.

Example response:

```json
{
  "sensor_id": "773869",
  "timestamp": "1330560000",
  "datetime_utc": "2012-03-01 00:00:00+00:00",
  "speed": "64.375",
  "congestion_level": "LOW"
}
```

## 9. Web Dashboard

The project includes a browser-based dashboard located inside `web-app/`.

It provides a visual interface for interacting with the traffic monitoring system.

### 9.1 Frontend Files

| File | Purpose |
|---|---|
| index.html | Defines dashboard structure |
| style.css | Provides visual styling |
| script.js | Handles API requests and dashboard functionality |

### 9.2 Dashboard Features

**Traffic Overview**

Displays traffic congestion information through dashboard charts and summary statistics.

The dataset totals are:

| Category | Dataset total |
|---|---:|
| HIGH | 1,638,760 |
| MODERATE | 1,634,079 |
| LOW | 3,246,163 |

These are dataset totals, not live HBase query counts.

**Latest Sensor Congestion Filters**

Allows users to select HIGH, MODERATE, or LOW and retrieve the latest matching reading for each sensor from the `traffic_latest` HBase table. Selecting a filter clears the previous filter results so that only the selected category is displayed.

**Search Traffic Sensor**

Allows users to search for an individual reading using:

- Sensor ID
- Unix timestamp

The dashboard retrieves and displays the matching record from HBase.

**Live Traffic Monitor**

Displays progressively replayed traffic readings stored in the HBase stream tables.

**Traffic Hotspot Detection**

Ranks sensors based on the percentage of their observed readings classified as HIGH congestion.

**Congestion Trends and Alerts**

Displays rule-based traffic condition analysis, including speed changes, repeated HIGH congestion readings, and improving or worsening traffic conditions.

These are rule-based indicators and not machine-learning predictions.

**Connection Status**

The dashboard displays the API connection status when requests succeed or fail.

### 9.3 Start the Frontend

Open a separate terminal and run the following command from the project root:

```bash
py -3 -m http.server 5500 --directory "./web-app"
```

Open the dashboard at:

`http://localhost:5500`

The frontend communicates with the Spring Boot API at:

`http://localhost:8080/api/traffic`

### 9.4 Dashboard Testing

The locally developed dashboard and the deployed Cloudflare Workers dashboard were tested. The following features have been verified:

- Dashboard overview and chart loading.
- HIGH latest-sensor congestion filtering.
- MODERATE latest-sensor congestion filtering.
- LOW latest-sensor congestion filtering.
- Switching between filters without retaining results from the previously selected category.
- Individual sensor record search.
- Display of retrieved traffic records.
- Backend connection status.
- High congestion retrieval through the Spring Boot analytics API.

## 10. Progressive Traffic Stream Simulation

To demonstrate incoming traffic data, the project uses a progressive replay of historical METR-LA readings.

Instead of inserting all readings into the stream table at once, records are progressively written to HBase to simulate incoming traffic observations.

### 10.1 Stream Tables

The project uses separate tables for historical and progressive traffic operations.

| Table | Purpose |
|---|---|
| traffic_data | Stores the processed historical traffic dataset |
| traffic_stream | Stores progressively replayed traffic readings |
| traffic_latest | Stores the most recent replayed reading for each sensor and supports the latest HIGH, MODERATE, and LOW filters |

The `traffic_stream` table includes:

- `traffic` column family for sensor readings.
- `meta` column family for ingestion metadata.

### 10.2 Ingestion Metadata

The stream records include an ingestion timestamp:

`ingestion_time`

This records when the reading was inserted into the HBase stream.

The historical observation timestamp and ingestion timestamp serve different purposes:

- `timestamp` represents when the traffic observation originally occurred.
- `ingestion_time` represents when the record was written into HBase.

### 10.3 Stream Verification

The HBase shell was used to verify the stream table:

```ruby
count 'traffic_stream', INTERVAL => 1000
```

A previously verified run returned:

```text
4484 row(s)
```

The count represents the records present in the stream table at the time of that test. It may change during subsequent replay sessions.

### 10.4 Simulation Limitations

- The stream is generated from historical dataset records.
- It does not connect to physical traffic sensors.
- It does not consume a third-party real-time traffic API.
- Dashboard refresh and progressive replay simulate incoming traffic updates.

## 11. Five Additional HBase Innovations

The project was extended with five additional HBase capabilities to demonstrate more advanced database operations.

These features were implemented and individually tested.

### 11.1 Server-Side Filtering

**Objective:** Retrieve only records that satisfy a congestion condition directly through HBase scanning.

Implementation:

- Created `TrafficFilterService.java`.
- Used the `SingleColumnValueFilter` class.
- Configured the filter to compare the `traffic:congestion_level` column with the requested category.
- Supported all three categories: `HIGH`, `MODERATE`, and `LOW`.
- Enabled `setFilterIfMissing(true)` to exclude records where the congestion column is missing.
- Integrated the service with `TrafficAnalyticsController.java`.
- Applied the latest-sensor filters to the `traffic_latest` table.

The three analytics endpoints are:

```http
GET /api/traffic/analytics/high-congestion
GET /api/traffic/analytics/moderate-congestion
GET /api/traffic/analytics/low-congestion
```

The filter is executed by HBase during the scan, so rows that do not satisfy the selected congestion condition are filtered before matching results are returned to the application.

**Benefits:**

- Reduces unnecessary records returned to the Java application.
- Demonstrates HBase server-side filtering.
- Supports condition-based retrieval of the latest sensor state.
- Allows the dashboard to display only the selected congestion category.

**Verification:** The HIGH, MODERATE, and LOW endpoints were tested, and the dashboard was verified to switch between the three result sets correctly.

### 11.2 HBase Snapshots and Restoration

**Objective:** Demonstrate backup and restoration of an HBase table without manually exporting and reloading its records.

A snapshot was created using:

```ruby
snapshot 'traffic_data', 'traffic_data_backup'
```

The snapshot was verified using:

```ruby
list_snapshots
```

The snapshot was then restored into a separate table:

```ruby
clone_snapshot 'traffic_data_backup', 'traffic_data_restored'
```

The tables were checked using:

```ruby
list
```

Verified tables included:

- traffic_data
- traffic_data_restored
- traffic_latest
- traffic_stream

**Benefits:**

- Demonstrates HBase snapshot functionality.
- Provides a way to preserve a table's state.
- Allows restoration into a separate table for testing.

**Verification:** The snapshot was successfully created and cloned into `traffic_data_restored`.

### 11.3 Region Pre-Splitting

**Objective:** Demonstrate how HBase tables can be divided into multiple regions in advance.

A separate demonstration table was created:

```ruby
create 'traffic_region_demo',
  {NAME => 'traffic', VERSIONS => 1},
  SPLITS => ['b', 'd', 'f']
```

Three split keys were configured:

- `b`
- `d`
- `f`

These split keys created four logical regions.

The table configuration was checked using:

```ruby
describe 'traffic_region_demo'
```

The region information was verified using:

```ruby
list_regions 'traffic_region_demo'
```

The resulting regions were:

| Region | Start Key | End Key |
|---|---|---|
| Region 1 | Empty | b |
| Region 2 | b | d |
| Region 3 | d | f |
| Region 4 | f | Empty |

**Benefits:**

- Demonstrates HBase region management.
- Shows how pre-splitting can prepare a table for future data growth.
- Helps explain how HBase partitions table key ranges.

**Verification:** Four logical regions were successfully created and verified.

**Deployment note:** All four regions are hosted by the available single RegionServer. This is not a demonstration of multi-node region distribution.

### 11.4 Atomic Counters

**Objective:** Demonstrate atomic increment operations in HBase.

A separate demonstration table was created:

```ruby
create 'traffic_metrics', 'metrics'
```

A counter was initialized:

```ruby
incr 'traffic_metrics',
     'traffic_counter',
     'metrics:records_processed',
     0
```

The counter was incremented:

```ruby
incr 'traffic_metrics',
     'traffic_counter',
     'metrics:records_processed',
     1
```

It was then incremented by 10:

```ruby
incr 'traffic_metrics',
     'traffic_counter',
     'metrics:records_processed',
     10
```

The final value was retrieved using:

```ruby
get_counter 'traffic_metrics',
            'traffic_counter',
            'metrics:records_processed'
```

Verified output:

```text
COUNTER VALUE = 11
```

**Benefits:**

- Demonstrates atomic increment operations.
- Shows how HBase can maintain numeric counters.
- Avoids implementing the increment as a separate read-and-write sequence.

**Verification:** The counter was initialized, incremented, and successfully retrieved with a final value of 11.

**Implementation note:** This counter is a standalone demonstration. It is not currently integrated with the application's traffic replay-processing count.

### 11.5 Custom HBase Coprocessor

**Objective:** Demonstrate server-side execution of custom Java logic when HBase receives a write operation.

A custom Java class named `TrafficRegionObserver.java` was developed.

The class implements:

- `RegionCoprocessor`
- `RegionObserver`

It overrides the `prePut()` method to observe Put operations.

The coprocessor was packaged into a JAR file:

```text
traffic-hbase-client-1.0-SNAPSHOT.jar
```

The JAR was copied into the HBase container:

```powershell
docker cp target/traffic-hbase-client-1.0-SNAPSHOT.jar traffic-hbase:/opt/hbase/lib/traffic-coprocessor.jar
```

The coprocessor was registered on the demonstration table:

```ruby
alter 'traffic_region_demo',
  METHOD => 'table_att',
  'coprocessor' => '|com.traffic.TrafficRegionObserver|1001|'
```

A test record was inserted:

```ruby
put 'traffic_region_demo',
    'observer_test_1',
    'traffic:sensor_id',
    'TEST_SENSOR'
```

The Docker logs were checked:

```powershell
docker logs traffic-hbase 2>&1 |
Select-String "Traffic Region Observer"
```

Verified log output:

```text
Traffic Region Observer: Put operation received.
Total observed puts: 1
```

**Benefits:**

- Demonstrates custom server-side HBase extensions.
- Shows how RegionObserver can intercept database operations.
- Demonstrates execution of Java code inside the RegionServer process.

**Verification:** The custom coprocessor loaded successfully and its `prePut()` method executed.

**Implementation note:** The coprocessor is registered on `traffic_region_demo`, not on the main traffic tables. Its observed-put counter is maintained in memory for the demonstration.

## 12. HBase Query Demonstrations

The following operations demonstrate retrieval and filtering through the HBase shell.

### 12.1 Retrieve a Specific Record

```ruby
get 'traffic_data', '773869#1330560000'
```

### 12.2 Retrieve HIGH Congestion Records

```ruby
scan 'traffic_data', {
  COLUMNS => ['traffic:speed', 'traffic:congestion_level'],
  FILTER => "SingleColumnValueFilter('traffic', 'congestion_level', =, 'binary:HIGH')",
  LIMIT => 10
}
```

### 12.3 Retrieve MODERATE Congestion Records

```ruby
scan 'traffic_data', {
  COLUMNS => ['traffic:speed', 'traffic:congestion_level'],
  FILTER => "SingleColumnValueFilter('traffic', 'congestion_level', =, 'binary:MODERATE')",
  LIMIT => 10
}
```

### 12.4 Retrieve LOW Congestion Records

```ruby
scan 'traffic_data', {
  COLUMNS => ['traffic:speed', 'traffic:congestion_level'],
  FILTER => "SingleColumnValueFilter('traffic', 'congestion_level', =, 'binary:LOW')",
  LIMIT => 10
}
```

### 12.5 Retrieve Records for a Particular Sensor

```ruby
scan 'traffic_data', {
  STARTROW => '716328#',
  STOPROW => '716328$'
}
```

This scans the row-key range associated with sensor `716328`.

The full sensor-range scan took approximately 114.52 seconds in the observed run. This is a single measurement, not an average benchmark.

## 13. Data Ingestion Results

The processed CSV contains 6,519,002 valid records.

After ingestion, the HBase count operation returned:

```text
6519003 row(s)
```

The additional row is a manually inserted test record used during connection testing.

A sample dataset record was successfully retrieved:

```text
Row: 773869#1330560000

traffic:congestion_level = LOW
traffic:datetime_utc = 2012-03-01 00:00:00+00:00
traffic:sensor_id = 773869
traffic:speed = 64.375
traffic:timestamp = 1330560000
```

This confirms that the processed data was successfully stored and retrieved.

## 14. Storage Compression

The HBase table uses GZIP compression on its `traffic` column family.

The configuration was verified using the HBase table description.

### Compression Results

| Metric | Value |
|---|---:|
| Uncompressed StoreFile size | Approximately 2.04 GB |
| Compressed StoreFile size | Approximately 243 MB |
| Number of StoreFiles | 4 |
| MemStore size | Approximately 38 MB |
| Compression | GZIP |

The observed StoreFile size was approximately 88% smaller than the uncompressed size.

These measurements represent the observed HBase storage state and may change after future writes or compactions.

## 15. Project Screenshots

The `Screenshots/` directory contains evidence of the HBase setup and results.

Existing screenshots:

| Screenshot | Description |
|---|---|
| hbase_regionserver_status.png | RegionServer status |
| hbase_table_attributes.png | Table configuration attributes |
| hbase_table_region_statistics.png | Region and storage statistics |
| hbase_table_schema.png | HBase table schema |
| hbase_traffic_data_table.png | HBase traffic table listing |

Additional screenshots can be added to document:

- Dashboard overview.
- Traffic record search.
- Congestion filtering.
- High congestion analytics API.
- HBase snapshot creation and restoration.
- Region pre-splitting.
- Atomic counter operations.
- Coprocessor execution logs.

## 16. Project Directory Structure

```text
HBase-Traffic-Congestion-Monitor/
â”‚
â”œâ”€â”€ dataset/
â”‚   â”œâ”€â”€ original/
â”‚   â”‚   â””â”€â”€ metr-la.h5
â”‚   â””â”€â”€ processed/
â”‚       â”œâ”€â”€ traffic_data.csv
â”‚       â””â”€â”€ preprocessing_audit.txt
â”‚
â”œâ”€â”€ downloads/
â”‚   â”œâ”€â”€ hbase-2.6.7-bin.tar.gz
â”‚   â””â”€â”€ checksum file
â”‚
â”œâ”€â”€ hbase-2.6.7/
â”œâ”€â”€ hbase-data/
â”‚
â”œâ”€â”€ java-client/
â”‚   â”œâ”€â”€ pom.xml
â”‚   â”œâ”€â”€ src/
â”‚   â”‚   â””â”€â”€ main/
â”‚   â”‚       â””â”€â”€ java/
â”‚   â”‚           â””â”€â”€ com/
â”‚   â”‚               â””â”€â”€ traffic/
â”‚   â”‚                   â”œâ”€â”€ HBaseConnectionTest.java
â”‚   â”‚                   â”œâ”€â”€ HBaseTrafficService.java
â”‚   â”‚                   â”œâ”€â”€ TrafficApiApplication.java
â”‚   â”‚                   â”œâ”€â”€ TrafficController.java
â”‚   â”‚                   â”œâ”€â”€ TrafficAnalyticsController.java
â”‚   â”‚                   â”œâ”€â”€ TrafficFilterService.java
â”‚   â”‚                   â”œâ”€â”€ TrafficRegionObserver.java
â”‚   â”‚                   â””â”€â”€ TrafficDataLoader.java
â”‚   â””â”€â”€ target/
â”‚
â”œâ”€â”€ web-app/
â”‚   â”œâ”€â”€ index.html
â”‚   â”œâ”€â”€ script.js
â”‚   â””â”€â”€ style.css
â”‚
â”œâ”€â”€ Screenshots/
â”œâ”€â”€ scripts/
â”‚   â””â”€â”€ preprocess_metr_la.py
â”‚
â”œâ”€â”€ Dockerfile
â”œâ”€â”€ build-hbase.sh
â””â”€â”€ README.md
```

The directory structure represents the main project organization. Generated files, downloaded binaries, and local runtime data may be excluded from the GitHub repository.

## 17. Running the Complete Project

The following steps start the existing project without reloading the historical dataset.

### Step 1: Start HBase

```bash
docker start traffic-hbase
```

Verify:

```bash
docker ps
```

### Step 2: Start the Spring Boot Backend

Open a new terminal:

```bash
cd java-client
mvn spring-boot:run
```

The backend runs at:

`http://localhost:8080`

### Step 3: Start the Frontend

Open another terminal from the project root:

```bash
py -3 -m http.server 5500 --directory "./web-app"
```

Open:

`http://localhost:5500`

### Step 4: Test the Latest Sensor Congestion APIs

Test the three endpoints:

- `http://localhost:8080/api/traffic/analytics/high-congestion`
- `http://localhost:8080/api/traffic/analytics/moderate-congestion`
- `http://localhost:8080/api/traffic/analytics/low-congestion`

Each endpoint returns the latest sensor readings from `traffic_latest` that match the requested congestion category.

**Note:** Do not run the complete dataset loader again just to start the application. The historical data has already been loaded.

## 18. Project Innovations and Contributions

The project combines large-scale historical traffic data storage with a web-based monitoring application and additional HBase demonstrations.

The main contributions are:

### 18.1 Large-Scale Traffic Data Storage

Processed more than 6.5 million valid traffic readings and stored them in Apache HBase using a sensor-based row-key design.

### 18.2 Efficient Congestion Retrieval

Implemented HBase server-side filters to retrieve records according to congestion categories without returning every scanned record to the Java application.

### 18.3 Progressive Traffic Monitoring

Used historical dataset replay to simulate incoming traffic observations and demonstrate progressive storage in HBase.

### 18.4 Traffic Hotspot Detection

Implemented a method of ranking sensors according to the percentage of their observed readings classified as HIGH congestion.

### 18.5 Congestion Trend and Alert Engine

Added rule-based traffic analysis to identify speed changes, repeated HIGH congestion readings, and improving or worsening traffic conditions.

This feature uses predefined rules and thresholds rather than machine learning.

### 18.6 HBase Backup and Restoration

Demonstrated snapshot creation and restoration through a separate HBase table.

### 18.7 Region Management

Demonstrated region pre-splitting by creating a table with four logical regions.

### 18.8 Atomic Data Operations

Demonstrated HBase atomic counters using a dedicated metrics table.

### 18.9 Server-Side Extensibility

Developed and registered a custom RegionObserver coprocessor to observe Put operations inside HBase.

Together, these features demonstrate practical knowledge of HBase data modelling, storage management, filtering, region administration, atomic operations, and server-side extensions.

## 19. Limitations

- The current implementation uses standalone HBase with one RegionServer rather than a multi-node cluster.
- Zero-valued readings are excluded based on a project preprocessing assumption.
- Congestion categories are based on dataset percentiles and are not official traffic classifications.
- The project uses historical METR-LA data rather than a live traffic sensor feed.
- Progressive replay simulates incoming traffic; it does not connect to physical sensors or an external live traffic service.
- Congestion trends and alerts use rule-based logic rather than machine learning.
- Dashboard congestion totals come from the preprocessing audit rather than live database aggregation.
- The atomic counter is a standalone demonstration and is not integrated with the traffic replay-processing count.
- The coprocessor is registered on a demonstration table rather than the main traffic tables.
- The four pre-split regions are hosted by one RegionServer.
- Query timings are observations from a single environment and may vary with hardware, cache state, and database activity.

## 20. Conclusion

The **HBase-Backed Smart City Traffic Congestion Monitoring System** demonstrates the use of Apache HBase for storing and querying a large traffic sensor dataset.

More than 6.5 million valid traffic readings were processed and inserted into the `traffic_data` table. The Java client successfully connected to HBase, and shell queries demonstrated record retrieval and congestion-level filtering.

The project was extended with a Spring Boot REST API and a web dashboard, allowing users to retrieve individual sensor records, filter traffic data by congestion level, monitor progressively replayed readings, identify traffic hotspots, and examine rule-based congestion trends.

Five additional HBase capabilities were also implemented and individually verified: server-side filters, snapshots and restoration, region pre-splitting, atomic counters, and a custom coprocessor.

The use of sensor-based row keys, column-family design, batch ingestion, GZIP compression, and additional HBase features illustrates important concepts in NoSQL databases and Big Data storage.

Overall, the project provides practical experience with large-scale data ingestion, HBase table design, Java-based database interaction, REST API development, storage optimization, and advanced HBase operations.
