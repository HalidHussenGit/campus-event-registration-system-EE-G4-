package com.sit.campusevents.controllers;

import com.sit.campusevents.dao.AttendanceDAO.AttendeeAttendanceRow;
import com.sit.campusevents.models.AttendanceStatus;
import com.sit.campusevents.models.Event;
import com.sit.campusevents.services.AttendanceManager;
import com.sit.campusevents.services.EventManager;
import com.sit.campusevents.utils.ErrorHandler;
import com.sit.campusevents.utils.UiHelper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.sql.SQLException;
import java.time.format.DateTimeFormatter;
import java.util.List;

public class AttendanceController {

    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final long organizerId;
    private final AttendanceManager attendanceManager = new AttendanceManager();
    private final EventManager eventManager = new EventManager();

    private final ScrollPane root = new ScrollPane();
    private final ComboBox<EventOption> eventBox = new ComboBox<>();
    private final TextField searchField = new TextField();
    private final TableView<AttendeeAttendanceRow> table = new TableView<>();
    private final Label statsLabel = new Label();

    private record EventOption(long eventId, String label) {
        @Override
        public String toString() {
            return label;
        }
    }

    public AttendanceController() {
        this(0);
    }

    public AttendanceController(long organizerId) {
        this(organizerId, null);
    }

    public AttendanceController(long organizerId, Long initialEventId) {
        this.organizerId = organizerId;

        VBox page = new VBox(20);
        page.setPadding(new Insets(30));
        page.setStyle("-fx-background-color: " + UiHelper.BACKGROUND + ";");

        Label heading = new Label("Student Attendance");
        heading.setStyle("-fx-font-size: 25px; -fx-font-weight: bold; -fx-text-fill: " + UiHelper.TEXT + ";");
        Label subtitle = new Label("Mark PRESENT or ABSENT for confirmed student registrations.");
        subtitle.setStyle("-fx-font-size: 13px; -fx-text-fill: " + UiHelper.MUTED + ";");

        VBox card = UiHelper.createCard();
        card.setPadding(new Insets(20));

        eventBox.setPrefWidth(260);
        eventBox.setPromptText("Select event");
        UiHelper.styleInput(eventBox);
        eventBox.setOnAction(e -> refreshTable());

        searchField.setPromptText("Search student name, email, or ref...");
        searchField.setPrefWidth(250);
        UiHelper.styleInput(searchField);

        Button searchBtn = new Button("Search");
        UiHelper.styleSecondaryButton(searchBtn);
        searchBtn.setOnAction(e -> refreshTable());

        Button refreshBtn = new Button("Refresh");
        UiHelper.styleSecondaryButton(refreshBtn);
        refreshBtn.setOnAction(e -> {
            EventOption prev = eventBox.getValue();
            loadEvents(prev != null ? prev.eventId() : null);
            refreshTable();
        });

        Button presentBtn = new Button("Mark Present");
        UiHelper.stylePrimaryButton(presentBtn);
        presentBtn.setOnAction(e -> markSelected(AttendanceStatus.PRESENT));

        Button absentBtn = new Button("Mark Absent");
        UiHelper.styleSecondaryButton(absentBtn);
        absentBtn.setOnAction(e -> markSelected(AttendanceStatus.ABSENT));

        HBox toolbar = new HBox(10, eventBox, searchField, searchBtn, refreshBtn, presentBtn, absentBtn);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        statsLabel.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: " + UiHelper.TEXT + ";");

        configureTable();

        card.getChildren().addAll(toolbar, statsLabel, table);
        page.getChildren().addAll(new VBox(6, heading, subtitle), card);

        root.setContent(page);
        root.setFitToWidth(true);
        root.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        root.setStyle("-fx-background: " + UiHelper.BACKGROUND + "; -fx-background-color: " + UiHelper.BACKGROUND + ";");

        loadEvents(initialEventId);
        refreshTable();
    }

    public Parent getView() {
        return root;
    }

    private void configureTable() {
        TableColumn<AttendeeAttendanceRow, String> refCol = new TableColumn<>("Booking Ref");
        refCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().bookingReference()));
        refCol.setPrefWidth(135);

        TableColumn<AttendeeAttendanceRow, String> nameCol = new TableColumn<>("Student Name");
        nameCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().attendeeName()));
        nameCol.setPrefWidth(160);

        TableColumn<AttendeeAttendanceRow, String> emailCol = new TableColumn<>("Email");
        emailCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().attendeeEmail()));
        emailCol.setPrefWidth(180);

        TableColumn<AttendeeAttendanceRow, String> ticketCol = new TableColumn<>("Ticket");
        ticketCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().ticketName()));
        ticketCol.setPrefWidth(110);

        TableColumn<AttendeeAttendanceRow, String> statusCol = new TableColumn<>("Attendance");
        statusCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().attendanceStatus()));
        statusCol.setPrefWidth(110);

        TableColumn<AttendeeAttendanceRow, String> recorderCol = new TableColumn<>("Recorded By");
        recorderCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().recordedByName() != null ? c.getValue().recordedByName() : "-"));
        recorderCol.setPrefWidth(130);

        TableColumn<AttendeeAttendanceRow, String> markedCol = new TableColumn<>("Marked At");
        markedCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().markedAt() != null ? c.getValue().markedAt().format(DT_FMT) : "-"));
        markedCol.setPrefWidth(130);

        table.getColumns().addAll(List.of(refCol, nameCol, emailCol, ticketCol, statusCol, recorderCol, markedCol));
        table.setPrefHeight(420);
        table.setPlaceholder(new Label("No confirmed student registrations for this event."));
    }

    private void loadEvents(Long initialEventId) {
        try {
            List<Event> events = organizerId > 0
                    ? eventManager.getOrganizerEvents(organizerId, null, null)
                    : eventManager.getAllEvents();
            List<EventOption> options = events.stream()
                    .map(e -> new EventOption(e.getEventId(), e.getTitle() + " (#" + e.getEventId() + ")"))
                    .toList();
            eventBox.setItems(FXCollections.observableArrayList(options));
            if (!options.isEmpty()) {
                EventOption chosen = options.get(0);
                if (initialEventId != null) {
                    chosen = options.stream()
                            .filter(o -> o.eventId() == initialEventId)
                            .findFirst()
                            .orElse(chosen);
                }
                eventBox.setValue(chosen);
            }
        } catch (SQLException | SecurityException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "Attendance",
                    ErrorHandler.toUserMessage(ex, "Loading events"));
        }
    }

    private void refreshTable() {
        EventOption selected = eventBox.getValue();
        if (selected == null) {
            table.getItems().clear();
            statsLabel.setText("No event selected.");
            return;
        }
        try {
            List<AttendeeAttendanceRow> rows = attendanceManager.getConfirmedAttendeesForEvent(
                    selected.eventId(), searchField.getText());
            table.setItems(FXCollections.observableArrayList(rows));
            long present = rows.stream().filter(r -> "PRESENT".equals(r.attendanceStatus())).count();
            long absent = rows.stream().filter(r -> "ABSENT".equals(r.attendanceStatus())).count();
            long unmarked = rows.size() - present - absent;
            statsLabel.setText("Confirmed: " + rows.size() + " | Present: " + present
                    + " | Absent: " + absent + " | Not Marked: " + unmarked);
        } catch (SQLException | SecurityException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "Attendance",
                    ErrorHandler.toUserMessage(ex, "Loading attendance"));
        }
    }

    private void markSelected(AttendanceStatus status) {
        AttendeeAttendanceRow selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiHelper.showAlert(Alert.AlertType.WARNING, "Attendance", "Select a confirmed attendee first.");
            return;
        }
        try {
            attendanceManager.markAttendance(selected.registrationId(), status, organizerId);
            refreshTable();
        } catch (SQLException | IllegalArgumentException | IllegalStateException | SecurityException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "Attendance",
                    ErrorHandler.toUserMessage(ex, "Recording attendance"));
        }
    }
}
