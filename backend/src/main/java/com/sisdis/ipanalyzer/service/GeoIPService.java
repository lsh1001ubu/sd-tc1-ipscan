package com.sisdis.ipanalyzer.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

@Service
public class GeoIPService {

    @Value("${ipinfo.db.path}")
    private String dbPath;

    private final RestTemplate restTemplate = new RestTemplate();

    public Map<String, String> getGeoAndAsnInfo(String ip) {
        Map<String, String> result = new HashMap<>();

        // Attempt to search for a local commercial file in the mapped folder
        File folder = new File(dbPath);
        if (folder.exists() && folder.isDirectory()) {
            File localCsv = new File(folder, "ipinfo.csv");
            if (localCsv.exists() && localCsv.isFile()) {
                System.out.println("[GeoIPService] Found local database ipinfo.csv. Attempting local parsing...");
                Map<String, String> localData = parseLocalCsv(localCsv, ip);
                if (localData != null && !localData.isEmpty()) {
                    return localData;
                }
            }
        }

        // Fallback to public, high-speed free IP Geolocation API
        System.out
                .println("[GeoIPService] No local file parsed successfully. Falling back to public API for IP: " + ip);
        try {
            String url = "http://ip-api.com/json/" + ip
                    + "?fields=status,message,country,countryCode,regionName,city,lat,lon,timezone,isp,org,as,query";
            Map<?, ?> response = restTemplate.getForObject(url, Map.class);
            if (response != null && "success".equals(response.get("status"))) {
                result.put("country", (String) response.get("country"));
                result.put("countryCode", (String) response.get("countryCode"));
                result.put("region", (String) response.get("regionName"));
                result.put("city", (String) response.get("city"));
                result.put("latitude", response.get("lat") != null ? response.get("lat").toString() : "0.0");
                result.put("longitude", response.get("lon") != null ? response.get("lon").toString() : "0.0");
                result.put("timezone", (String) response.get("timezone"));
                result.put("isp", (String) response.get("isp"));
                result.put("org", (String) response.get("org"));

                // Extract ASN e.g. "AS15169 Google LLC" -> "AS15169"
                String asField = (String) response.get("as");
                if (asField != null) {
                    String[] parts = asField.split(" ", 2);
                    result.put("asn", parts[0]);
                    result.put("provider", parts.length > 1 ? parts[1] : (String) response.get("org"));
                } else {
                    result.put("asn", "N/A");
                    result.put("provider", (String) response.get("org"));
                }
                return result;
            }
        } catch (Exception e) {
            System.err.println("[GeoIPService] Public Geolocation API failed: " + e.getMessage());
        }

        // Fallback mock details if all fails (e.g. no internet)
        result.put("country", "Local Network");
        result.put("countryCode", "LOCAL");
        result.put("region", "Intranet");
        result.put("city", "Private Address");
        result.put("latitude", "0.0");
        result.put("longitude", "0.0");
        result.put("timezone", "UTC");
        result.put("isp", "Local Loopback");
        result.put("org", "Private Network");
        result.put("asn", "AS00000");
        result.put("provider", "Private ISP");
        return result;
    }

    /**
     * Helper to parse a local CSV containing columns like:
     * ip_start,ip_end,country,region,city,latitude,longitude,asn,provider
     */
    private Map<String, String> parseLocalCsv(File csvFile, String targetIp) {
        // Standard IP lookup from a large CSV requires binary search or mapping ranges.
        // For a demonstration parser, we will look for an exact or range match.
        long targetLong = ipToLong(targetIp);
        if (targetLong == 0)
            return null;

        try (BufferedReader br = new BufferedReader(new FileReader(csvFile))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.startsWith("#") || line.trim().isEmpty())
                    continue;
                String[] cols = line.split(",");
                if (cols.length >= 7) {
                    try {
                        long start = ipToLong(cols[0].trim());
                        long end = ipToLong(cols[1].trim());
                        if (targetLong >= start && targetLong <= end) {
                            Map<String, String> result = new HashMap<>();
                            result.put("country", cols[2].trim());
                            result.put("countryCode", cols.length > 3 ? cols[3].trim() : "XX");
                            result.put("region", cols.length > 4 ? cols[4].trim() : "N/A");
                            result.put("city", cols.length > 5 ? cols[5].trim() : "N/A");
                            result.put("latitude", cols.length > 6 ? cols[6].trim() : "0.0");
                            result.put("longitude", cols.length > 7 ? cols[7].trim() : "0.0");
                            result.put("timezone", "N/A");
                            result.put("isp", cols.length > 8 ? cols[8].trim() : "Local DB");
                            result.put("org", cols.length > 9 ? cols[9].trim() : "Local DB");
                            result.put("asn", cols.length > 8 ? cols[8].trim() : "AS00000");
                            result.put("provider", cols.length > 9 ? cols[9].trim() : "Local DB");
                            return result;
                        }
                    } catch (Exception e) {
                        // Skip malformed lines
                    }
                }
            }
        } catch (IOException e) {
            System.err.println("[GeoIPService] Error reading local CSV: " + e.getMessage());
        }
        return null;
    }

    private long ipToLong(String ipAddress) {
        String[] ipAddressInArray = ipAddress.split("\\.");
        if (ipAddressInArray.length != 4)
            return 0;
        long result = 0;
        for (int i = 0; i < 4; i++) {
            int power = 3 - i;
            int ip = Integer.parseInt(ipAddressInArray[i]);
            result += ip * Math.pow(256, power);
        }
        return result;
    }
}
