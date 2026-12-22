package com.sit.campusevents.services;

import com.sit.campusevents.dao.AttendanceDAO;
import com.sit.campusevents.dao.UserDAO;
import com.sit.campusevents.models.Attendance;
import com.sit.campusevents.models.AttendanceStatus;
import com.sit.campusevents.models.Person;

import java.sql.SQLException;
import java.util.List;

public class AttendanceManager {

    private final AttendanceDAO attendanceDAO = new AttendanceDAO();
    private final UserDAO userDAO = new UserDAO();

    public void recordAttendance(Attendance attendance) throws SQLException {
        SessionManager.requireOrganizer();
        if (attendance == null) {
            throw new IllegalArgumentException("Attendance record is required.");
        }
        markAttendance(
                attendance.getRegistrationId(),
                attendance.getAttendanceStatus(),
                attendance.getRecordedBy() > 0
                        ? attendance.getRecordedBy()
                        : SessionManager.requireOrganizer().getUserId()
        );
    }

    public Attendance markAttendance(
            long registrationId,
            AttendanceStatus status,
            long recordedBy
    ) throws SQLException {
        Person organizer = SessionManager.requireOrganizer();
        if (registrationId <= 0) {
            throw new IllegalArgumentException("Valid registration ID is required.");
        }
        if (status == null) {
            throw new IllegalArgumentException("Attendance status is required.");
        }
        long markerId = recordedBy > 0 ? recordedBy : organizer.getUserId();
        Person marker = userDAO.findById(markerId);
        if (marker == null || !marker.isActive()
                || marker.getRole() == null || !marker.getRole().isOrganizerRole()) {
            throw new IllegalArgumentException("Recorded-by user must be an active organizer.");
        }
        return attendanceDAO.upsertAttendance(registrationId, status, markerId);
    }

    public List<Attendance> getEventAttendance(long eventId) throws SQLException {
        SessionManager.requireOrganizer();
        if (eventId <= 0) {
            throw new IllegalArgumentException("Valid event ID is required.");
        }
        return attendanceDAO.getEventAttendance(eventId);
    }

    public List<AttendanceDAO.AttendeeAttendanceRow> getConfirmedAttendeesForEvent(
            long eventId,
            String searchQuery
    ) throws SQLException {
        SessionManager.requireOrganizer();
        if (eventId <= 0) {
            throw new IllegalArgumentException("Valid event ID is required.");
        }
        return attendanceDAO.getConfirmedAttendeesForEvent(eventId, searchQuery);
    }

    public boolean hasEligibleRegistration(long studentId, long eventId) throws SQLException {
        if (studentId <= 0 || eventId <= 0) {
            return false;
        }
        return attendanceDAO.hasEligibleRegistration(studentId, eventId);
    }
}
