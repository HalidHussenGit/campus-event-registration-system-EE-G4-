package com.sit.campusevents.services;

import com.sit.campusevents.dao.AttendanceDAO;
import com.sit.campusevents.dao.RegistrationDAO;
import com.sit.campusevents.dao.UserDAO;
import com.sit.campusevents.models.Attendance;
import com.sit.campusevents.models.AttendanceStatus;
import com.sit.campusevents.models.Person;
import com.sit.campusevents.models.Registration;

import java.sql.SQLException;
import java.util.List;

public class AttendanceManager {

    private final AttendanceDAO attendanceDAO = new AttendanceDAO();
    private final RegistrationDAO registrationDAO = new RegistrationDAO();
    private final UserDAO userDAO = new UserDAO();
    private final EventOrganizerService organizerService = new EventOrganizerService();

    public void recordAttendance(Attendance attendance) throws SQLException {
        if (attendance == null) {
            throw new IllegalArgumentException("Attendance record is required.");
        }
        Person current = SessionManager.requireLoggedIn();
        markAttendance(
                attendance.getRegistrationId(),
                attendance.getAttendanceStatus(),
                attendance.getRecordedBy() > 0 ? attendance.getRecordedBy() : current.getUserId()
        );
    }

    public Attendance markAttendance(
            long registrationId,
            AttendanceStatus status,
            long recordedBy
    ) throws SQLException {
        Person current = SessionManager.requireLoggedIn();
        if (registrationId <= 0) {
            throw new IllegalArgumentException("Valid registration ID is required.");
        }
        if (status == null) {
            throw new IllegalArgumentException("Attendance status is required.");
        }
        Registration registration = registrationDAO.getRegistrationById(registrationId);
        if (registration == null) {
            if (!SessionManager.isAdmin()) {
                throw new SecurityException("Access denied.");
            }
            throw new IllegalArgumentException("Registration not found.");
        }
        organizerService.requireEventAccess(registration.getEventId());

        long markerId = recordedBy > 0 ? recordedBy : current.getUserId();
        Person marker = userDAO.findById(markerId);
        boolean markerAllowed = marker != null && marker.isActive()
                && ((marker.getRole() != null && marker.getRole().isOrganizerRole())
                || organizerService.isActiveOrganizer(registration.getEventId(), marker.getUserId()));
        if (!markerAllowed) {
            throw new IllegalArgumentException("Recorded-by user must be an active organizer.");
        }
        return attendanceDAO.upsertAttendance(registrationId, status, markerId);
    }

    public List<Attendance> getEventAttendance(long eventId) throws SQLException {
        if (eventId <= 0) {
            throw new IllegalArgumentException("Valid event ID is required.");
        }
        organizerService.requireEventAccess(eventId);
        return attendanceDAO.getEventAttendance(eventId);
    }

    public List<AttendanceDAO.AttendeeAttendanceRow> getConfirmedAttendeesForEvent(
            long eventId,
            String searchQuery
    ) throws SQLException {
        if (eventId <= 0) {
            throw new IllegalArgumentException("Valid event ID is required.");
        }
        organizerService.requireEventAccess(eventId);
        return attendanceDAO.getConfirmedAttendeesForEvent(eventId, searchQuery);
    }

    public boolean hasEligibleRegistration(long studentId, long eventId) throws SQLException {
        if (studentId <= 0 || eventId <= 0) {
            return false;
        }
        return attendanceDAO.hasEligibleRegistration(studentId, eventId);
    }
}
