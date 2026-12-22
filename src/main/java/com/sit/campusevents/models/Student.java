package com.sit.campusevents.models;

public class Student extends Person {

    public Student() {
        this.role = UserRole.USER;
        this.accountStatus = "ACTIVE";
    }
}
