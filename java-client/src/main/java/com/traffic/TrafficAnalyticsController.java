
package com.traffic;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
@CrossOrigin(origins = "http://localhost:5500")
@RequestMapping("/api/traffic/analytics")
public class TrafficAnalyticsController {

    @Autowired
    private TrafficAnalyticsService analyticsService;

    @Autowired
    private TrafficFilterService trafficFilterService;

    // LIVE CONGESTION OVERVIEW

    @GetMapping("/overview")
    public Map<String, Object> getLiveOverview() {

        try {
            return analyticsService.getLiveOverview();

        } catch (Exception e) {

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unable to retrieve live traffic overview.",
                    e
            );
        }
    }

    // LATEST SENSOR UPDATES

    @GetMapping("/latest")
    public List<Map<String, String>> getLatestSensors() {

        try {
            return analyticsService.getLatestSensors();

        } catch (Exception e) {

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unable to retrieve latest sensor readings.",
                    e
            );
        }
    }

    // TRAFFIC HOTSPOT DETECTION

    @GetMapping("/hotspots")
    public List<Map<String, Object>> getTrafficHotspots() {

        try {
            return analyticsService.getTrafficHotspots();

        } catch (Exception e) {

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unable to retrieve traffic hotspots.",
                    e
            );
        }
    }

    // CONGESTION TREND AND ALERT ENGINE

    @GetMapping("/trends")
    public Map<String, Object> getTrafficTrendsAndAlerts() {

        try {
            return analyticsService.getTrafficTrendsAndAlerts();

        } catch (Exception e) {

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unable to retrieve traffic trends and alerts.",
                    e
            );
        }
    }

    // HBASE SERVER-SIDE FILTERING

    @GetMapping("/high-congestion")
    public List<Map<String, String>> getHighCongestionReadings() {

        try {
            return trafficFilterService.getHighCongestionReadings();

        } catch (Exception e) {

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unable to retrieve HIGH congestion readings using HBase filters.",
                    e
            );
        }
    }
}
