
package com.sit.campusevents.models;

public abstract class Person {

    protected long userId;
    protected String fullName;
    protected String email;
    protected String passwordHash;
    protected UserRole role;
    protected String institutionalId;
    protected String department;
    protected String accountStatus;

    protected Person() {
    }

    public long getUserId() {
        return userId;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public UserRole getRole() {
        return role;
    }

    public String getInstitutionalId() {
        return institutionalId;
    }

    public String getDepartment() {
        return department;
    }

    public String getAccountStatus() {
        return accountStatus;
    }

    public void setUserId(long userId) {
        this.userId = userId;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public void setRole(UserRole role) {
        this.role = role;
    }

    public void setInstitutionalId(String institutionalId) {
        this.institutionalId = institutionalId;
    }

    public void setDepartment(String department) {
        this.department = department;
    }

    public void setAccountStatus(String accountStatus) {
        this.accountStatus = accountStatus;
    }

    public boolean isActive() {
        return "ACTIVE".equalsIgnoreCase(accountStatus);
    }

    @Override
    public String toString() {
        return fullName + " <" + email + "> [" + role + "]";
    }
}
