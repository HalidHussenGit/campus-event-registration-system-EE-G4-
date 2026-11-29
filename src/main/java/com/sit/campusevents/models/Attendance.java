
package com.sit.campusevents.models;

import java.time.LocalDateTime;

public class Attendance {

    private long attendanceId;
    private long registrationId;
    private AttendanceStatus attendanceStatus;
    private long recordedBy;
    private LocalDateTime markedAt;

    // Constructor
    public Attendance(long attendanceId, long registrationId,
                      AttendanceStatus attendanceStatus,
                      long recordedBy, LocalDateTime markedAt) {

        this.attendanceId = attendanceId;
        this.registrationId = registrationId;
        this.attendanceStatus = attendanceStatus;
        this.recordedBy = recordedBy;
        this.markedAt = markedAt;
    }

    // Getters
    public long getAttendanceId() {
        return attendanceId;
    }

    public long getRegistrationId() {
        return registrationId;
    }

    public AttendanceStatus getAttendanceStatus() {
        return attendanceStatus;
    }

    public long getRecordedBy() {
        return recordedBy;
    }

    public LocalDateTime getMarkedAt() {
        return markedAt;
    }

    // Setters
    public void setAttendanceStatus(AttendanceStatus attendanceStatus) {
        this.attendanceStatus = attendanceStatus;
    }

    public void setMarkedAt(LocalDateTime markedAt) {
        this.markedAt = markedAt;
    }
}
