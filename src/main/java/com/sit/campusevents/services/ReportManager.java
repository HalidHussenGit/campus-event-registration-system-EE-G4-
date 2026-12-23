package com.sit.campusevents.services;

import com.sit.campusevents.dao.ReportDAO;

import java.sql.SQLException;
import java.util.List;

public class ReportManager {

    private final ReportDAO reportDAO = new ReportDAO();
    private final EventOrganizerService organizerService = new EventOrganizerService();

    public ReportDAO.EventSummaryMetrics getEventSummaryMetrics(long organizerId) throws SQLException {
        SessionManager.requireAdmin();
        validateOrganizerId(organizerId);
        return reportDAO.getEventSummaryMetrics(organizerId);
    }

    public List<ReportDAO.CategoryBreakdownRow> getCategoryBreakdown(long organizerId) throws SQLException {
        SessionManager.requireAdmin();
        validateOrganizerId(organizerId);
        return reportDAO.getCategoryBreakdown(organizerId);
    }

    public List<ReportDAO.EventRegistrationReportRow> getEventRegistrationAndAttendanceReport(long organizerId)
            throws SQLException {
        SessionManager.requireAdmin();
        validateOrganizerId(organizerId);
        return reportDAO.getEventRegistrationAndAttendanceReport(organizerId);
    }

    public List<ReportDAO.TicketUtilizationRow> getTicketUtilizationReport(long organizerId) throws SQLException {
        SessionManager.requireAdmin();
        validateOrganizerId(organizerId);
        return reportDAO.getTicketUtilizationReport(organizerId);
    }

    public ReportDAO.OverallTotals getOverallTotals(long organizerId) throws SQLException {
        SessionManager.requireAdmin();
        validateOrganizerId(organizerId);
        return reportDAO.getOverallTotals(organizerId);
    }

    public List<ReportDAO.EventRegistrationReportRow> getScopedEventReport(long eventId, long eventOwnerId)
            throws SQLException {
        organizerService.requireEventAccess(eventId);
        return reportDAO.getEventRegistrationAndAttendanceReport(eventOwnerId).stream()
                .filter(r -> r.eventId() == eventId)
                .toList();
    }

    public List<ReportDAO.TicketUtilizationRow> getScopedTicketUtilization(long eventId, long eventOwnerId)
            throws SQLException {
        organizerService.requireEventAccess(eventId);
        return reportDAO.getTicketUtilizationReport(eventOwnerId).stream()
                .filter(r -> r.eventId() == eventId)
                .toList();
    }

    private void validateOrganizerId(long organizerId) {
        if (organizerId <= 0) {
            throw new IllegalArgumentException("Valid organizer ID is required.");
        }
    }
}
