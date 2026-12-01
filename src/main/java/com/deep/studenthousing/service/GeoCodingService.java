package com.deep.studenthousing.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Talks to OpenStreetMap's Nominatim. Its usage policy allows about one request per second and
 * asks apps to cache results, so every call here is cached, spaced out, and has a timeout.
 */
@Service
public class GeoCodingService {

    private static final Logger log = LoggerFactory.getLogger(GeoCodingService.class);

    private static final long MIN_GAP_MS = 1100;   // Nominatim: max 1 request / second
    private static final int CACHE_MAX = 500;

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private final ReentrantLock throttle = new ReentrantLock();
    private long lastCallAt = 0;

    // Small in-memory LRU caches. Only successful lookups are stored.
    private final Map<String, double[]> forwardCache = lruCache();
    private final Map<String, Map<String, String>> reverseCache = lruCache();

    public GeoCodingService() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        factory.setReadTimeout(5000);
        this.restTemplate = new RestTemplate(factory);
    }

    private static <V> Map<String, V> lruCache() {
        return Collections.synchronizedMap(new LinkedHashMap<String, V>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, V> eldest) {
                return size() > CACHE_MAX;
            }
        });
    }

    // ── Forward geocoding: city + area → lat/lng ──
    public double[] getCoordinates(String city, String area) {
        String c = city == null ? "" : city.trim();
        String a = area == null ? "" : area.trim();
        if (c.isEmpty() && a.isEmpty()) {
            return null;
        }
        String query = (a.isEmpty() ? "" : a + ", ") + (c.isEmpty() ? "" : c + ", ") + "India";
        String key = query.toLowerCase(Locale.ROOT);

        double[] cached = forwardCache.get(key);
        if (cached != null) {
            return cached.clone();
        }

        try {
            String url = UriComponentsBuilder
                    .fromUriString("https://nominatim.openstreetmap.org/search")
                    .queryParam("q", query)
                    .queryParam("format", "json")
                    .queryParam("limit", "1")
                    .toUriString();

            String body = fetch(url);
            if (body == null) {
                return null;
            }
            JsonNode root = objectMapper.readTree(body);
            if (root.isArray() && !root.isEmpty()) {
                double lat = root.get(0).get("lat").asDouble();
                double lon = root.get(0).get("lon").asDouble();
                double[] result = new double[]{lat, lon};
                forwardCache.put(key, result.clone());
                return result;
            }
        } catch (Exception e) {
            log.warn("Forward geocoding failed for city='{}', area='{}': {}", c, a, e.toString());
        }
        return null;
    }

    // ── Reverse geocoding: lat/lng → city + area ──
    public Map<String, String> getCityAndArea(double lat, double lng) {
        // ~110 m precision is plenty for city/area, and makes repeat searches hit the cache.
        String key = String.format(Locale.ROOT, "%.3f,%.3f", lat, lng);
        Map<String, String> cached = reverseCache.get(key);
        if (cached != null) {
            return new HashMap<>(cached);
        }

        try {
            String url = UriComponentsBuilder
                    .fromUriString("https://nominatim.openstreetmap.org/reverse")
                    .queryParam("lat", lat)
                    .queryParam("lon", lng)
                    .queryParam("format", "json")
                    .toUriString();

            String body = fetch(url);
            if (body == null) {
                return Map.of("city", "", "area", "");
            }
            JsonNode root = objectMapper.readTree(body);
            JsonNode address = root.get("address");
            if (address == null) {
                return Map.of("city", "", "area", "");
            }

            // Extract city — Nominatim may return different field names
            String city = null;
            for (String field : new String[]{"city", "town", "village", "county", "state_district"}) {
                if (address.has(field)) {
                    city = address.get(field).asText();
                    break;
                }
            }

            // Extract area/neighbourhood
            String area = null;
            for (String field : new String[]{"suburb", "neighbourhood", "quarter", "residential"}) {
                if (address.has(field)) {
                    area = address.get(field).asText();
                    break;
                }
            }

            Map<String, String> result = new HashMap<>();
            result.put("city", city != null ? city : "");
            result.put("area", area != null ? area : "");
            reverseCache.put(key, new HashMap<>(result));
            return result;

        } catch (Exception e) {
            log.warn("Reverse geocoding failed for lat={}, lng={}: {}", lat, lng, e.toString());
            return Map.of("city", "", "area", "");
        }
    }

    /**
     * One Nominatim request at a time, at least MIN_GAP_MS apart. If the queue is so long that we
     * cannot get a turn within 3 seconds, give up (callers treat that like "no result") instead of
     * piling up threads.
     */
    private String fetch(String url) throws Exception {
        if (!throttle.tryLock(3, TimeUnit.SECONDS)) {
            log.warn("Geocoding skipped: too many lookups queued");
            return null;
        }
        try {
            long wait = MIN_GAP_MS - (System.currentTimeMillis() - lastCallAt);
            if (wait > 0) {
                Thread.sleep(wait);
            }
            try {
                HttpHeaders headers = new HttpHeaders();
                headers.set("User-Agent", "StudentHousingApp/1.0");
                ResponseEntity<String> response =
                        restTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(headers), String.class);
                return response.getBody();
            } finally {
                lastCallAt = System.currentTimeMillis();
            }
        } finally {
            throttle.unlock();
        }
    }
}
