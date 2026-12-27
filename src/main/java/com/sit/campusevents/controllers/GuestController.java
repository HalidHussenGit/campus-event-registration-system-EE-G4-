package com.sit.campusevents.controllers;

import com.sit.campusevents.models.Event;
import com.sit.campusevents.models.Guest;
import com.sit.campusevents.models.Guest.GuestAttendanceStatus;
import com.sit.campusevents.models.Guest.GuestType;
import com.sit.campusevents.models.Guest.InvitationStatus;
import com.sit.campusevents.models.TicketType;
import com.sit.campusevents.services.EventManager;
import com.sit.campusevents.services.GuestManager;
import com.sit.campusevents.services.TicketTypeManager;
import com.sit.campusevents.utils.ErrorHandler;
import com.sit.campusevents.utils.UiHelper;
import com.sit.campusevents.utils.ValidationUtil;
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
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class GuestController {

    private final long organizerId;
    private final GuestManager guestManager = new GuestManager();
    private final EventManager eventManager = new EventManager();
    private final TicketTypeManager ticketTypeManager = new TicketTypeManager();

    private final ScrollPane root = new ScrollPane();
    private final ComboBox<EventOption> filterEventBox = new ComboBox<>();
    private final ComboBox<String> filterTypeBox = new ComboBox<>();
    private final ComboBox<String> filterInvitationBox = new ComboBox<>();
    private final TextField searchField = new TextField();
    private final TableView<Guest> guestTable = new TableView<>();
    private final Label guestDetailLabel = new Label("Select a guest row to inspect position and ticket details.");

    private final ComboBox<EventOption> formEventBox = new ComboBox<>();
    private final ComboBox<TicketOption> ticketBox = new ComboBox<>();
    private final TextField nameField = new TextField();
    private final TextField emailField = new TextField();
    private final TextField phoneField = new TextField();
    private final TextField orgField = new TextField();
    private final ComboBox<String> positionBox = new ComboBox<>();
    private final ComboBox<GuestType> typeBox = new ComboBox<>();
    private final Label formHeading = UiHelper.sectionHeading("Invite Special Guest");
    private final Label formBanner = UiHelper.createFeedbackBanner();
    private final Button saveBtn = new Button("Add Guest");

    private Guest editingGuest;

    private record EventOption(Long eventId, String label) {
        @Override
        public String toString() {
            return label;
        }
    }

    private record TicketOption(Long ticketTypeId, String label) {
        @Override
        public String toString() {
            return label;
        }
    }

    public GuestController(long organizerId) {
        this.organizerId = organizerId;

        VBox page = new VBox(20);
        page.setPadding(new Insets(30));
        page.setStyle("-fx-background-color: " + UiHelper.BACKGROUND + ";");

        Label heading = new Label("Special Guests");
        heading.setStyle("-fx-font-size: 25px; -fx-font-weight: bold; -fx-text-fill: " + UiHelper.TEXT + ";");
        Label subtitle = new Label("Manage speakers, VIPs, positions, event-specific ticket passes, invitations, and attendance.");
        subtitle.setStyle("-fx-font-size: 13px; -fx-text-fill: " + UiHelper.MUTED + ";");

        page.getChildren().addAll(
                new VBox(6, heading, subtitle),
                buildListCard(),
                buildFormCard()
        );

        root.setContent(page);
        root.setFitToWidth(true);
        root.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        root.setStyle("-fx-background: " + UiHelper.BACKGROUND + "; -fx-background-color: " + UiHelper.BACKGROUND + ";");

        loadEvents();
        refreshGuests();
    }

    public Parent getView() {
        return root;
    }

    private VBox buildListCard() {
        VBox card = UiHelper.createCard();
        card.setPadding(new Insets(20));

        filterEventBox.setPrefWidth(200);
        UiHelper.styleInput(filterEventBox);
        filterEventBox.setOnAction(e -> refreshGuests());

        filterTypeBox.setItems(FXCollections.observableArrayList(
                "ALL", "SPEAKER", "VIP", "SPONSOR", "OFFICIAL", "OTHER"));
        filterTypeBox.setValue("ALL");
        filterTypeBox.setPrefWidth(120);
        UiHelper.styleInput(filterTypeBox);
        filterTypeBox.setOnAction(e -> refreshGuests());

        filterInvitationBox.setItems(FXCollections.observableArrayList(
                "ALL", "INVITED", "CONFIRMED", "DECLINED"));
        filterInvitationBox.setValue("ALL");
        filterInvitationBox.setPrefWidth(125);
        UiHelper.styleInput(filterInvitationBox);
        filterInvitationBox.setOnAction(e -> refreshGuests());

        searchField.setPromptText("Search by name, email, position, or org...");
        UiHelper.styleInput(searchField);
        searchField.setPrefWidth(220);

        Button searchBtn = new Button("Search");
        UiHelper.styleSecondaryButton(searchBtn);
        searchBtn.setOnAction(e -> refreshGuests());

        HBox filterBar = new HBox(10, filterEventBox, filterTypeBox, filterInvitationBox, searchField, searchBtn);
        filterBar.setAlignment(Pos.CENTER_LEFT);

        TableColumn<Guest, String> eventCol = new TableColumn<>("Event");
        eventCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getEventTitle()));
        eventCol.setPrefWidth(150);

        TableColumn<Guest, String> nameCol = new TableColumn<>("Guest Name");
        nameCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getFullName()));
        nameCol.setPrefWidth(135);

        TableColumn<Guest, String> posCol = new TableColumn<>("Position");
        posCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().getPosition() != null && !c.getValue().getPosition().isBlank()
                        ? c.getValue().getPosition() : "-"));
        posCol.setPrefWidth(120);

        TableColumn<Guest, String> typeCol = new TableColumn<>("Type");
        typeCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getGuestType().name()));
        typeCol.setPrefWidth(80);

        TableColumn<Guest, String> orgCol = new TableColumn<>("Organization");
        orgCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().getOrganization() != null ? c.getValue().getOrganization() : ""));
        orgCol.setPrefWidth(125);

        TableColumn<Guest, String> ticketCol = new TableColumn<>("Assigned Ticket");
        ticketCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().getTicketTypeName() != null ? c.getValue().getTicketTypeName() : "None"));
        ticketCol.setPrefWidth(120);

        TableColumn<Guest, String> emailCol = new TableColumn<>("Email");
        emailCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().getEmail() != null ? c.getValue().getEmail() : ""));
        emailCol.setPrefWidth(140);

        TableColumn<Guest, String> invCol = new TableColumn<>("Invitation");
        invCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getInvitationStatus().name()));
        invCol.setPrefWidth(90);

        TableColumn<Guest, String> attCol = new TableColumn<>("Attendance");
        attCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getAttendanceStatus().name()));
        attCol.setPrefWidth(95);

        guestTable.getColumns().addAll(List.of(
                eventCol, nameCol, posCol, typeCol, orgCol, ticketCol, emailCol, invCol, attCol));
        guestTable.setPrefHeight(250);
        guestTable.setPlaceholder(new Label("No guests found."));
        guestTable.getSelectionModel().selectedItemProperty().addListener((obs, o, n) -> showGuestDetails(n));

        guestDetailLabel.setWrapText(true);
        guestDetailLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: " + UiHelper.MUTED
                + "; -fx-background-color: #FAFAFA; -fx-border-color: " + UiHelper.BORDER + "; -fx-padding: 8 10;");

        Button editBtn = new Button("Edit Selected");
        UiHelper.styleSecondaryButton(editBtn);
        editBtn.setOnAction(e -> startEditSelected());

        Button confirmBtn = new Button("Confirm Invite");
        UiHelper.styleSecondaryButton(confirmBtn);
        confirmBtn.setOnAction(e -> changeInvitation(InvitationStatus.CONFIRMED));

        Button declineBtn = new Button("Decline Invite");
        UiHelper.styleSecondaryButton(declineBtn);
        declineBtn.setOnAction(e -> changeInvitation(InvitationStatus.DECLINED));

        Button presentBtn = new Button("Mark Present");
        UiHelper.stylePrimaryButton(presentBtn);
        presentBtn.setOnAction(e -> changeAttendance(GuestAttendanceStatus.PRESENT));

        Button absentBtn = new Button("Mark Absent");
        UiHelper.styleSecondaryButton(absentBtn);
        absentBtn.setOnAction(e -> changeAttendance(GuestAttendanceStatus.ABSENT));

        Button removeBtn = new Button("Remove Guest");
        UiHelper.styleSecondaryButton(removeBtn);
        removeBtn.setOnAction(e -> removeSelectedGuest());

        HBox actionBar = new HBox(10, editBtn, confirmBtn, declineBtn, presentBtn, absentBtn, removeBtn);
        actionBar.setAlignment(Pos.CENTER_LEFT);

        card.getChildren().addAll(
                UiHelper.sectionHeading("Guest Directory"),
                filterBar,
                guestTable,
                guestDetailLabel,
                actionBar);
        return card;
    }

    private VBox buildFormCard() {
        VBox card = UiHelper.createCard();
        card.setPadding(new Insets(20));

        UiHelper.styleInput(formEventBox);
        formEventBox.setPromptText("Select event");
        formEventBox.setOnAction(e -> loadTicketsForSelectedEvent(null));

        UiHelper.styleInput(ticketBox);
        ticketBox.setPromptText("Event ticket type (optional)");

        nameField.setPromptText("Full name (e.g., Dr. Leul Wondimu)");
        UiHelper.styleInput(nameField);

        emailField.setPromptText("Email address");
        UiHelper.styleInput(emailField);

        phoneField.setPromptText("Phone number (optional)");
        UiHelper.styleInput(phoneField);

        orgField.setPromptText("Organization / Institution");
        UiHelper.styleInput(orgField);

        positionBox.setItems(FXCollections.observableArrayList(
                "Guest Speaker", "Professor", "Researcher", "Software Engineer",
                "Entrepreneur", "Investor", "Judge", "Mentor", "VIP Guest", "Industry Representative"));
        positionBox.setEditable(true);
        positionBox.setPromptText("Select or type position");
        UiHelper.styleInput(positionBox);

        typeBox.setItems(FXCollections.observableArrayList(GuestType.values()));
        typeBox.setValue(GuestType.OTHER);
        UiHelper.styleInput(typeBox);

        HBox row1 = new HBox(15,
                UiHelper.createField("Event *", formEventBox),
                UiHelper.createField("Ticket Pass (Event-Specific)", ticketBox),
                UiHelper.createField("Guest Type", typeBox));
        HBox.setHgrow(row1.getChildren().get(0), Priority.ALWAYS);
        HBox.setHgrow(row1.getChildren().get(1), Priority.ALWAYS);
        HBox.setHgrow(row1.getChildren().get(2), Priority.ALWAYS);

        HBox row2 = new HBox(15,
                UiHelper.createField("Guest Name *", nameField),
                UiHelper.createField("Position / Role", positionBox),
                UiHelper.createField("Organization", orgField));
        HBox.setHgrow(row2.getChildren().get(0), Priority.ALWAYS);
        HBox.setHgrow(row2.getChildren().get(1), Priority.ALWAYS);
        HBox.setHgrow(row2.getChildren().get(2), Priority.ALWAYS);

        HBox row3 = new HBox(15,
                UiHelper.createField("Email", emailField),
                UiHelper.createField("Phone", phoneField));
        HBox.setHgrow(row3.getChildren().get(0), Priority.ALWAYS);
        HBox.setHgrow(row3.getChildren().get(1), Priority.ALWAYS);

        UiHelper.stylePrimaryButton(saveBtn);
        saveBtn.setOnAction(e -> handleSave());

        Button resetBtn = new Button("Reset Form");
        UiHelper.styleSecondaryButton(resetBtn);
        resetBtn.setOnAction(e -> resetForm());

        HBox buttons = new HBox(12, saveBtn, resetBtn);
        card.getChildren().addAll(formHeading, formBanner, row1, row2, row3, buttons);
        return card;
    }

    private void showGuestDetails(Guest g) {
        if (g == null) {
            guestDetailLabel.setText("Select a guest row to inspect position and ticket details.");
            return;
        }
        guestDetailLabel.setText(
                "Guest #" + g.getGuestId() + ": " + g.getFullName()
                        + " | Position: " + (g.getPosition() != null && !g.getPosition().isBlank() ? g.getPosition() : "Not set")
                        + " | Organization: " + (g.getOrganization() != null ? g.getOrganization() : "-")
                        + " | Event: " + g.getEventTitle()
                        + " | Assigned Ticket: " + (g.getTicketTypeName() != null ? g.getTicketTypeName() : "None")
                        + " | Contact: " + (g.getEmail() != null ? g.getEmail() : "-")
                        + (g.getPhoneNumber() != null ? " / " + g.getPhoneNumber() : "")
        );
    }

    private void loadEvents() {
        try {
            List<Event> events = organizerId > 0
                    ? eventManager.getOrganizerEvents(organizerId, null, null)
                    : eventManager.getAllEvents();
            List<EventOption> filterOpts = new ArrayList<>();
            filterOpts.add(new EventOption(null, "All Events"));
            List<EventOption> formOpts = new ArrayList<>();
            for (Event ev : events) {
                EventOption opt = new EventOption(ev.getEventId(), ev.getTitle() + " (#" + ev.getEventId() + ")");
                filterOpts.add(opt);
                formOpts.add(opt);
            }
            filterEventBox.setItems(FXCollections.observableArrayList(filterOpts));
            filterEventBox.setValue(filterOpts.get(0));
            formEventBox.setItems(FXCollections.observableArrayList(formOpts));
            if (!formOpts.isEmpty()) {
                formEventBox.setValue(formOpts.get(0));
                loadTicketsForSelectedEvent(null);
            }
        } catch (SQLException | SecurityException ex) {
            UiHelper.showErrorBanner(formBanner, ErrorHandler.toUserMessage(ex, "Loading events"));
        }
    }

    private void loadTicketsForSelectedEvent(Long preferredTicketTypeId) {
        List<TicketOption> opts = new ArrayList<>();
        opts.add(new TicketOption(null, "(No Ticket Assigned)"));
        EventOption selectedEv = formEventBox.getValue();
        if (selectedEv != null && selectedEv.eventId() != null) {
            try {
                List<TicketType> eventTickets = ticketTypeManager.getTicketTypesForEvent(selectedEv.eventId());
                for (TicketType tt : eventTickets) {
                    opts.add(new TicketOption(tt.getTicketTypeId(),
                            tt.getTicketName() + " (" + tt.getPrice().toPlainString() + " ETB)"));
                }
            } catch (SQLException ex) {
                UiHelper.showErrorBanner(formBanner, ErrorHandler.toUserMessage(ex, "Loading event tickets"));
            }
        }
        ticketBox.setItems(FXCollections.observableArrayList(opts));
        if (preferredTicketTypeId != null) {
            TicketOption matched = opts.stream()
                    .filter(o -> o.ticketTypeId() != null && o.ticketTypeId().equals(preferredTicketTypeId))
                    .findFirst()
                    .orElse(opts.get(0));
            ticketBox.setValue(matched);
        } else {
            ticketBox.setValue(opts.get(0));
        }
    }

    private void refreshGuests() {
        try {
            EventOption filterEv = filterEventBox.getValue();
            Long eventId = filterEv == null ? null : filterEv.eventId();
            String typeStr = filterTypeBox.getValue();
            GuestType typeFilter = (typeStr == null || "ALL".equals(typeStr))
                    ? null : GuestType.valueOf(typeStr);
            String invStr = filterInvitationBox.getValue();
            InvitationStatus invFilter = (invStr == null || "ALL".equals(invStr))
                    ? null : InvitationStatus.valueOf(invStr);
            guestTable.setItems(FXCollections.observableArrayList(
                    guestManager.searchGuests(eventId, searchField.getText(), typeFilter, invFilter)));
        } catch (SQLException | SecurityException ex) {
            UiHelper.showErrorBanner(formBanner, ErrorHandler.toUserMessage(ex, "Loading guests"));
        }
    }

    private void removeSelectedGuest() {
        Guest selected = guestTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiHelper.showAlert(Alert.AlertType.WARNING, "Special Guests", "Select a guest to remove.");
            return;
        }
        if (!UiHelper.confirmAction("Remove Guest", "Remove guest '" + selected.getFullName() + "'?")) {
            return;
        }
        try {
            if (guestManager.deleteGuest(selected.getGuestId())) {
                refreshGuests();
                UiHelper.showSuccessBanner(formBanner, "Guest removed successfully.");
            }
        } catch (SQLException | IllegalArgumentException | IllegalStateException | SecurityException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "Special Guests",
                    ErrorHandler.toUserMessage(ex, "Removing guest"));
        }
    }

    private void startEditSelected() {
        Guest selected = guestTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiHelper.showAlert(Alert.AlertType.WARNING, "Special Guests", "Select a guest to edit.");
            return;
        }
        UiHelper.clearBanner(formBanner);
        editingGuest = selected;
        formHeading.setText("Edit Guest #" + selected.getGuestId());
        saveBtn.setText("Save Changes");
        nameField.setText(selected.getFullName());
        emailField.setText(selected.getEmail() != null ? selected.getEmail() : "");
        phoneField.setText(selected.getPhoneNumber() != null ? selected.getPhoneNumber() : "");
        orgField.setText(selected.getOrganization() != null ? selected.getOrganization() : "");
        positionBox.setValue(selected.getPosition());
        positionBox.getEditor().setText(selected.getPosition() != null ? selected.getPosition() : "");
        typeBox.setValue(selected.getGuestType());
        formEventBox.getItems().stream()
                .filter(o -> o.eventId() != null && o.eventId() == selected.getEventId())
                .findFirst()
                .ifPresent(evOpt -> {
                    formEventBox.setValue(evOpt);
                    loadTicketsForSelectedEvent(selected.getTicketTypeId());
                });
    }

    private void changeInvitation(InvitationStatus status) {
        Guest selected = guestTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiHelper.showAlert(Alert.AlertType.WARNING, "Special Guests", "Select a guest first.");
            return;
        }
        try {
            guestManager.updateInvitationStatus(selected.getGuestId(), status);
            refreshGuests();
        } catch (SQLException | IllegalStateException | IllegalArgumentException | SecurityException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "Special Guests",
                    ErrorHandler.toUserMessage(ex, "Updating invitation"));
        }
    }

    private void changeAttendance(GuestAttendanceStatus status) {
        Guest selected = guestTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiHelper.showAlert(Alert.AlertType.WARNING, "Special Guests", "Select a guest first.");
            return;
        }
        try {
            guestManager.markGuestAttendance(selected.getGuestId(), status);
            refreshGuests();
        } catch (SQLException | IllegalStateException | IllegalArgumentException | SecurityException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "Special Guests",
                    ErrorHandler.toUserMessage(ex, "Updating guest attendance"));
        }
    }

    private void handleSave() {
        UiHelper.clearBanner(formBanner);
        EventOption selectedEv = formEventBox.getValue();
        if (selectedEv == null || selectedEv.eventId() == null) {
            UiHelper.showErrorBanner(formBanner, "Please select an event.");
            return;
        }
        try {
            String cleanName = ValidationUtil.validateGuestName(nameField.getText(), "Guest full name");
            String cleanEmail = ValidationUtil.validateEmail(emailField.getText(), "Guest email", false);
            String cleanPhone = ValidationUtil.validateAndNormalizePhone(phoneField.getText(), "Phone number", false);
            String cleanOrg = ValidationUtil.trimMax(orgField.getText(), 150, "Organization");
            String rawPos = positionBox.getEditor().getText() != null && !positionBox.getEditor().getText().isBlank()
                    ? positionBox.getEditor().getText()
                    : positionBox.getValue();
            String cleanPos = ValidationUtil.trimMax(rawPos, 100, "Guest position");
            TicketOption selectedTicket = ticketBox.getValue();
            Long ticketId = selectedTicket == null ? null : selectedTicket.ticketTypeId();

            if (editingGuest == null) {
                guestManager.addGuest(
                        selectedEv.eventId(),
                        cleanName,
                        cleanEmail,
                        cleanPhone,
                        cleanOrg,
                        cleanPos,
                        typeBox.getValue(),
                        ticketId
                );
                resetForm();
                refreshGuests();
                UiHelper.showSuccessBanner(formBanner, "Guest added successfully.");
                UiHelper.showAlert(Alert.AlertType.INFORMATION, "Special Guests", "Guest added successfully.");
            } else {
                guestManager.updateGuest(
                        editingGuest.getGuestId(),
                        selectedEv.eventId(),
                        cleanName,
                        cleanEmail,
                        cleanPhone,
                        cleanOrg,
                        cleanPos,
                        typeBox.getValue(),
                        ticketId,
                        editingGuest.getInvitationStatus(),
                        editingGuest.getAttendanceStatus()
                );
                resetForm();
                refreshGuests();
                UiHelper.showSuccessBanner(formBanner, "Guest updated successfully.");
                UiHelper.showAlert(Alert.AlertType.INFORMATION, "Special Guests", "Guest updated successfully.");
            }
        } catch (SQLException | IllegalArgumentException | IllegalStateException | SecurityException ex) {
            UiHelper.showErrorBanner(formBanner, ErrorHandler.toUserMessage(ex, "Saving guest"));
        }
    }

    private void resetForm() {
        editingGuest = null;
        UiHelper.clearBanner(formBanner);
        formHeading.setText("Invite Special Guest");
        saveBtn.setText("Add Guest");
        nameField.clear();
        emailField.clear();
        phoneField.clear();
        orgField.clear();
        positionBox.setValue(null);
        positionBox.getEditor().clear();
        typeBox.setValue(GuestType.OTHER);
        loadTicketsForSelectedEvent(null);
    }
}
