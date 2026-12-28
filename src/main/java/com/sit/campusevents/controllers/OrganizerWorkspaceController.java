package com.sit.campusevents.controllers;

import com.sit.campusevents.dao.AttendanceDAO.AttendeeAttendanceRow;
import com.sit.campusevents.dao.RegistrationDAO.CancelResult;
import com.sit.campusevents.dao.RegistrationDAO.RegistrationDetail;
import com.sit.campusevents.dao.ReportDAO.EventRegistrationReportRow;
import com.sit.campusevents.dao.ReportDAO.TicketUtilizationRow;
import com.sit.campusevents.models.AttendanceStatus;
import com.sit.campusevents.models.CampusLocation;
import com.sit.campusevents.models.Event;
import com.sit.campusevents.models.EventStatus;
import com.sit.campusevents.models.Guest;
import com.sit.campusevents.models.Guest.GuestAttendanceStatus;
import com.sit.campusevents.models.Guest.GuestType;
import com.sit.campusevents.models.Guest.InvitationStatus;
import com.sit.campusevents.models.RegistrationStatus;
import com.sit.campusevents.models.TicketType;
import com.sit.campusevents.services.AttendanceManager;
import com.sit.campusevents.services.EventManager;
import com.sit.campusevents.services.GuestManager;
import com.sit.campusevents.services.LocationManager;
import com.sit.campusevents.services.RegistrationManager;
import com.sit.campusevents.services.ReportManager;
import com.sit.campusevents.services.TicketTypeManager;
import com.sit.campusevents.services.WaitingListManager;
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
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * Event-scoped workspace allowing an assigned organizer to manage only a single authorized event.
 */
public class OrganizerWorkspaceController {

    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    private final long eventId;
    private final Runnable onBack;

    private final EventManager eventManager = new EventManager();
    private final LocationManager locationManager = new LocationManager();
    private final TicketTypeManager ticketTypeManager = new TicketTypeManager();
    private final RegistrationManager registrationManager = new RegistrationManager();
    private final WaitingListManager waitingListManager = new WaitingListManager();
    private final GuestManager guestManager = new GuestManager();
    private final AttendanceManager attendanceManager = new AttendanceManager();
    private final ReportManager reportManager = new ReportManager();

    private final ScrollPane root = new ScrollPane();
    private final VBox bodyContainer = new VBox(18);
    private final Label titleLabel = new Label("Manage Event");
    private final Label statusLabel = new Label();
    private Event currentEvent;

    public OrganizerWorkspaceController(long eventId, Runnable onBack) {
        this.eventId = eventId;
        this.onBack = onBack;

        VBox page = new VBox(18);
        page.setPadding(new Insets(30));
        page.setStyle("-fx-background-color: " + UiHelper.BACKGROUND + ";");

        Button backBtn = new Button("<- Back to My Organized Events");
        UiHelper.styleSecondaryButton(backBtn);
        backBtn.setOnAction(e -> {
            if (onBack != null) {
                onBack.run();
            }
        });

        titleLabel.setStyle("-fx-font-size: 24px; -fx-font-weight: bold; -fx-text-fill: " + UiHelper.TEXT + ";");
        statusLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: " + UiHelper.MUTED + ";");

        HBox headerRow = new HBox(12, new VBox(4, titleLabel, statusLabel), new Region(), backBtn);
        HBox.setHgrow(headerRow.getChildren().get(1), Priority.ALWAYS);
        headerRow.setAlignment(Pos.CENTER_LEFT);

        HBox sectionTabs = buildSectionTabs();

        page.getChildren().addAll(headerRow, sectionTabs, bodyContainer);

        root.setContent(page);
        root.setFitToWidth(true);
        root.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        root.setStyle("-fx-background: " + UiHelper.BACKGROUND + "; -fx-background-color: " + UiHelper.BACKGROUND + ";");

        loadEventAndShowDetails();
    }

    public Parent getView() {
        return root;
    }

    private HBox buildSectionTabs() {
        Button detailsTab = new Button("Details & Announce");
        Button ticketsTab = new Button("Tickets");
        Button regTab = new Button("Registrations");
        Button guestTab = new Button("Guests");
        Button attTab = new Button("Attendance");
        Button repTab = new Button("Event Report");

        List<Button> tabs = List.of(detailsTab, ticketsTab, regTab, guestTab, attTab, repTab);
        for (Button b : tabs) {
            UiHelper.styleSecondaryButton(b);
        }
        UiHelper.stylePrimaryButton(detailsTab);

        detailsTab.setOnAction(e -> { activateTab(tabs, detailsTab); showDetailsSection(); });
        ticketsTab.setOnAction(e -> { activateTab(tabs, ticketsTab); showTicketsSection(); });
        regTab.setOnAction(e -> { activateTab(tabs, regTab); showRegistrationsSection(); });
        guestTab.setOnAction(e -> { activateTab(tabs, guestTab); showGuestsSection(); });
        attTab.setOnAction(e -> { activateTab(tabs, attTab); showAttendanceSection(); });
        repTab.setOnAction(e -> { activateTab(tabs, repTab); showReportSection(); });

        return new HBox(8, detailsTab, ticketsTab, regTab, guestTab, attTab, repTab);
    }

    private void activateTab(List<Button> all, Button active) {
        for (Button b : all) {
            UiHelper.styleSecondaryButton(b);
        }
        UiHelper.stylePrimaryButton(active);
    }

    private void loadEventAndShowDetails() {
        try {
            currentEvent = eventManager.getEventByIdForOrganizer(eventId);
            if (currentEvent == null) {
                UiHelper.showAlert(Alert.AlertType.ERROR, "Event Not Found", "Unable to load event #" + eventId);
                return;
            }
            titleLabel.setText(currentEvent.getTitle() + " (#" + currentEvent.getEventId() + ")");
            statusLabel.setText("Status: " + UiHelper.formatEventStatus(currentEvent.getEventStatus())
                    + " | Venue: " + (currentEvent.getVenueSummary() != null ? currentEvent.getVenueSummary() : "-"));
            showDetailsSection();
        } catch (SQLException | SecurityException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "Organizer Workspace", ex.getMessage());
        }
    }

    private void showDetailsSection() {
        if (currentEvent == null) {
            return;
        }
        VBox card = UiHelper.createCard();
        card.setPadding(new Insets(20));

        TextField titleField = new TextField(currentEvent.getTitle());
        UiHelper.styleInput(titleField);

        ComboBox<String> categoryBox = new ComboBox<>(FXCollections.observableArrayList(
                "Academic", "Technology", "Workshop", "Seminar", "Conference", "Cultural", "Sports", "Other"));
        categoryBox.setValue(currentEvent.getCategory());
        UiHelper.styleInput(categoryBox);

        TextArea descArea = new TextArea(currentEvent.getDescription() != null ? currentEvent.getDescription() : "");
        descArea.setPrefRowCount(3);
        descArea.setWrapText(true);
        UiHelper.styleInput(descArea);

        TextField capField = new TextField(String.valueOf(currentEvent.getCapacity()));
        UiHelper.styleInput(capField);

        DatePicker startDate = new DatePicker(currentEvent.getStartDateTime().toLocalDate());
        TextField startTime = new TextField(currentEvent.getStartDateTime().toLocalTime().format(TIME_FMT));
        DatePicker endDate = new DatePicker(currentEvent.getEndDateTime().toLocalDate());
        TextField endTime = new TextField(currentEvent.getEndDateTime().toLocalTime().format(TIME_FMT));
        DatePicker deadDate = new DatePicker(currentEvent.getRegistrationDeadline().toLocalDate());
        TextField deadTime = new TextField(currentEvent.getRegistrationDeadline().toLocalTime().format(TIME_FMT));
        for (var c : List.of(startDate, startTime, endDate, endTime, deadDate, deadTime)) {
            UiHelper.styleInput(c);
        }

        ListView<CampusLocation> locList = new ListView<>();
        locList.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        locList.setPrefHeight(160);
        try {
            List<CampusLocation> active = locationManager.getActiveLocations();
            locList.setItems(FXCollections.observableArrayList(active));
            for (int i = 0; i < active.size(); i++) {
                if (currentEvent.getLocationIds().contains(active.get(i).getLocationId())) {
                    locList.getSelectionModel().select(i);
                }
            }
        } catch (SQLException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "Venues", ex.getMessage());
        }

        Button saveBtn = new Button("Save Changes");
        UiHelper.styleSecondaryButton(saveBtn);
        saveBtn.setOnAction(e -> {
            try {
                if (startDate.getValue() == null || endDate.getValue() == null || deadDate.getValue() == null) {
                    throw new IllegalArgumentException("Start, end, and registration deadline dates are required.");
                }
                String title = ValidationUtil.requireText(titleField.getText(), "Event title", 150);
                String cat = ValidationUtil.requireText(categoryBox.getValue(), "Category", 80);
                String desc = ValidationUtil.trimMax(descArea.getText(), 5000, "Description");
                int cap = ValidationUtil.parsePositiveInt(capField.getText(), "Capacity", 100000);
                LocalDateTime s = LocalDateTime.of(startDate.getValue(), ValidationUtil.parseTime(startTime.getText(), "Start time"));
                LocalDateTime en = LocalDateTime.of(endDate.getValue(), ValidationUtil.parseTime(endTime.getText(), "End time"));
                LocalDateTime dl = LocalDateTime.of(deadDate.getValue(), ValidationUtil.parseTime(deadTime.getText(), "Deadline time"));
                List<Long> selectedLocIds = locList.getSelectionModel().getSelectedItems().stream()
                        .map(CampusLocation::getLocationId).toList();

                currentEvent.setTitle(title);
                currentEvent.setCategory(cat);
                currentEvent.setDescription(desc);
                currentEvent.setCapacity(cap);
                currentEvent.setStartDateTime(s);
                currentEvent.setEndDateTime(en);
                currentEvent.setRegistrationDeadline(dl);
                currentEvent.setLocationIds(selectedLocIds);
                eventManager.updateEvent(currentEvent);
                UiHelper.showAlert(Alert.AlertType.INFORMATION, "Event Updated", "Event saved successfully.");
                loadEventAndShowDetails();
            } catch (SQLException | IllegalArgumentException | IllegalStateException | SecurityException ex) {
                UiHelper.showAlert(Alert.AlertType.ERROR, "Save Failed",
                        ErrorHandler.toUserMessage(ex, "Saving event"));
            }
        });

        Button publishBtn = new Button("Announce Event");
        UiHelper.stylePrimaryButton(publishBtn);
        publishBtn.setOnAction(e -> changeStatus(EventStatus.PUBLISHED));

        Button completeBtn = new Button("Mark Completed");
        UiHelper.styleSecondaryButton(completeBtn);
        completeBtn.setOnAction(e -> changeStatus(EventStatus.COMPLETED));

        Button cancelBtn = new Button("Cancel Event");
        UiHelper.styleSecondaryButton(cancelBtn);
        cancelBtn.setOnAction(e -> {
            if (UiHelper.confirmAction("Cancel Event", "Cancel '" + currentEvent.getTitle() + "'?")) {
                changeStatus(EventStatus.CANCELLED);
            }
        });

        HBox row1 = new HBox(12,
                UiHelper.createField("Title", titleField),
                UiHelper.createField("Category", categoryBox),
                UiHelper.createField("Capacity", capField));
        HBox row2 = new HBox(12,
                UiHelper.createField("Start Date", startDate),
                UiHelper.createField("Start Time", startTime),
                UiHelper.createField("End Date", endDate),
                UiHelper.createField("End Time", endTime));
        HBox row3 = new HBox(12,
                UiHelper.createField("Registration Deadline", deadDate),
                UiHelper.createField("Deadline Time", deadTime));
        HBox actions = new HBox(10, saveBtn, publishBtn, completeBtn, cancelBtn);

        card.getChildren().addAll(
                UiHelper.sectionHeading("Event Details, Schedule & Announcement"),
                row1,
                UiHelper.createField("Description", descArea),
                row2,
                row3,
                UiHelper.createField("Venues", locList),
                actions
        );
        bodyContainer.getChildren().setAll(card);
    }

    private void changeStatus(EventStatus target) {
        try {
            eventManager.changeEventStatus(eventId, target);
            String statusMsg = target == EventStatus.PUBLISHED
                    ? "Event Announced Successfully."
                    : "Event is now " + UiHelper.formatEventStatus(target) + ".";
            UiHelper.showAlert(Alert.AlertType.INFORMATION, "Status Updated", statusMsg);
            loadEventAndShowDetails();
        } catch (SQLException | IllegalArgumentException | IllegalStateException | SecurityException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "Status Update Failed", ex.getMessage());
        }
    }

    private void showTicketsSection() {
        VBox card = UiHelper.createCard();
        card.setPadding(new Insets(20));

        TableView<TicketType> ticketTable = new TableView<>();
        TableColumn<TicketType, String> nameCol = new TableColumn<>("Name");
        nameCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getTicketName()));
        nameCol.setPrefWidth(160);
        TableColumn<TicketType, String> priceCol = new TableColumn<>("Price");
        priceCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getPrice().toPlainString() + " ETB"));
        priceCol.setPrefWidth(100);
        TableColumn<TicketType, String> capCol = new TableColumn<>("Capacity");
        capCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().getTicketCapacity())));
        capCol.setPrefWidth(90);
        TableColumn<TicketType, String> remCol = new TableColumn<>("Remaining");
        remCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().getRemainingCapacity())));
        remCol.setPrefWidth(90);
        ticketTable.getColumns().addAll(List.of(nameCol, priceCol, capCol, remCol));
        ticketTable.setPrefHeight(200);

        Runnable reload = () -> {
            try {
                ticketTable.setItems(FXCollections.observableArrayList(
                        ticketTypeManager.getTicketTypesForEvent(eventId)));
            } catch (SQLException ex) {
                UiHelper.showAlert(Alert.AlertType.ERROR, "Tickets", ex.getMessage());
            }
        };
        reload.run();

        TextField nameField = new TextField();
        nameField.setPromptText("Ticket name");
        UiHelper.styleInput(nameField);
        TextField descField = new TextField();
        descField.setPromptText("Description");
        UiHelper.styleInput(descField);
        TextField priceField = new TextField();
        priceField.setPromptText("0.00");
        UiHelper.styleInput(priceField);
        TextField capField = new TextField();
        capField.setPromptText("Capacity");
        UiHelper.styleInput(capField);

        Button addBtn = new Button("Add Ticket Type");
        UiHelper.stylePrimaryButton(addBtn);
        addBtn.setOnAction(e -> {
            try {
                String tName = ValidationUtil.requireText(nameField.getText(), "Ticket name", 50);
                String tDesc = ValidationUtil.trimMax(descField.getText(), 255, "Ticket description");
                BigDecimal tPrice = ValidationUtil.parseNonNegativeMoney(priceField.getText(), "Ticket price");
                int tCap = ValidationUtil.parsePositiveInt(capField.getText(), "Ticket capacity", 100000);
                TicketType t = new TicketType(eventId, tName, tDesc, tPrice, tCap);
                ticketTypeManager.createTicketType(t);
                nameField.clear();
                descField.clear();
                priceField.clear();
                capField.clear();
                reload.run();
                UiHelper.showAlert(Alert.AlertType.INFORMATION, "Tickets", "Ticket type added.");
            } catch (SQLException | IllegalArgumentException | IllegalStateException | SecurityException ex) {
                UiHelper.showAlert(Alert.AlertType.ERROR, "Tickets",
                        ErrorHandler.toUserMessage(ex, "Adding ticket type"));
            }
        });

        Button delBtn = new Button("Delete Selected Ticket");
        UiHelper.styleSecondaryButton(delBtn);
        delBtn.setOnAction(e -> {
            TicketType sel = ticketTable.getSelectionModel().getSelectedItem();
            if (sel == null) {
                return;
            }
            try {
                ticketTypeManager.deleteTicketType(sel.getTicketTypeId(), eventId);
                reload.run();
            } catch (SQLException | IllegalStateException | SecurityException ex) {
                UiHelper.showAlert(Alert.AlertType.ERROR, "Tickets", ex.getMessage());
            }
        });

        HBox row = new HBox(10,
                UiHelper.createField("Name", nameField),
                UiHelper.createField("Description", descField),
                UiHelper.createField("Price", priceField),
                UiHelper.createField("Capacity", capField));
        card.getChildren().addAll(UiHelper.sectionHeading("Ticket Types"), ticketTable, row, new HBox(10, addBtn, delBtn));
        bodyContainer.getChildren().setAll(card);
    }

    private void showRegistrationsSection() {
        VBox card = UiHelper.createCard();
        card.setPadding(new Insets(20));

        TextField search = new TextField();
        search.setPromptText("Search attendee or booking ref...");
        UiHelper.styleInput(search);

        TableView<RegistrationDetail> table = new TableView<>();
        TableColumn<RegistrationDetail, String> refCol = new TableColumn<>("Ref");
        refCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().bookingReference()));
        refCol.setPrefWidth(135);
        TableColumn<RegistrationDetail, String> nameCol = new TableColumn<>("Attendee");
        nameCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().attendeeName()));
        nameCol.setPrefWidth(160);
        TableColumn<RegistrationDetail, String> emailCol = new TableColumn<>("Email");
        emailCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().attendeeEmail()));
        emailCol.setPrefWidth(175);
        TableColumn<RegistrationDetail, String> tickCol = new TableColumn<>("Ticket");
        tickCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().ticketName()));
        tickCol.setPrefWidth(110);
        TableColumn<RegistrationDetail, String> stCol = new TableColumn<>("Status");
        stCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().status().name()));
        stCol.setPrefWidth(100);
        table.getColumns().addAll(List.of(refCol, nameCol, emailCol, tickCol, stCol));
        table.setPrefHeight(280);

        Runnable reload = () -> {
            try {
                table.setItems(FXCollections.observableArrayList(
                        registrationManager.searchRegistrationsForOrganizer(eventId, null, search.getText())));
            } catch (SQLException | SecurityException ex) {
                UiHelper.showAlert(Alert.AlertType.ERROR, "Registrations", ex.getMessage());
            }
        };
        reload.run();

        Button searchBtn = new Button("Search");
        UiHelper.styleSecondaryButton(searchBtn);
        searchBtn.setOnAction(e -> reload.run());

        Button promoteBtn = new Button("Promote Waitlisted");
        UiHelper.styleSecondaryButton(promoteBtn);
        promoteBtn.setOnAction(e -> {
            try {
                int count = waitingListManager.promoteAllEligibleWaitlisted(eventId);
                reload.run();
                UiHelper.showAlert(Alert.AlertType.INFORMATION, "Waitlist", "Promoted " + count + " registration(s).");
            } catch (SQLException | SecurityException ex) {
                UiHelper.showAlert(Alert.AlertType.ERROR, "Waitlist", ex.getMessage());
            }
        });

        Button cancelBtn = new Button("Cancel Registration");
        UiHelper.stylePrimaryButton(cancelBtn);
        cancelBtn.setOnAction(e -> {
            RegistrationDetail sel = table.getSelectionModel().getSelectedItem();
            if (sel == null || !UiHelper.confirmAction("Cancel Registration",
                    "Cancel " + sel.bookingReference() + "?")) {
                return;
            }
            try {
                CancelResult res = waitingListManager.cancelAndGetPromotion(sel.registrationId());
                reload.run();
                if (res.promotedRegistrationId() != null) {
                    UiHelper.showAlert(Alert.AlertType.INFORMATION, "Promoted",
                            "Waitlisted #" + res.promotedRegistrationId() + " promoted to CONFIRMED.");
                }
            } catch (SQLException | SecurityException ex) {
                UiHelper.showAlert(Alert.AlertType.ERROR, "Cancel", ex.getMessage());
            }
        });

        card.getChildren().addAll(
                UiHelper.sectionHeading("Event Registrations & Participants"),
                new HBox(10, search, searchBtn, promoteBtn, cancelBtn),
                table
        );
        bodyContainer.getChildren().setAll(card);
    }

    private void showGuestsSection() {
        VBox card = UiHelper.createCard();
        card.setPadding(new Insets(20));

        TableView<Guest> table = new TableView<>();
        TableColumn<Guest, String> nCol = new TableColumn<>("Name");
        nCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getFullName()));
        nCol.setPrefWidth(140);
        TableColumn<Guest, String> posCol = new TableColumn<>("Position");
        posCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().getPosition() != null && !c.getValue().getPosition().isBlank()
                        ? c.getValue().getPosition() : "-"));
        posCol.setPrefWidth(120);
        TableColumn<Guest, String> tickCol = new TableColumn<>("Ticket Pass");
        tickCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().getTicketTypeName() != null ? c.getValue().getTicketTypeName() : "None"));
        tickCol.setPrefWidth(115);
        TableColumn<Guest, String> tCol = new TableColumn<>("Type");
        tCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getGuestType().name()));
        tCol.setPrefWidth(85);
        TableColumn<Guest, String> iCol = new TableColumn<>("Invitation");
        iCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getInvitationStatus().name()));
        iCol.setPrefWidth(95);
        TableColumn<Guest, String> aCol = new TableColumn<>("Attendance");
        aCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getAttendanceStatus().name()));
        aCol.setPrefWidth(95);
        table.getColumns().addAll(List.of(nCol, posCol, tickCol, tCol, iCol, aCol));
        table.setPrefHeight(220);

        Runnable reload = () -> {
            try {
                table.setItems(FXCollections.observableArrayList(
                        guestManager.searchGuests(eventId, null)));
            } catch (SQLException | SecurityException ex) {
                UiHelper.showAlert(Alert.AlertType.ERROR, "Guests", ErrorHandler.toUserMessage(ex, "Loading guests"));
            }
        };
        reload.run();

        TextField nameF = new TextField();
        nameF.setPromptText("Guest name");
        UiHelper.styleInput(nameF);
        TextField emailF = new TextField();
        emailF.setPromptText("Email");
        UiHelper.styleInput(emailF);
        TextField orgF = new TextField();
        orgF.setPromptText("Organization");
        UiHelper.styleInput(orgF);
        ComboBox<String> posB = new ComboBox<>(FXCollections.observableArrayList(
                "Guest Speaker", "Professor", "Researcher", "Software Engineer",
                "Entrepreneur", "Investor", "Judge", "Mentor", "VIP Guest", "Industry Representative"));
        posB.setEditable(true);
        posB.setPromptText("Position");
        UiHelper.styleInput(posB);
        ComboBox<GuestType> typeB = new ComboBox<>(FXCollections.observableArrayList(GuestType.values()));
        typeB.setValue(GuestType.OTHER);
        UiHelper.styleInput(typeB);

        ComboBox<TicketType> ticketB = new ComboBox<>();
        ticketB.setPromptText("Ticket pass (optional)");
        UiHelper.styleInput(ticketB);
        try {
            List<TicketType> evTickets = new ArrayList<>();
            evTickets.add(null);
            evTickets.addAll(ticketTypeManager.getTicketTypesForEvent(eventId));
            ticketB.setItems(FXCollections.observableArrayList(evTickets));
        } catch (SQLException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "Tickets", ErrorHandler.toUserMessage(ex, "Loading tickets"));
        }

        Button addBtn = new Button("Invite Guest");
        UiHelper.stylePrimaryButton(addBtn);
        addBtn.setOnAction(e -> {
            try {
                String gName = ValidationUtil.validateGuestName(nameF.getText(), "Guest full name");
                String gEmail = ValidationUtil.validateEmail(emailF.getText(), "Guest email", false);
                String gOrg = ValidationUtil.trimMax(orgF.getText(), 150, "Organization");
                String rawPos = posB.getEditor().getText() != null && !posB.getEditor().getText().isBlank()
                        ? posB.getEditor().getText() : posB.getValue();
                String gPos = ValidationUtil.trimMax(rawPos, 100, "Guest position");
                TicketType selTicket = ticketB.getValue();
                Long ticketId = selTicket == null ? null : selTicket.getTicketTypeId();
                guestManager.addGuest(eventId, gName, gEmail, null, gOrg, gPos, typeB.getValue(), ticketId);
                nameF.clear();
                emailF.clear();
                orgF.clear();
                posB.setValue(null);
                posB.getEditor().clear();
                ticketB.setValue(null);
                reload.run();
                UiHelper.showAlert(Alert.AlertType.INFORMATION, "Guests", "Guest added successfully.");
            } catch (SQLException | IllegalArgumentException | SecurityException ex) {
                UiHelper.showAlert(Alert.AlertType.ERROR, "Guests",
                        ErrorHandler.toUserMessage(ex, "Adding guest"));
            }
        });

        Button confBtn = new Button("Confirm");
        UiHelper.styleSecondaryButton(confBtn);
        confBtn.setOnAction(e -> {
            Guest sel = table.getSelectionModel().getSelectedItem();
            if (sel != null) {
                try {
                    guestManager.updateInvitationStatus(sel.getGuestId(), InvitationStatus.CONFIRMED);
                    reload.run();
                } catch (Exception ex) {
                    UiHelper.showAlert(Alert.AlertType.ERROR, "Guests",
                            ErrorHandler.toUserMessage(ex, "Updating guest invitation"));
                }
            }
        });

        Button presBtn = new Button("Mark Present");
        UiHelper.styleSecondaryButton(presBtn);
        presBtn.setOnAction(e -> {
            Guest sel = table.getSelectionModel().getSelectedItem();
            if (sel != null) {
                try {
                    guestManager.markGuestAttendance(sel.getGuestId(), GuestAttendanceStatus.PRESENT);
                    reload.run();
                } catch (Exception ex) {
                    UiHelper.showAlert(Alert.AlertType.ERROR, "Guests",
                            ErrorHandler.toUserMessage(ex, "Marking guest attendance"));
                }
            }
        });

        HBox form = new HBox(10, nameF, posB, emailF, orgF, typeB, ticketB, addBtn);
        card.getChildren().addAll(UiHelper.sectionHeading("Event Special Guests"), table, form, new HBox(10, confBtn, presBtn));
        bodyContainer.getChildren().setAll(card);
    }

    private void showAttendanceSection() {
        VBox card = UiHelper.createCard();
        card.setPadding(new Insets(20));

        TextField search = new TextField();
        search.setPromptText("Search student or ref...");
        UiHelper.styleInput(search);

        TableView<AttendeeAttendanceRow> table = new TableView<>();
        TableColumn<AttendeeAttendanceRow, String> refCol = new TableColumn<>("Ref");
        refCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().bookingReference()));
        refCol.setPrefWidth(135);
        TableColumn<AttendeeAttendanceRow, String> nameCol = new TableColumn<>("Student");
        nameCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().attendeeName()));
        nameCol.setPrefWidth(170);
        TableColumn<AttendeeAttendanceRow, String> stCol = new TableColumn<>("Attendance");
        stCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().attendanceStatus()));
        stCol.setPrefWidth(110);
        TableColumn<AttendeeAttendanceRow, String> recCol = new TableColumn<>("Recorded By");
        recCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().recordedByName() != null ? c.getValue().recordedByName() : "-"));
        recCol.setPrefWidth(140);
        table.getColumns().addAll(List.of(refCol, nameCol, stCol, recCol));
        table.setPrefHeight(260);

        Runnable reload = () -> {
            try {
                table.setItems(FXCollections.observableArrayList(
                        attendanceManager.getConfirmedAttendeesForEvent(eventId, search.getText())));
            } catch (SQLException | SecurityException ex) {
                UiHelper.showAlert(Alert.AlertType.ERROR, "Attendance", ex.getMessage());
            }
        };
        reload.run();

        Button searchBtn = new Button("Search");
        UiHelper.styleSecondaryButton(searchBtn);
        searchBtn.setOnAction(e -> reload.run());

        Button presBtn = new Button("Mark Present");
        UiHelper.stylePrimaryButton(presBtn);
        presBtn.setOnAction(e -> markAtt(table.getSelectionModel().getSelectedItem(), AttendanceStatus.PRESENT, reload));

        Button absBtn = new Button("Mark Absent");
        UiHelper.styleSecondaryButton(absBtn);
        absBtn.setOnAction(e -> markAtt(table.getSelectionModel().getSelectedItem(), AttendanceStatus.ABSENT, reload));

        card.getChildren().addAll(
                UiHelper.sectionHeading("Student Attendance"),
                new HBox(10, search, searchBtn, presBtn, absBtn),
                table
        );
        bodyContainer.getChildren().setAll(card);
    }

    private void markAtt(AttendeeAttendanceRow row, AttendanceStatus status, Runnable reload) {
        if (row == null) {
            return;
        }
        try {
            attendanceManager.markAttendance(row.registrationId(), status, 0L);
            reload.run();
        } catch (SQLException | IllegalArgumentException | IllegalStateException | SecurityException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "Attendance", ex.getMessage());
        }
    }

    private void showReportSection() {
        VBox card = UiHelper.createCard();
        card.setPadding(new Insets(20));

        Label summary = new Label();
        summary.setWrapText(true);
        summary.setStyle("-fx-font-size: 13px; -fx-text-fill: " + UiHelper.TEXT + ";");

        TableView<TicketUtilizationRow> ticketTable = new TableView<>();
        TableColumn<TicketUtilizationRow, String> tCol = new TableColumn<>("Ticket");
        tCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().ticketName()));
        tCol.setPrefWidth(150);
        TableColumn<TicketUtilizationRow, String> capCol = new TableColumn<>("Capacity");
        capCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().ticketCapacity())));
        capCol.setPrefWidth(90);
        TableColumn<TicketUtilizationRow, String> confCol = new TableColumn<>("Confirmed");
        confCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().confirmedCount())));
        confCol.setPrefWidth(90);
        TableColumn<TicketUtilizationRow, String> utilCol = new TableColumn<>("Utilization");
        utilCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().utilizationPercent() + "%"));
        utilCol.setPrefWidth(100);
        ticketTable.getColumns().addAll(List.of(tCol, capCol, confCol, utilCol));
        ticketTable.setPrefHeight(180);

        try {
            long ownerId = currentEvent.getOrganizerId();
            List<EventRegistrationReportRow> rep = reportManager.getScopedEventReport(eventId, ownerId);
            if (!rep.isEmpty()) {
                EventRegistrationReportRow r = rep.get(0);
                summary.setText(
                        "Capacity: " + r.capacity()
                                + " | Confirmed: " + r.confirmed()
                                + " | Waitlisted: " + r.waitlisted()
                                + " | Cancelled: " + r.cancelled()
                                + "\nAttendance: " + r.present() + " Present, " + r.absent()
                                + " Absent (" + r.attendanceRatePercent() + "%)"
                                + " | Guests: " + r.totalGuests() + " invited, "
                                + r.confirmedGuests() + " confirmed, " + r.presentGuests() + " present"
                );
            } else {
                summary.setText("No report metrics available yet.");
            }
            ticketTable.setItems(FXCollections.observableArrayList(
                    reportManager.getScopedTicketUtilization(eventId, ownerId)));
        } catch (SQLException | SecurityException ex) {
            summary.setText("Unable to load event report: " + ex.getMessage());
        }

        card.getChildren().addAll(UiHelper.sectionHeading("Event Report"), summary, ticketTable);
        bodyContainer.getChildren().setAll(card);
    }
}
