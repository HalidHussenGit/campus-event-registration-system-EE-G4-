package com.sit.campusevents.controllers;

import com.sit.campusevents.dao.ReportDAO.CategoryBreakdownRow;
import com.sit.campusevents.dao.ReportDAO.EventRegistrationReportRow;
import com.sit.campusevents.dao.ReportDAO.EventSummaryMetrics;
import com.sit.campusevents.dao.ReportDAO.TicketUtilizationRow;
import com.sit.campusevents.services.ReportManager;
import com.sit.campusevents.utils.UiHelper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import javafx.stage.FileChooser;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.SQLException;
import java.util.List;

public class ReportsController {

    private final long organizerId;
    private final ReportManager reportManager = new ReportManager();

    private final ScrollPane root = new ScrollPane();
    private final HBox metricsRow = new HBox(13);
    private final TableView<CategoryBreakdownRow> categoryTable = new TableView<>();
    private final TableView<EventRegistrationReportRow> eventReportTable = new TableView<>();
    private final TableView<TicketUtilizationRow> ticketTable = new TableView<>();

    public ReportsController() {
        this(0);
    }

    public ReportsController(long organizerId) {
        this.organizerId = organizerId;

        VBox page = new VBox(20);
        page.setPadding(new Insets(30));
        page.setStyle("-fx-background-color: " + UiHelper.BACKGROUND + ";");

        Label heading = new Label("Analytics & Reports");
        heading.setStyle("-fx-font-size: 25px; -fx-font-weight: bold; -fx-text-fill: " + UiHelper.TEXT + ";");
        Label subtitle = new Label("Real-time SQL aggregations for events, registrations, ticket capacity, attendance, and guests.");
        subtitle.setStyle("-fx-font-size: 13px; -fx-text-fill: " + UiHelper.MUTED + ";");

        Button refreshBtn = new Button("Refresh Reports");
        UiHelper.stylePrimaryButton(refreshBtn);
        refreshBtn.setOnAction(e -> loadReports());

        Button exportBtn = new Button("Export CSV");
        UiHelper.styleSecondaryButton(exportBtn);
        exportBtn.setOnAction(e -> exportEventReportCsv());

        HBox headerRow = new HBox(10, new VBox(6, heading, subtitle), new Region(), exportBtn, refreshBtn);
        HBox.setHgrow(headerRow.getChildren().get(1), Priority.ALWAYS);
        headerRow.setAlignment(Pos.CENTER_LEFT);

        configureCategoryTable();
        configureEventReportTable();
        configureTicketTable();

        VBox categoryCard = UiHelper.createCard();
        categoryCard.setPadding(new Insets(20));
        categoryCard.getChildren().addAll(UiHelper.sectionHeading("Events by Category"), categoryTable);

        VBox eventCard = UiHelper.createCard();
        eventCard.setPadding(new Insets(20));
        eventCard.getChildren().addAll(
                UiHelper.sectionHeading("Registrations, Attendance Rate & Guest Participation per Event"),
                eventReportTable);

        VBox ticketCard = UiHelper.createCard();
        ticketCard.setPadding(new Insets(20));
        ticketCard.getChildren().addAll(UiHelper.sectionHeading("Ticket Capacity Utilization"), ticketTable);

        page.getChildren().addAll(headerRow, metricsRow, categoryCard, eventCard, ticketCard);

        root.setContent(page);
        root.setFitToWidth(true);
        root.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        root.setStyle("-fx-background: " + UiHelper.BACKGROUND + "; -fx-background-color: " + UiHelper.BACKGROUND + ";");

        loadReports();
    }

    public Parent getView() {
        return root;
    }

    private void configureCategoryTable() {
        TableColumn<CategoryBreakdownRow, String> catCol = new TableColumn<>("Category");
        catCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().category()));
        catCol.setPrefWidth(250);

        TableColumn<CategoryBreakdownRow, String> countCol = new TableColumn<>("Events");
        countCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().eventCount())));
        countCol.setPrefWidth(120);

        TableColumn<CategoryBreakdownRow, String> capCol = new TableColumn<>("Total Capacity");
        capCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().totalCapacity())));
        capCol.setPrefWidth(150);

        categoryTable.getColumns().addAll(List.of(catCol, countCol, capCol));
        categoryTable.setPrefHeight(180);
        categoryTable.setPlaceholder(new Label("No category data available."));
    }

    private void configureEventReportTable() {
        TableColumn<EventRegistrationReportRow, String> titleCol = new TableColumn<>("Event");
        titleCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().eventTitle()));
        titleCol.setPrefWidth(170);

        TableColumn<EventRegistrationReportRow, String> statusCol = new TableColumn<>("Status");
        statusCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                UiHelper.formatEventStatus(c.getValue().status())));
        statusCol.setPrefWidth(95);

        TableColumn<EventRegistrationReportRow, String> capCol = new TableColumn<>("Cap");
        capCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().capacity())));
        capCol.setPrefWidth(55);

        TableColumn<EventRegistrationReportRow, String> confCol = new TableColumn<>("Confirmed");
        confCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().confirmed())));
        confCol.setPrefWidth(80);

        TableColumn<EventRegistrationReportRow, String> waitCol = new TableColumn<>("Waitlist");
        waitCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().waitlisted())));
        waitCol.setPrefWidth(70);

        TableColumn<EventRegistrationReportRow, String> cancCol = new TableColumn<>("Cancelled");
        cancCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().cancelled())));
        cancCol.setPrefWidth(75);

        TableColumn<EventRegistrationReportRow, String> presCol = new TableColumn<>("Present");
        presCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().present())));
        presCol.setPrefWidth(65);

        TableColumn<EventRegistrationReportRow, String> absCol = new TableColumn<>("Absent");
        absCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().absent())));
        absCol.setPrefWidth(65);

        TableColumn<EventRegistrationReportRow, String> rateCol = new TableColumn<>("Att. Rate");
        rateCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().attendanceRatePercent() + "%"));
        rateCol.setPrefWidth(80);

        TableColumn<EventRegistrationReportRow, String> guestCol = new TableColumn<>("Guests (Inv/Conf/Pres)");
        guestCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().totalGuests() + " / " + c.getValue().confirmedGuests() + " / " + c.getValue().presentGuests()));
        guestCol.setPrefWidth(155);

        eventReportTable.getColumns().addAll(List.of(
                titleCol, statusCol, capCol, confCol, waitCol, cancCol, presCol, absCol, rateCol, guestCol));
        eventReportTable.setPrefHeight(240);
        eventReportTable.setPlaceholder(new Label("No events found."));
    }

    private void configureTicketTable() {
        TableColumn<TicketUtilizationRow, String> evCol = new TableColumn<>("Event");
        evCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().eventTitle()));
        evCol.setPrefWidth(200);

        TableColumn<TicketUtilizationRow, String> tickCol = new TableColumn<>("Ticket Type");
        tickCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().ticketName()));
        tickCol.setPrefWidth(140);

        TableColumn<TicketUtilizationRow, String> priceCol = new TableColumn<>("Price");
        priceCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().price().toPlainString() + " ETB"));
        priceCol.setPrefWidth(100);

        TableColumn<TicketUtilizationRow, String> capCol = new TableColumn<>("Capacity");
        capCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().ticketCapacity())));
        capCol.setPrefWidth(85);

        TableColumn<TicketUtilizationRow, String> soldCol = new TableColumn<>("Confirmed");
        soldCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().confirmedCount())));
        soldCol.setPrefWidth(85);

        TableColumn<TicketUtilizationRow, String> utilCol = new TableColumn<>("Utilization");
        utilCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().utilizationPercent() + "%"));
        utilCol.setPrefWidth(95);

        TableColumn<TicketUtilizationRow, String> revCol = new TableColumn<>("Est. Revenue");
        revCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().confirmedRevenue().toPlainString() + " ETB"));
        revCol.setPrefWidth(120);

        ticketTable.getColumns().addAll(List.of(evCol, tickCol, priceCol, capCol, soldCol, utilCol, revCol));
        ticketTable.setPrefHeight(220);
        ticketTable.setPlaceholder(new Label("No ticket types found."));
    }

    private void loadReports() {
        try {
            EventSummaryMetrics m = reportManager.getEventSummaryMetrics(organizerId);
            metricsRow.getChildren().setAll(
                    createMetricCard("Total Events", String.valueOf(m.totalEvents()), "All statuses"),
                    createMetricCard("Announced / Upcoming",
                            m.publishedEvents() + " / " + m.upcomingPublishedEvents(), "Live & scheduled"),
                    createMetricCard("Completed", String.valueOf(m.completedEvents()), "Finished events"),
                    createMetricCard("Draft / Cancelled",
                            m.draftEvents() + " / " + m.cancelledEvents(), "Not announced or cancelled")
            );
            categoryTable.setItems(FXCollections.observableArrayList(reportManager.getCategoryBreakdown(organizerId)));
            eventReportTable.setItems(FXCollections.observableArrayList(
                    reportManager.getEventRegistrationAndAttendanceReport(organizerId)));
            ticketTable.setItems(FXCollections.observableArrayList(
                    reportManager.getTicketUtilizationReport(organizerId)));
        } catch (SQLException | SecurityException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "Reports", "Unable to load reports: " + ex.getMessage());
        }
    }

    private VBox createMetricCard(String title, String value, String desc) {
        VBox card = new VBox(8);
        card.setPadding(new Insets(15));
        card.setPrefHeight(110);
        card.setMaxWidth(Double.MAX_VALUE);
        card.setStyle("-fx-background-color: white; -fx-border-color: " + UiHelper.BORDER + ";");
        HBox.setHgrow(card, Priority.ALWAYS);

        Region accent = new Region();
        accent.setPrefHeight(3);
        accent.setMaxHeight(3);
        accent.setStyle("-fx-background-color: " + UiHelper.ORANGE + ";");

        Label t = new Label(title);
        t.setStyle("-fx-text-fill: " + UiHelper.MUTED + "; -fx-font-size: 12px;");
        Label v = new Label(value);
        v.setStyle("-fx-text-fill: " + UiHelper.TEXT + "; -fx-font-size: 22px; -fx-font-weight: bold;");
        Label d = new Label(desc);
        d.setStyle("-fx-text-fill: " + UiHelper.MUTED + "; -fx-font-size: 10px;");

        card.getChildren().addAll(accent, t, v, d);
        return card;
    }

    private void exportEventReportCsv() {
        List<EventRegistrationReportRow> rows = eventReportTable.getItems();
        if (rows == null || rows.isEmpty()) {
            UiHelper.showAlert(Alert.AlertType.INFORMATION, "Export Reports", "No event report rows to export.");
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Save Event Report CSV");
        chooser.setInitialFileName("sit-event-report.csv");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files", "*.csv"));
        File file = chooser.showSaveDialog(root.getScene() != null ? root.getScene().getWindow() : null);
        if (file == null) {
            return;
        }
        StringBuilder sb = new StringBuilder(
                "Event,Status,Capacity,Confirmed,Waitlisted,Cancelled,Present,Absent,AttendanceRate%,GuestsTotal,GuestsConfirmed,GuestsPresent\n");
        for (EventRegistrationReportRow r : rows) {
            sb.append('"').append(r.eventTitle().replace("\"", "\"\"")).append('"').append(',')
                    .append(UiHelper.formatEventStatus(r.status())).append(',')
                    .append(r.capacity()).append(',')
                    .append(r.confirmed()).append(',')
                    .append(r.waitlisted()).append(',')
                    .append(r.cancelled()).append(',')
                    .append(r.present()).append(',')
                    .append(r.absent()).append(',')
                    .append(r.attendanceRatePercent()).append(',')
                    .append(r.totalGuests()).append(',')
                    .append(r.confirmedGuests()).append(',')
                    .append(r.presentGuests()).append('\n');
        }
        try {
            Files.writeString(file.toPath(), sb.toString(), StandardCharsets.UTF_8);
            UiHelper.showAlert(Alert.AlertType.INFORMATION, "Export Reports", "Report exported to " + file.getName());
        } catch (IOException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "Export Reports", "Failed to write CSV: " + ex.getMessage());
        }
    }
}
