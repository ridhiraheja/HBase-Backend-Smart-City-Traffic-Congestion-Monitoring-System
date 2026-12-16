
package com.traffic;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/traffic/stream")
@CrossOrigin(origins = "*")
public class TrafficStreamController {

    private final TrafficStreamService streamService;

    public TrafficStreamController(
            TrafficStreamService streamService) {
        this.streamService = streamService;
    }

    @PostMapping("/start")
    public ResponseEntity<?> startReplay() {
        return ResponseEntity.ok(
                streamService.startReplay());
    }

    @PostMapping("/pause")
    public ResponseEntity<?> pauseReplay() {
        return ResponseEntity.ok(
                streamService.pauseReplay());
    }

    @PostMapping("/resume")
    public ResponseEntity<?> resumeReplay() {
        return ResponseEntity.ok(
                streamService.resumeReplay());
    }

    @PostMapping("/stop")
    public ResponseEntity<?> stopReplay() {
        return ResponseEntity.ok(
                streamService.stopReplay());
    }

    @PostMapping("/speed/{speed}")
    public ResponseEntity<?> setSpeed(
            @PathVariable int speed) {

        if (speed != 1 && speed != 5 && speed != 10) {
            return ResponseEntity.badRequest()
                    .body("Supported speeds are 1x, 5x and 10x.");
        }

        return ResponseEntity.ok(
                streamService.setReplaySpeed(speed));
    }

    @GetMapping("/status")
    public ResponseEntity<?> getStatus() {

        Map<String, Object> status = new LinkedHashMap<>();

        status.put("running", streamService.isRunning());
        status.put("paused", streamService.isPaused());
        status.put("recordsProcessed",
                streamService.getRecordsProcessed());
        status.put("replayId", streamService.getReplayId());

        return ResponseEntity.ok(status);
    }
}
