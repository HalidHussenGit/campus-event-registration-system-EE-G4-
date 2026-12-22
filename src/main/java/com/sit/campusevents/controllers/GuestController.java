package com.sit.campusevents.controllers;

import com.sit.campusevents.models.Event;
import com.sit.campusevents.models.Guest;
import com.sit.campusevents.models.Guest.GuestAttendanceStatus;
import com.sit.campusevents.models.Guest.GuestType;
import com.sit.campusevents.models.Guest.InvitationStatus;
import com.sit.campusevents.services.EventManager;
import com.sit.campusevents.services.GuestManager;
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
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class GuestController {

    private final long organizerId;
    private final GuestManager guestManager = new GuestManager();
    private final EventManager eventManager = new EventManager();

    private final ScrollPane root = new ScrollPane();
    private final ComboBox<EventOption> filterEventBox = new ComboBox<>();
    private final ComboBox<String> filterTypeBox = new ComboBox<>();
    private final ComboBox<String> filterInvitationBox = new ComboBox<>();
    private final TextField searchField = new TextField();
    private final TableView<Guest> guestTable = new TableView<>();

    private final ComboBox<EventOption> formEventBox = new ComboBox<>();
    private final TextField nameField = new TextField();
    private final TextField emailField = new TextField();
    private final TextField phoneField = new TextField();
    private final TextField orgField = new TextField();
    private final ComboBox<GuestType> typeBox = new ComboBox<>();
    private final Label formHeading = UiHelper.sectionHeading("Invite Special Guest");
    private final Button saveBtn = new Button("Add Guest");

    private Guest editingGuest;

    private record EventOption(Long eventId, String label) {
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
        Label subtitle = new Label("Manage speakers, VIPs, sponsors, officials, invitations, and guest attendance.");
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

        searchField.setPromptText("Search by name, email, or organization...");
        UiHelper.styleInput(searchField);
        searchField.setPrefWidth(210);

        Button searchBtn = new Button("Search");
        UiHelper.styleSecondaryButton(searchBtn);
        searchBtn.setOnAction(e -> refreshGuests());

        HBox filterBar = new HBox(10, filterEventBox, filterTypeBox, filterInvitationBox, searchField, searchBtn);
        filterBar.setAlignment(Pos.CENTER_LEFT);

        TableColumn<Guest, String> eventCol = new TableColumn<>("Event");
        eventCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getEventTitle()));
        eventCol.setPrefWidth(160);

        TableColumn<Guest, String> nameCol = new TableColumn<>("Guest Name");
        nameCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getFullName()));
        nameCol.setPrefWidth(150);

        TableColumn<Guest, String> typeCol = new TableColumn<>("Type");
        typeCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getGuestType().name()));
        typeCol.setPrefWidth(95);

        TableColumn<Guest, String> orgCol = new TableColumn<>("Organization");
        orgCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().getOrganization() != null ? c.getValue().getOrganization() : ""));
        orgCol.setPrefWidth(140);

        TableColumn<Guest, String> emailCol = new TableColumn<>("Email");
        emailCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().getEmail() != null ? c.getValue().getEmail() : ""));
        emailCol.setPrefWidth(160);

        TableColumn<Guest, String> invCol = new TableColumn<>("Invitation");
        invCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getInvitationStatus().name()));
        invCol.setPrefWidth(100);

        TableColumn<Guest, String> attCol = new TableColumn<>("Attendance");
        attCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getAttendanceStatus().name()));
        attCol.setPrefWidth(105);

        guestTable.getColumns().addAll(List.of(eventCol, nameCol, typeCol, orgCol, emailCol, invCol, attCol));
        guestTable.setPrefHeight(260);
        guestTable.setPlaceholder(new Label("No guests found."));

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

        card.getChildren().addAll(UiHelper.sectionHeading("Guest Directory"), filterBar, guestTable, actionBar);
        return card;
    }

    private VBox buildFormCard() {
        VBox card = UiHelper.createCard();
        card.setPadding(new Insets(20));

        UiHelper.styleInput(formEventBox);
        formEventBox.setPromptText("Select event");

        nameField.setPromptText("Full name");
        UiHelper.styleInput(nameField);

        emailField.setPromptText("Email address");
        UiHelper.styleInput(emailField);

        phoneField.setPromptText("Phone number");
        UiHelper.styleInput(phoneField);

        orgField.setPromptText("Organization / Institution");
        UiHelper.styleInput(orgField);

        typeBox.setItems(FXCollections.observableArrayList(GuestType.values()));
        typeBox.setValue(GuestType.OTHER);
        UiHelper.styleInput(typeBox);

        HBox row1 = new HBox(15,
                UiHelper.createField("Event", formEventBox),
                UiHelper.createField("Full Name", nameField),
                UiHelper.createField("Guest Type", typeBox));
        HBox.setHgrow(row1.getChildren().get(0), Priority.ALWAYS);
        HBox.setHgrow(row1.getChildren().get(1), Priority.ALWAYS);
        HBox.setHgrow(row1.getChildren().get(2), Priority.ALWAYS);

        HBox row2 = new HBox(15,
                UiHelper.createField("Email", emailField),
                UiHelper.createField("Phone", phoneField),
                UiHelper.createField("Organization", orgField));
        HBox.setHgrow(row2.getChildren().get(0), Priority.ALWAYS);
        HBox.setHgrow(row2.getChildren().get(1), Priority.ALWAYS);
        HBox.setHgrow(row2.getChildren().get(2), Priority.ALWAYS);

        UiHelper.stylePrimaryButton(saveBtn);
        saveBtn.setOnAction(e -> handleSave());

        Button resetBtn = new Button("Reset Form");
        UiHelper.styleSecondaryButton(resetBtn);
        resetBtn.setOnAction(e -> resetForm());

        HBox buttons = new HBox(12, saveBtn, resetBtn);
        card.getChildren().addAll(formHeading, row1, row2, buttons);
        return card;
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
            }
        } catch (SQLException | SecurityException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "Special Guests", ex.getMessage());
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
            UiHelper.showAlert(Alert.AlertType.ERROR, "Special Guests", ex.getMessage());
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
                UiHelper.showAlert(Alert.AlertType.INFORMATION, "Special Guests", "Guest removed.");
            }
        } catch (SQLException | IllegalArgumentException | IllegalStateException | SecurityException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "Special Guests", ex.getMessage());
        }
    }

    private void startEditSelected() {
        Guest selected = guestTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiHelper.showAlert(Alert.AlertType.WARNING, "Special Guests", "Select a guest to edit.");
            return;
        }
        editingGuest = selected;
        formHeading.setText("Edit Guest #" + selected.getGuestId());
        saveBtn.setText("Save Changes");
        nameField.setText(selected.getFullName());
        emailField.setText(selected.getEmail() != null ? selected.getEmail() : "");
        phoneField.setText(selected.getPhoneNumber() != null ? selected.getPhoneNumber() : "");
        orgField.setText(selected.getOrganization() != null ? selected.getOrganization() : "");
        typeBox.setValue(selected.getGuestType());
        formEventBox.getItems().stream()
                .filter(o -> o.eventId() != null && o.eventId() == selected.getEventId())
                .findFirst()
                .ifPresent(formEventBox::setValue);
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
            UiHelper.showAlert(Alert.AlertType.ERROR, "Special Guests", ex.getMessage());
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
            UiHelper.showAlert(Alert.AlertType.ERROR, "Special Guests", ex.getMessage());
        }
    }

    private void handleSave() {
        EventOption selectedEv = formEventBox.getValue();
        if (selectedEv == null || selectedEv.eventId() == null) {
            UiHelper.showAlert(Alert.AlertType.WARNING, "Special Guests", "Please select an event.");
            return;
        }
        try {
            if (editingGuest == null) {
                guestManager.addGuest(
                        selectedEv.eventId(),
                        nameField.getText(),
                        emailField.getText(),
                        phoneField.getText(),
                        orgField.getText(),
                        typeBox.getValue()
                );
                UiHelper.showAlert(Alert.AlertType.INFORMATION, "Special Guests", "Guest invited successfully.");
            } else {
                guestManager.updateGuest(
                        editingGuest.getGuestId(),
                        selectedEv.eventId(),
                        nameField.getText(),
                        emailField.getText(),
                        phoneField.getText(),
                        orgField.getText(),
                        typeBox.getValue(),
                        editingGuest.getInvitationStatus(),
                        editingGuest.getAttendanceStatus()
                );
                UiHelper.showAlert(Alert.AlertType.INFORMATION, "Special Guests", "Guest updated successfully.");
            }
            resetForm();
            refreshGuests();
        } catch (SQLException | IllegalArgumentException | IllegalStateException | SecurityException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "Special Guests", ex.getMessage());
        }
    }

    private void resetForm() {
        editingGuest = null;
        formHeading.setText("Invite Special Guest");
        saveBtn.setText("Add Guest");
        nameField.clear();
        emailField.clear();
        phoneField.clear();
        orgField.clear();
        typeBox.setValue(GuestType.OTHER);
    }
}
