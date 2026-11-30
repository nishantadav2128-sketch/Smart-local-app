package com.smartlocalservice.location.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * Haversine distance + radius checks (lld.md §2.4, §5.2). Earth radius 6371 km.
 */
@Service
public class LocationService {

    public static final double EARTH_RADIUS_KM = 6371.0;

    @PersistenceContext
    private EntityManager entityManager;

    /** Haversine distance in km between two coordinates. */
    public double distanceKm(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.pow(Math.sin(dLat / 2), 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.pow(Math.sin(dLng / 2), 2);
        return EARTH_RADIUS_KM * 2 * Math.asin(Math.sqrt(a));
    }

    public boolean withinRadius(double providerLat, double providerLng,
                                double receiverLat, double receiverLng, double radiusKm) {
        return distanceKm(providerLat, providerLng, receiverLat, receiverLng) <= radiusKm;
    }

    /**
     * Native query from lld.md §2.4: ACTIVE providers of a category within
     * radiusKm of the receiver's point, ordered by distance.
     */
    @Transactional(readOnly = true)
    @SuppressWarnings("unchecked")
    public List<GeoSuggestion> searchNearby(String category, double receiverLat, double receiverLng,
                                            double radiusKm) {
        String sql = """
                WITH ranked AS (
                  SELECT
                    sp.id, sp.user_id, u.name, u.photo_path,
                    sp.category, sp.rating_avg, sp.rating_count, sp.job_count,
                    sp.latitude, sp.longitude,
                    6371.0 * 2 * ASIN(SQRT(
                        POWER(SIN(RADIANS(sp.latitude - :receiverLat) / 2), 2)
                      + COS(RADIANS(:receiverLat)) * COS(RADIANS(sp.latitude))
                      * POWER(SIN(RADIANS(sp.longitude - :receiverLng) / 2), 2)
                    )) AS distance_km
                  FROM service_providers sp
                  JOIN users u ON u.id = sp.user_id
                  WHERE sp.category = :category
                    AND u.status = 'ACTIVE'
                )
                SELECT id, user_id, name, photo_path, category, rating_avg, rating_count, job_count,
                       latitude, longitude, distance_km
                FROM ranked
                WHERE distance_km <= :radiusKm
                ORDER BY distance_km ASC
                """;
        var query = entityManager.createNativeQuery(sql)
                .setParameter("category", category)
                .setParameter("receiverLat", receiverLat)
                .setParameter("receiverLng", receiverLng)
                .setParameter("radiusKm", radiusKm);

        List<Object[]> rows = query.getResultList();
        return rows.stream()
                .map(row -> new GeoSuggestion(
                        ((Number) row[0]).longValue(),
                        ((Number) row[1]).longValue(),
                        (String) row[2],
                        (String) row[3],
                        (String) row[4],
                        (BigDecimal) row[5],
                        ((Number) row[6]).intValue(),
                        ((Number) row[7]).intValue(),
                        ((Number) row[8]).doubleValue(),
                        ((Number) row[9]).doubleValue(),
                        ((Number) row[10]).doubleValue()))
                .toList();
    }
}
