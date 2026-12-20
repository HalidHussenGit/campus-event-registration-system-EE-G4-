package com.sit.campusevents;


public class RegistrationManagerTest {

    public static void main(String[] args) {

        RegistrationManager manager = new RegistrationManager();

        // Test 1: Register the first student
        Registration r1 = manager.registerStudent(
                101, 1, 1, 2, true);

        // Test 2: Register the second student
        Registration r2 = manager.registerStudent(
                102, 1, 1, 2, true);

        // Test 3: Register the third student
        Registration r3 = manager.registerStudent(
                103, 1, 1, 2, true);

        // Test 4: Try registering the first student again
        Registration r4 = manager.registerStudent(
                101, 1, 1, 2, true);

        // Display registration statuses
        System.out.println("\n--- Registration Results ---");

        System.out.println("Student 101: "
                + r1.getRegistrationStatus());

        System.out.println("Student 102: "
                + r2.getRegistrationStatus());

        System.out.println("Student 103: "
                + r3.getRegistrationStatus());

        System.out.println("Duplicate registration: " + r4);

        // Test 5: Cancel the first registration
        System.out.println("\n--- Cancellation Test ---");

        boolean cancelled = manager.cancelRegistration(
                r1.getRegistrationId());

        System.out.println("Cancellation result: " + cancelled);

        // Test 6: Check the confirmed count
        System.out.println("\n--- Final Counts ---");

        System.out.println("Confirmed: "
                + manager.getConfirmedCount(1, 1));

        System.out.println("Waitlisted: "
                + manager.getWaitlistedCount(1, 1));
    }
}

