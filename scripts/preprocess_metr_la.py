
import h5py
import numpy as np
import pandas as pd
import os

# Define input and output paths
INPUT_FILE = "dataset/original/metr-la.h5"
OUTPUT_FILE = "dataset/processed/traffic_data.csv"
AUDIT_FILE = "dataset/processed/preprocessing_audit.txt"

# Define congestion thresholds from dataset percentiles
HIGH_THRESHOLD = 57.125
MODERATE_THRESHOLD = 63.22222222222222

# Number of timestamps processed at a time
CHUNK_SIZE = 500

# Create output directory if it does not exist
os.makedirs("dataset/processed", exist_ok=True)

# Initialize record counters
total_readings = 0
valid_readings = 0
zero_readings = 0
high_count = 0
moderate_count = 0
low_count = 0

# Open original HDF5 dataset in read-only mode
with h5py.File(INPUT_FILE, "r") as file:

    group = file["df"]

    # Read sensor IDs
    sensor_ids = [
        sensor.decode("utf-8")
        for sensor in group["axis0"][:]
    ]

    # Read timestamps
    timestamps = group["axis1"][:]

    # Get total number of timestamps
    total_timestamps = len(timestamps)

    # Remove any previous processed CSV
    if os.path.exists(OUTPUT_FILE):
        os.remove(OUTPUT_FILE)

    # Process the dataset in chunks
    for start in range(0, total_timestamps, CHUNK_SIZE):

        end = min(start + CHUNK_SIZE, total_timestamps)

        # Read only the current chunk of speed values
        speed_chunk = group["block0_values"][start:end, :]

        # Convert nanosecond timestamps into Unix seconds
        unix_seconds = timestamps[start:end] // 1_000_000_000

        # Generate timestamp and sensor combinations
        row_indices, sensor_indices = np.where(speed_chunk > 0)

        # Extract valid speed readings
        speeds = speed_chunk[row_indices, sensor_indices]

        # Get corresponding sensor IDs
        selected_sensors = [
            sensor_ids[i] for i in sensor_indices
        ]

        # Get corresponding timestamps
        selected_timestamps = unix_seconds[row_indices]

        # Classify congestion
        conditions = [
            speeds <= HIGH_THRESHOLD,
            speeds <= MODERATE_THRESHOLD
        ]

        categories = np.select(
            conditions,
            ["HIGH", "MODERATE"],
            default="LOW"
        )

        # Count valid and excluded records
        total_readings += speed_chunk.size
        zero_readings += np.sum(speed_chunk == 0)
        valid_readings += len(speeds)

        high_count += np.sum(categories == "HIGH")
        moderate_count += np.sum(categories == "MODERATE")
        low_count += np.sum(categories == "LOW")

        # Create output DataFrame
        output = pd.DataFrame({
            "sensor_id": selected_sensors,
            "timestamp": selected_timestamps,
            "datetime_utc": pd.to_datetime(
                selected_timestamps,
                unit="s",
                utc=True
            ),
            "speed": speeds,
            "congestion_level": categories
        })

        # Append records to CSV
        output.to_csv(
            OUTPUT_FILE,
            mode="a",
            index=False,
            header=(start == 0)
        )

        print(
            f"Processed timestamps: {end}/{total_timestamps}"
        )

# Generate preprocessing audit
with open(AUDIT_FILE, "w") as audit:

    audit.write("METR-LA PREPROCESSING AUDIT\n")
    audit.write("===========================\n\n")

    audit.write(f"Total original readings: {total_readings}\n")
    audit.write(f"Zero readings excluded: {zero_readings}\n")
    audit.write(f"Valid readings retained: {valid_readings}\n\n")

    audit.write("CONGESTION CLASSIFICATION\n")
    audit.write(f"HIGH: {high_count}\n")
    audit.write(f"MODERATE: {moderate_count}\n")
    audit.write(f"LOW: {low_count}\n")

    audit.write("\nTHRESHOLDS\n")
    audit.write(f"HIGH: speed <= {HIGH_THRESHOLD}\n")
    audit.write(
        f"MODERATE: {HIGH_THRESHOLD} < speed <= "
        f"{MODERATE_THRESHOLD}\n"
    )
    audit.write(f"LOW: speed > {MODERATE_THRESHOLD}\n")

print("\nPREPROCESSING COMPLETED")
print("Total readings:", total_readings)
print("Zero readings excluded:", zero_readings)
print("Valid readings retained:", valid_readings)
print("HIGH:", high_count)
print("MODERATE:", moderate_count)
print("LOW:", low_count)
print("CSV saved:", OUTPUT_FILE)
print("Audit saved:", AUDIT_FILE)
