package com.labor.edu.util;

/** Haversine 公式计算两经纬度点间球面距离（米）。 */
public class GeoUtil {
    private static final double R = 6_371_000.0; // 地球半径，米

    public static double distance(double lat1, double lng1, double lat2, double lng2) {
        double phi1 = Math.toRadians(lat1);
        double phi2 = Math.toRadians(lat2);
        double dPhi = Math.toRadians(lat2 - lat1);
        double dLambda = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dPhi / 2) * Math.sin(dPhi / 2)
                 + Math.cos(phi1) * Math.cos(phi2) * Math.sin(dLambda / 2) * Math.sin(dLambda / 2);
        return 2 * R * Math.asin(Math.sqrt(a));
    }
}
