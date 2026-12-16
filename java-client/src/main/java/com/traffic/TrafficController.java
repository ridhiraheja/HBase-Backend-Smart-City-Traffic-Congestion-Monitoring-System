
package com.traffic;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

import java.util.List;

@RestController
@RequestMapping("/api/traffic")
@CrossOrigin(origins = "*")
public class TrafficController {

    private final HBaseTrafficService trafficService;

    public TrafficController(HBaseTrafficService trafficService) {
        this.trafficService = trafficService;
    }

    @GetMapping("/record/{sensorId}/{timestamp}")
    public ResponseEntity<?> getRecord(
            @PathVariable String sensorId,
            @PathVariable String timestamp) {

        try {
            String rowKey = sensorId + "#" + timestamp;

            Map<String, String> record =
                    trafficService.getRecord(rowKey);

            if (record == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body("No traffic record found.");
            }

            return ResponseEntity.ok(record);

        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Unable to retrieve traffic record.");
        }
    }
    @GetMapping("/congestion/{level}")
public ResponseEntity<?> getByCongestion(
        @PathVariable String level) {

    try {
        if (!level.equals("HIGH")
                && !level.equals("MODERATE")
                && !level.equals("LOW")) {
            return ResponseEntity.badRequest()
                    .body("Invalid congestion level.");
        }

        List<Map<String, String>> records =
                trafficService.getRecordsByCongestion(level);

        return ResponseEntity.ok(records);

    } catch (Exception e) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body("Unable to retrieve traffic records.");
    }
}
}
