
package com.sit.campusevents.models;

public abstract class Person {

    protected long userId;
    protected String fullName;
    protected String firstName;
    protected String lastName;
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
        if (fullName != null && !fullName.isBlank()) {
            return fullName;
        }
        return combineNames(firstName, lastName);
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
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

    public void setFirstName(String firstName) {
        this.firstName = (firstName == null || firstName.isBlank()) ? null : firstName.trim();
        syncFullNameFromParts();
    }

    public void setLastName(String lastName) {
        this.lastName = (lastName == null || lastName.isBlank()) ? null : lastName.trim();
        syncFullNameFromParts();
    }

    public void setNameParts(String firstName, String lastName) {
        this.firstName = (firstName == null || firstName.isBlank()) ? null : firstName.trim();
        this.lastName = (lastName == null || lastName.isBlank()) ? null : lastName.trim();
        syncFullNameFromParts();
    }

    private void syncFullNameFromParts() {
        String combined = combineNames(this.firstName, this.lastName);
        if (combined != null) {
            this.fullName = combined;
        }
    }

    public static String combineNames(String first, String last) {
        String f = (first == null || first.isBlank()) ? null : first.trim();
        String l = (last == null || last.isBlank()) ? null : last.trim();
        if (f == null && l == null) {
            return null;
        }
        if (f == null) {
            return l;
        }
        return l == null ? f : (f + " " + l);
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
