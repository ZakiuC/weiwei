package com.tencent.map.geolocation.sapp;

import java.util.List;

/** Minimal slice of the real SDK interface used by the module. */
public interface TencentLocation {
    double getLatitude();
    double getLongitude();
    double getAltitude();
    float getAccuracy();
    float getSpeed();
    float getBearing();
    double getDirection();
    long getTime();
    long getElapsedRealtime();
    String getProvider();
    String getName();
    String getAddress();
    String getProvince();
    String getCity();
    String getDistrict();
    String getTown();
    String getVillage();
    String getStreet();
    String getStreetNo();
    String getCityCode();
    String getNation();
    String getIndoorBuildingId();
    String getIndoorBuildingFloor();
    int getIndoorLocationType();
    int getCoordinateType();
    List<?> getPoiList();
    Object getExtra();
    Integer getAreaStat();
    float getFakeProbability();
    int getFakeReason();
    int isMockGps();
    int getGpsQuality();
    int getGPSRssi();
}
