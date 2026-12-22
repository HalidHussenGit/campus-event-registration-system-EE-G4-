package com.sit.campusevents;

import com.sit.campusevents.dao.DashboardDAO;
import com.sit.campusevents.dao.UserDAO;
import com.sit.campusevents.models.Person;
import com.sit.campusevents.models.Student;
import com.sit.campusevents.services.ReportManager;
import com.sit.campusevents.services.SessionManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DashboardAndReportTest {

    private final DashboardDAO dashboardDAO = new DashboardDAO();
    private final ReportManager reportManager = new ReportManager();
    private final UserDAO userDAO = new UserDAO();

    @AfterEach
    void cleanup() {
        SessionManager.clearSession();
    }

    @Test
    void reportsRequireOrganizerAndReturnConsistentAggregations() throws Exception {
        SessionManager.setCurrentUser(new Student());
        assertThrows(SecurityException.class, () -> reportManager.getEventSummaryMetrics(2L));

        Person organizer = userDAO.findById(2L);
        SessionManager.setCurrentUser(organizer);

        assertThrows(IllegalArgumentException.class, () -> reportManager.getOverallTotals(0L));

        DashboardDAO.DashboardStats stats = dashboardDAO.getOrganizerDashboardStats(organizer.getUserId());
        assertTrue(stats.totalEvents() >= 0);
        assertNotNull(dashboardDAO.getOrganizerEventsOverview(organizer.getUserId()));

        assertNotNull(reportManager.getEventSummaryMetrics(organizer.getUserId()));
        assertNotNull(reportManager.getCategoryBreakdown(organizer.getUserId()));
        assertNotNull(reportManager.getEventRegistrationAndAttendanceReport(organizer.getUserId()));
        assertNotNull(reportManager.getTicketUtilizationReport(organizer.getUserId()));
        assertNotNull(reportManager.getOverallTotals(organizer.getUserId()));
    }
}
