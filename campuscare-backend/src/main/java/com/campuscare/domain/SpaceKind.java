package com.campuscare.domain;

/** What kind of place a {@link Space} is. */
public enum SpaceKind {
    /** The general area of a floor: corridors, stairs and common areas. Every floor has exactly one. */
    AREA,
    /** A numbered room (added when the room numbers are known). */
    ROOM,
    AUDITORIUM,
    CAFETERIA,
    COFFEE_SHOP
}
