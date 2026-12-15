package com.campuscare.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** A preset item that can be reported (a light, a window, the stairs ...), in one place of one building. */
@Entity
@Table(name = "inventory_items")
public class InventoryItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    /** Used for icons and for triage: furniture, electrical, lighting, structure, equipment, security, climate ... */
    @Column(nullable = false, length = 50)
    private String category;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "building_id", nullable = false)
    private Building building;

    /** The place the item is in. Its building is always the building of the space. */
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "space_id", nullable = false)
    private Space space;

    @Column(name = "safety_critical", nullable = false)
    private boolean safetyCritical;

    protected InventoryItem() {}

    public InventoryItem(String name, String category, Space space, boolean safetyCritical) {
        this.name = name;
        this.category = category;
        this.building = space.getBuilding();
        this.space = space;
        this.safetyCritical = safetyCritical;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getCategory() { return category; }
    public Building getBuilding() { return building; }
    public Space getSpace() { return space; }

    /** Where in the building the item is, for example "Floor 2" or "Cafeteria (floor -1)". */
    public String getLocation() { return space.getLabel(); }

    public boolean isSafetyCritical() { return safetyCritical; }
}
