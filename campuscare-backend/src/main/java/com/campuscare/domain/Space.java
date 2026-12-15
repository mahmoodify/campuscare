package com.campuscare.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * A place inside a building where inventory items stand: the general area of a floor ("Floor 2"), a room,
 * a main auditorium, a cafeteria or a coffee shop.
 */
@Entity
@Table(name = "spaces")
public class Space {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "building_id", nullable = false)
    private Building building;

    /** Floor number (-1 = basement), or null when the floor is not known. A floor area always has one. */
    @Column(name = "floor_number")
    private Short floor;

    @Column(nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SpaceKind kind;

    protected Space() {}

    public Space(Building building, Integer floor, String name, SpaceKind kind) {
        this.building = building;
        this.floor = floor == null ? null : Short.valueOf(floor.shortValue());
        this.name = name;
        this.kind = kind;
    }

    public Long getId() { return id; }
    public Building getBuilding() { return building; }
    public Integer getFloor() { return floor == null ? null : Integer.valueOf(floor.intValue()); }
    public String getName() { return name; }
    public SpaceKind getKind() { return kind; }

    /** How the place is written next to a building name: "Floor 2", "Cafeteria (floor -1)", "Main auditorium". */
    public String getLabel() {
        return kind == SpaceKind.AREA || floor == null ? name : name + " (floor " + floor + ")";
    }
}
