package com.purrfolio.mco1;

/** One pet shared with the signed-in user by someone else (3.1 Care Circle), read from pets/{petId}. */
public final class SharedPet {
    public final String id, name, ownerId, ownerName;

    public SharedPet(String id, String name, String ownerId, String ownerName) {
        this.id = id == null ? "" : id;
        this.name = name == null || name.trim().isEmpty() ? "Pet" : name.trim();
        this.ownerId = ownerId == null ? "" : ownerId;
        this.ownerName = ownerName == null || ownerName.trim().isEmpty() ? "the owner" : ownerName.trim();
    }
}
