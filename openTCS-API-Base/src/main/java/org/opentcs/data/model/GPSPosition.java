package org.opentcs.data.model;

import java.io.Serializable;

public class GPSPosition implements Serializable, Cloneable {
    private double lng;
    private double lat;

    public GPSPosition() {
    }

    public GPSPosition(double lng, double lat) {
        this.lng = lng;
        this.lat = lat;
    }

    public GPSPosition(GPSPosition gps) {
        this(gps.lng, gps.lat);
    }

    public double getLng() {
        return lng;
    }

    public void setLng(double lng) {
        this.lng = lng;
    }

    public double getLat() {
        return lat;
    }

    public void setLat(double lat) {
        this.lat = lat;
    }

    @Override
    public int hashCode() {
        return Double.hashCode(lng) ^ Double.hashCode(lat);
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof GPSPosition)) {
            return false;
        }
        GPSPosition gps = (GPSPosition) o;
        return (gps.lat == lat && gps.lng == lng);
    }

    @Override
    protected Object clone() {
        try {
            GPSPosition clone = (GPSPosition) super.clone();
            return clone;
        }
        catch (CloneNotSupportedException exc) {
            throw new IllegalStateException("Unexpected exception", exc);
        }
    }

    @Override
    public String toString() {
        return "GPSPosition{" +
                "lng=" + lng +
                ", lat=" + lat +
                '}';
    }
}
