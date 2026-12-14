package com.boxhilltravel.core.constant;

import java.util.List;
import java.util.Locale;

/**
 * 第3层目的地的地点类型（holidays_destination.place_type）。
 * <p>
 * Level 3 holds both administrative units (provinces, states, regions...) and tourist places
 * (cities and areas). The type tells them apart; cities and areas point at their province through
 * {@code admin_parent_id}, while {@code parent_id} stays the country so every website feature keeps working.
 */
public final class DestinationPlaceType {

    public static final String PROVINCE = "Province";
    public static final String STATE = "State";
    public static final String TERRITORY = "Territory";
    public static final String PREFECTURE = "Prefecture";
    public static final String REGION = "Region";
    public static final String COUNTY = "County";
    public static final String DISTRICT = "District";
    public static final String DIVISION = "Division";
    public static final String DEPARTMENT = "Department";
    public static final String PARISH = "Parish";
    public static final String MUNICIPALITY = "Municipality";
    public static final String AUTONOMOUS_REGION = "Autonomous region";
    public static final String AUTONOMOUS_COMMUNITY = "Autonomous community";
    public static final String REPUBLIC = "Republic";
    public static final String SAR = "SAR";
    public static final String GOVERNORATE = "Governorate";
    public static final String EMIRATE = "Emirate";
    public static final String CAPITAL_DISTRICT = "Capital district";
    public static final String ISLAND = "Island";
    public static final String DEPENDENCY = "Dependency";
    public static final String CITY = "City";
    public static final String AREA = "Area";

    /** Every allowed value, in the order the admin dropdown shows them. */
    public static final List<String> ALL = List.of(
        PROVINCE, STATE, TERRITORY, PREFECTURE, REGION, COUNTY, DISTRICT, DIVISION, DEPARTMENT, PARISH,
        MUNICIPALITY, AUTONOMOUS_REGION, AUTONOMOUS_COMMUNITY, REPUBLIC, SAR, GOVERNORATE, EMIRATE,
        CAPITAL_DISTRICT, ISLAND, DEPENDENCY, CITY, AREA
    );

    /** Tourist places: they may have an "In province" link. */
    public static final List<String> TOURIST_PLACES = List.of(CITY, AREA);

    private DestinationPlaceType() {
    }

    /**
     * Returns the allowed spelling of a type, ignoring case and extra spaces, or null when unknown.
     */
    public static String canonical(String value) {
        if (value == null) {
            return null;
        }
        String wanted = value.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
        for (String type : ALL) {
            if (type.toLowerCase(Locale.ROOT).equals(wanted)) {
                return type;
            }
        }
        return null;
    }
}
