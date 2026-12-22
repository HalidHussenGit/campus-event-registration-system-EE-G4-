package com.sit.campusevents.models;

public class Organizer extends Person {

    public Organizer() {
        this.role = UserRole.ORGANIZER;
        this.accountStatus = "ACTIVE";
    }
}
