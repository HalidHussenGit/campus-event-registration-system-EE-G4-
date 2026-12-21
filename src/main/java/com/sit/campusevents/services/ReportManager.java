package com.sit.campusevents.services;

import com.sit.campusevents.dao.ReportDAO;

import java.sql.SQLException;
import java.util.List;

public class ReportManager {

    private final ReportDAO reportDAO = new ReportDAO();

    public ReportDAO.EventSummaryMetrics getEventSummaryMetrics(long organizerId) throws SQLException {
        SessionManager.requireOrganizer();
        return reportDAO.getEventSummaryMetrics(organizerId);
    }

    public List<ReportDAO.CategoryBreakdownRow> getCategoryBreakdown(long organizerId) throws SQLException {
        SessionManager.requireOrganizer();
        return reportDAO.getCategoryBreakdown(organizerId);
    }

    public List<ReportDAO.EventRegistrationReportRow> getEventRegistrationAndAttendanceReport(long organizerId)
            throws SQLException {
        SessionManager.requireOrganizer();
        return reportDAO.getEventRegistrationAndAttendanceReport(organizerId);
    }

    public List<ReportDAO.TicketUtilizationRow> getTicketUtilizationReport(long organizerId) throws SQLException {
        SessionManager.requireOrganizer();
        return reportDAO.getTicketUtilizationReport(organizerId);
    }
}
