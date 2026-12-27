package com.sit.campusevents.controllers;

import com.sit.campusevents.dao.RegistrationDAO.CancelResult;
import com.sit.campusevents.dao.RegistrationDAO.RegistrationDetail;
import com.sit.campusevents.models.Event;
import com.sit.campusevents.models.RegistrationStatus;
import com.sit.campusevents.services.EventManager;
import com.sit.campusevents.services.RegistrationManager;
import com.sit.campusevents.services.WaitingListManager;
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
import java.util.ArrayList;
import java.util.List;

public class RegistrationController {

    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final long organizerId;
    private final EventManager eventManager = new EventManager();
    private final RegistrationManager registrationManager = new RegistrationManager();
    private final WaitingListManager waitingListManager = new WaitingListManager();

    private final ScrollPane root = new ScrollPane();
    private final ComboBox<EventOption> eventFilterBox = new ComboBox<>();
    private final ComboBox<String> statusFilterBox = new ComboBox<>();
    private final TextField searchField = new TextField();
    private final Label summaryLabel = new Label();
    private final TableView<RegistrationDetail> table = new TableView<>();

    private record EventOption(Long eventId, String label) {
        @Override
        public String toString() {
            return label;
        }
    }

    public RegistrationController() {
        this(0);
    }

    public RegistrationController(long organizerId) {
        this(organizerId, null);
    }

    public RegistrationController(long organizerId, Long initialEventId) {
        this.organizerId = organizerId;

        VBox page = new VBox(20);
        page.setPadding(new Insets(30));
        page.setStyle("-fx-background-color: " + UiHelper.BACKGROUND + ";");

        Label heading = new Label("Event Registrations");
        heading.setStyle("-fx-font-size: 25px; -fx-font-weight: bold; -fx-text-fill: " + UiHelper.TEXT + ";");
        Label subtitle = new Label("Review confirmed, waitlisted, and cancelled registrations with automatic FIFO promotion.");
        subtitle.setStyle("-fx-font-size: 13px; -fx-text-fill: " + UiHelper.MUTED + ";");

        VBox card = UiHelper.createCard();
        card.setPadding(new Insets(20));

        eventFilterBox.setPrefWidth(220);
        UiHelper.styleInput(eventFilterBox);
        eventFilterBox.setOnAction(e -> refreshTable());

        statusFilterBox.setItems(FXCollections.observableArrayList("ALL", "CONFIRMED", "WAITLISTED", "CANCELLED"));
        statusFilterBox.setValue("ALL");
        statusFilterBox.setPrefWidth(140);
        UiHelper.styleInput(statusFilterBox);
        statusFilterBox.setOnAction(e -> refreshTable());

        searchField.setPromptText("Search name, email, or ref...");
        searchField.setPrefWidth(210);
        UiHelper.styleInput(searchField);
        searchField.setOnAction(e -> refreshTable());

        Button refreshBtn = new Button("Refresh");
        UiHelper.styleSecondaryButton(refreshBtn);
        refreshBtn.setOnAction(e -> refreshTable());

        Button promoteBtn = new Button("Promote Waitlisted");
        UiHelper.styleSecondaryButton(promoteBtn);
        promoteBtn.setOnAction(e -> promoteSelectedEventWaitlist());

        Button cancelBtn = new Button("Cancel Registration");
        UiHelper.stylePrimaryButton(cancelBtn);
        cancelBtn.setOnAction(e -> cancelSelected());

        HBox toolbar = new HBox(10, eventFilterBox, statusFilterBox, searchField, refreshBtn, promoteBtn, cancelBtn);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        summaryLabel.setStyle("-fx-font-size: 13px; -fx-text-fill: " + UiHelper.TEXT + "; -fx-font-weight: bold;");

        configureTable();

        card.getChildren().addAll(toolbar, summaryLabel, table);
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
        TableColumn<RegistrationDetail, String> refCol = new TableColumn<>("Booking Ref");
        refCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().bookingReference()));
        refCol.setPrefWidth(140);

        TableColumn<RegistrationDetail, String> eventCol = new TableColumn<>("Event");
        eventCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().eventTitle()));
        eventCol.setPrefWidth(180);

        TableColumn<RegistrationDetail, String> nameCol = new TableColumn<>("Attendee");
        nameCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().attendeeName()));
        nameCol.setPrefWidth(150);

        TableColumn<RegistrationDetail, String> emailCol = new TableColumn<>("Email");
        emailCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().attendeeEmail()));
        emailCol.setPrefWidth(180);

        TableColumn<RegistrationDetail, String> ticketCol = new TableColumn<>("Ticket");
        ticketCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().ticketName()));
        ticketCol.setPrefWidth(110);

        TableColumn<RegistrationDetail, String> statusCol = new TableColumn<>("Status");
        statusCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().status().name()));
        statusCol.setPrefWidth(100);

        TableColumn<RegistrationDetail, String> timeCol = new TableColumn<>("Registered At");
        timeCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().registeredAt() != null ? c.getValue().registeredAt().format(DT_FMT) : ""));
        timeCol.setPrefWidth(135);

        table.getColumns().addAll(List.of(refCol, eventCol, nameCol, emailCol, ticketCol, statusCol, timeCol));
        table.setPrefHeight(420);
        table.setPlaceholder(new Label("No registrations found."));
    }

    private void loadEvents(Long initialEventId) {
        try {
            List<EventOption> options = new ArrayList<>();
            options.add(new EventOption(null, "All Events"));
            List<Event> events = organizerId > 0
                    ? eventManager.getOrganizerEvents(organizerId, null, null)
                    : eventManager.getAllEvents();
            EventOption initialOption = options.get(0);
            for (Event ev : events) {
                EventOption opt = new EventOption(ev.getEventId(), ev.getTitle() + " (#" + ev.getEventId() + ")");
                options.add(opt);
                if (initialEventId != null && ev.getEventId() == initialEventId) {
                    initialOption = opt;
                }
            }
            eventFilterBox.setItems(FXCollections.observableArrayList(options));
            eventFilterBox.setValue(initialOption);
        } catch (SQLException | SecurityException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "Registrations",
                    ErrorHandler.toUserMessage(ex, "Loading events"));
        }
    }

    private void refreshTable() {
        try {
            EventOption selectedEvent = eventFilterBox.getValue();
            Long eventId = selectedEvent == null ? null : selectedEvent.eventId();
            String st = statusFilterBox.getValue();
            RegistrationStatus status = (st == null || "ALL".equals(st)) ? null : RegistrationStatus.valueOf(st);

            List<RegistrationDetail> rows = registrationManager.searchRegistrationsForOrganizer(
                    eventId, status, searchField.getText());
            table.setItems(FXCollections.observableArrayList(rows));

            long confirmed = rows.stream().filter(r -> r.status() == RegistrationStatus.CONFIRMED).count();
            long waitlisted = rows.stream().filter(r -> r.status() == RegistrationStatus.WAITLISTED).count();
            long cancelled = rows.stream().filter(r -> r.status() == RegistrationStatus.CANCELLED).count();
            summaryLabel.setText("Showing " + rows.size() + " registrations | Confirmed: " + confirmed
                    + " | Waitlisted: " + waitlisted + " | Cancelled: " + cancelled);
        } catch (SQLException | SecurityException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "Registrations",
                    ErrorHandler.toUserMessage(ex, "Loading registrations"));
        }
    }

    private void promoteSelectedEventWaitlist() {
        EventOption selectedEvent = eventFilterBox.getValue();
        if (selectedEvent == null || selectedEvent.eventId() == null) {
            UiHelper.showAlert(Alert.AlertType.WARNING, "Waitlist Promotion",
                    "Select a specific event in the event filter first.");
            return;
        }
        try {
            int promoted = waitingListManager.promoteAllEligibleWaitlisted(selectedEvent.eventId());
            refreshTable();
            UiHelper.showAlert(Alert.AlertType.INFORMATION, "Waitlist Promotion",
                    promoted > 0
                            ? "Promoted " + promoted + " waitlisted registration(s) to CONFIRMED."
                            : "No eligible waitlisted registrations could be promoted.");
        } catch (SQLException | IllegalArgumentException | IllegalStateException | SecurityException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "Waitlist Promotion",
                    ErrorHandler.toUserMessage(ex, "Waitlist promotion"));
        }
    }

    private void cancelSelected() {
        RegistrationDetail selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiHelper.showAlert(Alert.AlertType.WARNING, "Registrations", "Select a registration to cancel.");
            return;
        }
        if (!UiHelper.confirmAction("Cancel Registration",
                "Cancel registration " + selected.bookingReference() + " for " + selected.attendeeName() + "?")) {
            return;
        }
        try {
            CancelResult result = waitingListManager.cancelAndGetPromotion(selected.registrationId());
            if (!result.cancelled()) {
                UiHelper.showAlert(Alert.AlertType.INFORMATION, "Registrations",
                        "This registration is already cancelled or could not be found.");
                return;
            }
            String msg = "Registration " + selected.bookingReference() + " cancelled.";
            if (result.promotedRegistrationId() != null) {
                msg += "\nWaitlisted registration #" + result.promotedRegistrationId()
                        + " was automatically promoted to CONFIRMED (FIFO).";
            }
            UiHelper.showAlert(Alert.AlertType.INFORMATION, "Registrations", msg);
            refreshTable();
        } catch (SQLException | IllegalArgumentException | IllegalStateException | SecurityException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "Registrations",
                    ErrorHandler.toUserMessage(ex, "Cancelling registration"));
        }
    }
}
