
package com.sit.campusevents.services;

import com.sit.campusevents.models.Attendance;
import com.sit.campusevents.models.AttendanceStatus;

import java.util.List;

public class AttendanceManager {

    // Records a new attendance record
    public void recordAttendance(Attendance attendance) {
        // Implementation will be added in Milestone 2
        throw new UnsupportedOperationException("Not implemented yet");
    }

    // Marks a student's attendance as PRESENT or ABSENT
    public void markAttendance(long registrationId,
                               AttendanceStatus status,
                               long recordedBy) {
        // Implementation will be added in Milestone 2
        throw new UnsupportedOperationException("Not implemented yet");
    }

    // Retrieves all attendance records for a particular event
    public List<Attendance> getEventAttendance(long eventId) {
        // Implementation will be added in Milestone 2
        throw new UnsupportedOperationException("Not implemented yet");
    }

    // Checks whether a student has an eligible registration for an event
    public boolean hasEligibleRegistration(long studentId, long eventId) {
        // Implementation will be added in Milestone 2
        throw new UnsupportedOperationException("Not implemented yet");
    }
}
