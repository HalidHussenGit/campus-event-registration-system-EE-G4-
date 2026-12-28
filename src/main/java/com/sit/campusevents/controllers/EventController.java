package com.sit.campusevents.controllers;

import com.sit.campusevents.dao.CampusLocationDAO;
import com.sit.campusevents.dao.EventDAO.EventDetails;
import com.sit.campusevents.dao.EventDAO.EventLocationDetail;
import com.sit.campusevents.dao.EventDAO.EventOrganizerDetail;
import com.sit.campusevents.dao.EventDAO.EventRegistrationSummary;
import com.sit.campusevents.dao.ReportDAO.EventRegistrationReportRow;
import com.sit.campusevents.models.CampusLocation;
import com.sit.campusevents.models.Event;
import com.sit.campusevents.models.EventStatus;
import com.sit.campusevents.models.TicketType;
import com.sit.campusevents.services.EventManager;
import com.sit.campusevents.services.EventOrganizerService;
import com.sit.campusevents.services.ReportManager;
import com.sit.campusevents.services.SessionManager;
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
import javafx.scene.control.Control;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

public class EventController {

    private static final String ORANGE = "#E65B35";
    private static final String TEXT = "#292929";
    private static final String MUTED = "#777777";
    private static final String BORDER = "#DDDDDD";
    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    private final long organizerId;
    private final BiConsumer<String, Long> navigateWithEvent;

    private final EventManager eventManager = new EventManager();
    private final TicketTypeManager ticketTypeManager = new TicketTypeManager();
    private final CampusLocationDAO locationDAO = new CampusLocationDAO();
    private final EventOrganizerService organizerService = new EventOrganizerService();
    private final ReportManager reportManager = new ReportManager();

    private final BorderPane root = new BorderPane();
    private final ScrollPane mainScrollPane = new ScrollPane();
    private final HBox bottomActionsBar;
    private VBox ticketsPanel;

    // Manage existing events controls
    private final TextField searchEventsField = new TextField();
    private final ComboBox<String> statusFilterBox = new ComboBox<>();
    private final TableView<Event> eventsTable = new TableView<>();
    private final Label eventsBanner = UiHelper.createFeedbackBanner();

    // Event form controls
    private final Label formHeadingLabel = new Label("Create New Event");
    private final Label eventFormBanner = UiHelper.createFeedbackBanner();
    private final TextField titleField = new TextField();
    private final ComboBox<String> categoryBox = new ComboBox<>();
    private final TextArea descriptionArea = new TextArea();
    private final TextField capacityField = new TextField();
    private final DatePicker startDatePicker = new DatePicker();
    private final DatePicker endDatePicker = new DatePicker();
    private final DatePicker deadlineDatePicker = new DatePicker();
    private final TextField startTimeField = new TextField();
    private final TextField endTimeField = new TextField();
    private final TextField deadlineTimeField = new TextField();
    private final ListView<CampusLocation> locationList = new ListView<>();

    private final Button draftButton = new Button("Save as Draft");
    private final Button publishButton = new Button("Announce Event");
    private final Button newEventButton = new Button("New Event Mode");

    // Ticket types management controls
    private final Label ticketHeaderLabel = new Label("Ticket Types (Select an event above)");
    private final Label ticketBanner = UiHelper.createFeedbackBanner();
    private final TableView<TicketType> ticketTable = new TableView<>();
    private final TextField ticketNameField = new TextField();
    private final TextField ticketDescField = new TextField();
    private final TextField ticketPriceField = new TextField();
    private final TextField ticketCapField = new TextField();
    private final Button saveTicketBtn = new Button("Add Ticket Type");
    private final Button resetTicketBtn = new Button("Clear Ticket");

    private Event editingEvent;
    private TicketType editingTicket;

    public EventController(long organizerId) {
        this(organizerId, null);
    }

    public EventController(long organizerId, BiConsumer<String, Long> navigateWithEvent) {
        this.organizerId = organizerId;
        this.navigateWithEvent = navigateWithEvent;

        root.setStyle("-fx-background-color: #F5F5F5;");

        VBox pageContent = new VBox(20);
        pageContent.setPadding(new Insets(30));

        this.ticketsPanel = createTicketsPanel();
        pageContent.getChildren().addAll(
                createHeader(),
                createManageEventsPanel(),
                createEventForm(),
                ticketsPanel
        );

        mainScrollPane.setContent(pageContent);
        mainScrollPane.setFitToWidth(true);
        mainScrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        mainScrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        mainScrollPane.setPannable(true);
        mainScrollPane.setStyle("-fx-background: #F5F5F5; -fx-background-color: #F5F5F5;");

        this.bottomActionsBar = createActionButtons();
        bottomActionsBar.setPadding(new Insets(12, 30, 16, 30));
        bottomActionsBar.setAlignment(Pos.CENTER_LEFT);
        bottomActionsBar.setStyle("-fx-background-color: white; -fx-border-color: #DDDDDD transparent transparent transparent;");

        showMainView();
        loadCampusLocations();
        refreshEventsTable();
    }

    public Parent getView() {
        return root;
    }

    private void showMainView() {
        root.setCenter(mainScrollPane);
        root.setBottom(bottomActionsBar);
    }

    // PAGE HEADER
    private VBox createHeader() {
        Label heading = new Label("Events & Tickets");
        heading.setStyle("-fx-font-size: 25px; -fx-font-weight: bold; -fx-text-fill: " + TEXT + ";");

        Label subtitle = new Label(
                "Inspect event details, create, edit, announce, complete, or cancel events and manage ticket types at SIT."
        );
        subtitle.setStyle("-fx-text-fill: #777777; -fx-font-size: 13px;");

        return new VBox(6, heading, subtitle);
    }

    // EXISTING EVENTS MANAGEMENT TABLE
    private VBox createManageEventsPanel() {
        VBox panel = new VBox(14);
        panel.setPadding(new Insets(20));
        panel.setStyle("-fx-background-color: white; -fx-border-color: " + BORDER + ";");

        searchEventsField.setPromptText("Search events by title...");
        searchEventsField.setPrefWidth(210);
        styleInput(searchEventsField);
        searchEventsField.setOnAction(e -> refreshEventsTable());

        statusFilterBox.setItems(FXCollections.observableArrayList(
                "All", "Draft", "Announced", "Cancelled", "Completed"));
        statusFilterBox.setValue("All");
        statusFilterBox.setPrefWidth(135);
        styleInput(statusFilterBox);
        statusFilterBox.setOnAction(e -> refreshEventsTable());

        Button searchBtn = new Button("Search");
        styleSecondaryButton(searchBtn);
        searchBtn.setOnAction(e -> refreshEventsTable());

        Button viewDetailsBtn = new Button("View Details");
        stylePrimaryButton(viewDetailsBtn);
        viewDetailsBtn.setOnAction(e -> openSelectedEventDetails());

        Button editBtn = new Button("Edit Selected");
        styleSecondaryButton(editBtn);
        editBtn.setOnAction(e -> loadSelectedEventIntoForm());

        Button publishSelBtn = new Button("Announce");
        styleSecondaryButton(publishSelBtn);
        publishSelBtn.setOnAction(e -> changeSelectedEventStatus(EventStatus.PUBLISHED));

        Button completeSelBtn = new Button("Mark Completed");
        styleSecondaryButton(completeSelBtn);
        completeSelBtn.setOnAction(e -> changeSelectedEventStatus(EventStatus.COMPLETED));

        Button cancelSelBtn = new Button("Cancel Event");
        styleSecondaryButton(cancelSelBtn);
        cancelSelBtn.setOnAction(e -> changeSelectedEventStatus(EventStatus.CANCELLED));

        HBox toolbar = new HBox(8, searchEventsField, statusFilterBox, searchBtn,
                viewDetailsBtn, editBtn, publishSelBtn, completeSelBtn, cancelSelBtn);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        TableColumn<Event, String> idCol = new TableColumn<>("ID");
        idCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().getEventId())));
        idCol.setPrefWidth(45);

        TableColumn<Event, String> titleCol = new TableColumn<>("Title");
        titleCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getTitle()));
        titleCol.setPrefWidth(200);

        TableColumn<Event, String> catCol = new TableColumn<>("Category");
        catCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().getCategory() != null ? c.getValue().getCategory() : "-"));
        catCol.setPrefWidth(110);

        TableColumn<Event, String> venueCol = new TableColumn<>("Venues");
        venueCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().getVenueSummary() != null ? c.getValue().getVenueSummary() : "-"));
        venueCol.setPrefWidth(175);

        TableColumn<Event, String> startCol = new TableColumn<>("Starts");
        startCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getStartDateTime().format(DT_FMT)));
        startCol.setPrefWidth(120);

        TableColumn<Event, String> deadCol = new TableColumn<>("Deadline");
        deadCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().getRegistrationDeadline().format(DT_FMT)));
        deadCol.setPrefWidth(120);

        TableColumn<Event, String> capCol = new TableColumn<>("Cap");
        capCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().getCapacity())));
        capCol.setPrefWidth(55);

        TableColumn<Event, String> statusCol = new TableColumn<>("Status");
        statusCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                UiHelper.formatEventStatus(c.getValue().getEventStatus())));
        statusCol.setPrefWidth(95);

        eventsTable.getColumns().addAll(List.of(idCol, titleCol, catCol, venueCol, startCol, deadCol, capCol, statusCol));
        eventsTable.setPrefHeight(215);
        eventsTable.setPlaceholder(new Label("No events found."));
        eventsTable.getSelectionModel().selectedItemProperty().addListener((obs, oldEv, newEv) -> refreshTicketsForEvent(newEv));
        eventsTable.setRowFactory(tv -> {
            TableRow<Event> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getButton() == MouseButton.PRIMARY && event.getClickCount() == 2 && !row.isEmpty()) {
                    openEventDetailsView(row.getItem().getEventId());
                }
            });
            return row;
        });

        panel.getChildren().addAll(sectionHeading("Manage Existing Events (Double-click or View Details)"),
                eventsBanner, toolbar, eventsTable);
        return panel;
    }

    // COMPLETE EVENT DETAILS VIEW (ISSUE 1)
    private void openSelectedEventDetails() {
        Event selected = eventsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiHelper.showErrorBanner(eventsBanner, "Please select an event from the table first to view details.");
            return;
        }
        UiHelper.clearBanner(eventsBanner);
        openEventDetailsView(selected.getEventId());
    }

    private void openEventDetailsView(long eventId) {
        VBox page = new VBox(18);
        page.setPadding(new Insets(30));
        page.setStyle("-fx-background-color: #F5F5F5;");

        Button backBtn = new Button("<- Back to Events & Tickets");
        styleSecondaryButton(backBtn);
        backBtn.setOnAction(e -> {
            showMainView();
            refreshEventsTable();
        });

        Label detailsBanner = UiHelper.createFeedbackBanner();
        EventDetails details;
        try {
            details = eventManager.getEventDetails(eventId);
        } catch (SQLException | SecurityException | IllegalArgumentException ex) {
            Label title = new Label("Event Details Unavailable");
            title.setStyle("-fx-font-size: 22px; -fx-font-weight: bold; -fx-text-fill: " + TEXT + ";");
            UiHelper.showErrorBanner(detailsBanner, ErrorHandler.toUserMessage(ex, "Loading event details"));
            page.getChildren().addAll(backBtn, title, detailsBanner);
            ScrollPane errScroll = wrapDetailsScroll(page);
            root.setCenter(errScroll);
            root.setBottom(null);
            return;
        }

        if (details == null || details.event() == null) {
            Label title = new Label("Event Not Found");
            title.setStyle("-fx-font-size: 22px; -fx-font-weight: bold; -fx-text-fill: " + TEXT + ";");
            UiHelper.showErrorBanner(detailsBanner, "The selected event (#" + eventId + ") no longer exists in the database.");
            page.getChildren().addAll(backBtn, title, detailsBanner);
            root.setCenter(wrapDetailsScroll(page));
            root.setBottom(null);
            return;
        }

        Event ev = details.event();
        EventRegistrationSummary reg = details.registrationSummary();
        int remainingCap = Math.max(0, ev.getCapacity() - reg.confirmedRegistrations());

        Label heading = new Label("Event #" + ev.getEventId() + " — " + ev.getTitle());
        heading.setWrapText(true);
        heading.setStyle("-fx-font-size: 24px; -fx-font-weight: bold; -fx-text-fill: " + TEXT + ";");

        HBox topRow = new HBox(12, heading, new Region(), backBtn);
        HBox.setHgrow(topRow.getChildren().get(1), Priority.ALWAYS);
        topRow.setAlignment(Pos.CENTER_LEFT);

        // 1. Basic Information Card
        VBox basicCard = detailCard("Basic Information");
        GridPane basicGrid = createInfoGrid();
        addInfoPair(basicGrid, 0, 0, "Event ID", String.valueOf(ev.getEventId()));
        addInfoPair(basicGrid, 1, 0, "Status", UiHelper.formatEventStatus(ev.getEventStatus()));
        addInfoPair(basicGrid, 0, 1, "Category", ev.getCategory() != null ? ev.getCategory() : "Not specified");
        addInfoPair(basicGrid, 1, 1, "Created Date", ev.getCreatedAt() != null ? ev.getCreatedAt().format(DT_FMT) : "Unavailable");
        addInfoPair(basicGrid, 0, 2, "Last Updated", ev.getUpdatedAt() != null ? ev.getUpdatedAt().format(DT_FMT) : "Unavailable");

        Label descHeading = new Label("Description");
        descHeading.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: " + MUTED + ";");
        Label descBody = new Label(ev.getDescription() != null && !ev.getDescription().isBlank()
                ? ev.getDescription() : "No description provided.");
        descBody.setWrapText(true);
        descBody.setStyle("-fx-font-size: 13px; -fx-text-fill: " + TEXT + ";");
        basicCard.getChildren().addAll(basicGrid, UiHelper.separator(), descHeading, descBody);

        // 2. Schedule & Venue Card
        VBox scheduleVenueCard = detailCard("Schedule & Campus Venue");
        GridPane schedGrid = createInfoGrid();
        addInfoPair(schedGrid, 0, 0, "Start Date", ev.getStartDateTime().format(DATE_FMT));
        addInfoPair(schedGrid, 1, 0, "Start Time", ev.getStartDateTime().format(TIME_FMT));
        addInfoPair(schedGrid, 0, 1, "End Date", ev.getEndDateTime().format(DATE_FMT));
        addInfoPair(schedGrid, 1, 1, "End Time", ev.getEndDateTime().format(TIME_FMT));
        addInfoPair(schedGrid, 0, 2, "Registration Deadline", ev.getRegistrationDeadline().format(DT_FMT));

        VBox venueListBox = new VBox(6);
        Label venueHeader = new Label("Assigned Venue(s)");
        venueHeader.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: " + MUTED + ";");
        venueListBox.getChildren().add(venueHeader);
        if (details.locations().isEmpty()) {
            Label noLoc = new Label(ev.getVenueSummary() != null && !ev.getVenueSummary().isBlank()
                    ? ev.getVenueSummary()
                    : "No linked campus venue records.");
            noLoc.setStyle("-fx-font-size: 13px; -fx-text-fill: " + TEXT + ";");
            venueListBox.getChildren().add(noLoc);
        } else {
            for (EventLocationDetail loc : details.locations()) {
                String line = "Building: " + loc.buildingName()
                        + "  |  Level/Parent: " + (loc.parentName() != null ? loc.parentName() : "Top Level")
                        + "  |  Space/Room: " + loc.locationName() + " (" + loc.locationType() + ")"
                        + "  |  Path: " + loc.hierarchyPath();
                Label l = new Label(line);
                l.setWrapText(true);
                l.setStyle("-fx-font-size: 13px; -fx-text-fill: " + TEXT + ";");
                venueListBox.getChildren().add(l);
            }
        }
        scheduleVenueCard.getChildren().addAll(schedGrid, UiHelper.separator(), venueListBox);

        // 3. Capacity, Registrations & Organizers Card
        VBox capOrgCard = detailCard("Capacity, Registrations & Organizers");
        GridPane regGrid = createInfoGrid();
        addInfoPair(regGrid, 0, 0, "Maximum Capacity", String.valueOf(ev.getCapacity()));
        addInfoPair(regGrid, 1, 0, "Remaining Capacity", String.valueOf(remainingCap));
        addInfoPair(regGrid, 0, 1, "Confirmed Registrations", String.valueOf(reg.confirmedRegistrations()));
        addInfoPair(regGrid, 1, 1, "Waiting List Entries", String.valueOf(reg.waitlistedRegistrations()));
        addInfoPair(regGrid, 0, 2, "Cancelled Registrations", String.valueOf(reg.cancelledRegistrations()));
        addInfoPair(regGrid, 1, 2, "Total Registration Records", String.valueOf(reg.totalRegistrations()));

        VBox orgListBox = new VBox(6);
        Label orgHeader = new Label("Organizer Information");
        orgHeader.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: " + MUTED + ";");
        orgListBox.getChildren().add(orgHeader);
        if (details.organizers().isEmpty()) {
            Label noOrg = new Label("No active organizer assigned.");
            noOrg.setStyle("-fx-font-size: 13px; -fx-text-fill: " + MUTED + ";");
            orgListBox.getChildren().add(noOrg);
        } else {
            for (EventOrganizerDetail org : details.organizers()) {
                Label l = new Label(org.fullName() + " <" + org.email() + "> — " + org.assignmentType());
                l.setWrapText(true);
                l.setStyle("-fx-font-size: 13px; -fx-text-fill: " + TEXT + ";");
                orgListBox.getChildren().add(l);
            }
        }
        capOrgCard.getChildren().addAll(regGrid, UiHelper.separator(), orgListBox);

        // 4. Tickets Table Card
        VBox ticketCard = detailCard("Ticket Categories (" + details.ticketTypes().size() + ")");
        TableView<TicketType> dtTable = new TableView<>();
        TableColumn<TicketType, String> tNameCol = new TableColumn<>("Ticket Name");
        tNameCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getTicketName()));
        tNameCol.setPrefWidth(170);

        TableColumn<TicketType, String> tDescCol = new TableColumn<>("Description");
        tDescCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().getDescription() != null ? c.getValue().getDescription() : "-"));
        tDescCol.setPrefWidth(240);

        TableColumn<TicketType, String> tPriceCol = new TableColumn<>("Price (ETB)");
        tPriceCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getPrice().toPlainString()));
        tPriceCol.setPrefWidth(95);

        TableColumn<TicketType, String> tCapCol = new TableColumn<>("Capacity");
        tCapCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().getTicketCapacity())));
        tCapCol.setPrefWidth(80);

        TableColumn<TicketType, String> tConfCol = new TableColumn<>("Confirmed");
        tConfCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().getConfirmedCount())));
        tConfCol.setPrefWidth(85);

        TableColumn<TicketType, String> tRemCol = new TableColumn<>("Remaining");
        tRemCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().getRemainingCapacity())));
        tRemCol.setPrefWidth(85);

        dtTable.getColumns().addAll(List.of(tNameCol, tDescCol, tPriceCol, tCapCol, tConfCol, tRemCol));
        dtTable.setItems(FXCollections.observableArrayList(details.ticketTypes()));
        dtTable.setPrefHeight(160);
        dtTable.setPlaceholder(new Label("No ticket types configured for this event yet."));
        ticketCard.getChildren().add(dtTable);

        // 5. Event Management Actions Card (status & permission aware)
        VBox actionsCard = detailCard("Event Management Actions");
        boolean canManage = SessionManager.isAdmin()
                || organizerServiceSafeAccess(ev.getEventId());
        boolean immutableState = ev.getEventStatus() == EventStatus.COMPLETED
                || ev.getEventStatus() == EventStatus.CANCELLED;

        Button editEvBtn = new Button("Edit Event");
        stylePrimaryButton(editEvBtn);
        editEvBtn.setDisable(!canManage);
        editEvBtn.setOnAction(e -> {
            showMainView();
            loadEventIntoForm(ev);
            mainScrollPane.setVvalue(0.45);
        });

        Button publishEvBtn = new Button("Announce Event");
        styleSecondaryButton(publishEvBtn);
        publishEvBtn.setDisable(!canManage || ev.getEventStatus() != EventStatus.DRAFT);
        publishEvBtn.setOnAction(e -> {
            try {
                eventManager.changeEventStatus(ev.getEventId(), EventStatus.PUBLISHED);
                openEventDetailsView(ev.getEventId());
            } catch (SQLException | IllegalArgumentException | IllegalStateException | SecurityException ex) {
                UiHelper.showErrorBanner(detailsBanner, ErrorHandler.toUserMessage(ex, "Announcing event"));
            }
        });

        Button completeEvBtn = new Button("Mark Completed");
        styleSecondaryButton(completeEvBtn);
        completeEvBtn.setDisable(!canManage || ev.getEventStatus() != EventStatus.PUBLISHED);
        completeEvBtn.setOnAction(e -> {
            try {
                eventManager.changeEventStatus(ev.getEventId(), EventStatus.COMPLETED);
                openEventDetailsView(ev.getEventId());
            } catch (SQLException | IllegalArgumentException | IllegalStateException | SecurityException ex) {
                UiHelper.showErrorBanner(detailsBanner, ErrorHandler.toUserMessage(ex, "Completing event"));
            }
        });

        Button cancelEvBtn = new Button("Cancel Event");
        styleSecondaryButton(cancelEvBtn);
        cancelEvBtn.setDisable(!canManage || immutableState);
        cancelEvBtn.setOnAction(e -> {
            if (!UiHelper.confirmAction("Cancel Event", "Cancel '" + ev.getTitle() + "'? This cannot be undone.")) {
                return;
            }
            try {
                eventManager.changeEventStatus(ev.getEventId(), EventStatus.CANCELLED);
                openEventDetailsView(ev.getEventId());
            } catch (SQLException | IllegalArgumentException | IllegalStateException | SecurityException ex) {
                UiHelper.showErrorBanner(detailsBanner, ErrorHandler.toUserMessage(ex, "Cancelling event"));
            }
        });

        Button manageTicketsBtn = new Button("Manage Tickets");
        styleSecondaryButton(manageTicketsBtn);
        manageTicketsBtn.setDisable(!canManage);
        manageTicketsBtn.setOnAction(e -> {
            showMainView();
            eventsTable.getItems().stream()
                    .filter(item -> item.getEventId() == ev.getEventId())
                    .findFirst()
                    .ifPresent(item -> eventsTable.getSelectionModel().select(item));
            refreshTicketsForEvent(ev);
            mainScrollPane.setVvalue(1.0);
        });

        Button viewRegsBtn = new Button("View Registrations");
        styleSecondaryButton(viewRegsBtn);
        viewRegsBtn.setDisable(!canManage);
        viewRegsBtn.setOnAction(e -> {
            if (navigateWithEvent != null) {
                navigateWithEvent.accept("Registrations", ev.getEventId());
            } else {
                root.setCenter(new RegistrationController(organizerId, ev.getEventId()).getView());
                root.setBottom(null);
            }
        });

        Button viewAttBtn = new Button("View Attendance");
        styleSecondaryButton(viewAttBtn);
        viewAttBtn.setDisable(!canManage);
        viewAttBtn.setOnAction(e -> {
            if (navigateWithEvent != null) {
                navigateWithEvent.accept("Attendance", ev.getEventId());
            } else {
                root.setCenter(new AttendanceController(organizerId, ev.getEventId()).getView());
                root.setBottom(null);
            }
        });

        Button viewRepBtn = new Button("View Event Report");
        styleSecondaryButton(viewRepBtn);
        viewRepBtn.setDisable(!canManage);
        viewRepBtn.setOnAction(e -> showScopedReportModal(ev));

        HBox actionRow1 = new HBox(10, editEvBtn, publishEvBtn, completeEvBtn, cancelEvBtn);
        HBox actionRow2 = new HBox(10, manageTicketsBtn, viewRegsBtn, viewAttBtn, viewRepBtn);
        actionsCard.getChildren().addAll(actionRow1, actionRow2);

        page.getChildren().addAll(topRow, detailsBanner, basicCard, scheduleVenueCard, capOrgCard, ticketCard, actionsCard);
        root.setCenter(wrapDetailsScroll(page));
        root.setBottom(null);
    }

    private boolean organizerServiceSafeAccess(long eventId) {
        try {
            organizerService.requireEventAccess(eventId);
            return true;
        } catch (SQLException | SecurityException | IllegalArgumentException ex) {
            return false;
        }
    }

    private void showScopedReportModal(Event ev) {
        try {
            List<EventRegistrationReportRow> rows = reportManager.getScopedEventReport(ev.getEventId(), ev.getOrganizerId());
            if (rows.isEmpty()) {
                UiHelper.showAlert(Alert.AlertType.INFORMATION, "Event Report",
                        "No report summary is currently available for '" + ev.getTitle() + "'.");
                return;
            }
            EventRegistrationReportRow r = rows.get(0);
            String summary = "Event: " + r.eventTitle() + " (#" + r.eventId() + ")\n"
                    + "Status: " + r.status() + " | Capacity: " + r.capacity() + "\n"
                    + "Confirmed: " + r.confirmed() + " | Waitlisted: " + r.waitlisted() + " | Cancelled: " + r.cancelled() + "\n"
                    + "Student Attendance — Present: " + r.present() + " | Absent: " + r.absent()
                    + " (" + r.attendanceRatePercent() + "%)\n"
                    + "Special Guests — Total: " + r.totalGuests()
                    + " | Confirmed: " + r.confirmedGuests()
                    + " | Present: " + r.presentGuests();
            UiHelper.showAlert(Alert.AlertType.INFORMATION, "Event Report — " + ev.getTitle(), summary);
        } catch (SQLException | SecurityException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "Event Report",
                    ErrorHandler.toUserMessage(ex, "Loading event report"));
        }
    }

    private ScrollPane wrapDetailsScroll(VBox page) {
        ScrollPane sp = new ScrollPane(page);
        sp.setFitToWidth(true);
        sp.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        sp.setStyle("-fx-background: #F5F5F5; -fx-background-color: #F5F5F5;");
        return sp;
    }

    private VBox detailCard(String title) {
        VBox card = new VBox(12);
        card.setPadding(new Insets(20));
        card.setStyle("-fx-background-color: white; -fx-border-color: " + BORDER + ";");
        card.getChildren().add(sectionHeading(title));
        return card;
    }

    private GridPane createInfoGrid() {
        GridPane grid = new GridPane();
        grid.setHgap(28);
        grid.setVgap(10);
        return grid;
    }

    private void addInfoPair(GridPane grid, int colPair, int row, String label, String value) {
        Label k = new Label(label);
        k.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: " + MUTED + ";");
        Label v = new Label(value != null ? value : "-");
        v.setWrapText(true);
        v.setStyle("-fx-font-size: 13px; -fx-text-fill: " + TEXT + ";");
        grid.add(new VBox(2, k, v), colPair, row);
    }

    // EVENT FORM
    private VBox createEventForm() {
        VBox form = new VBox(17);
        form.setPadding(new Insets(25));
        form.setStyle("-fx-background-color: white; -fx-border-color: " + BORDER + ";");

        formHeadingLabel.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: " + TEXT + ";");

        titleField.setPromptText("Enter event title");
        styleInput(titleField);

        categoryBox.setItems(FXCollections.observableArrayList(
                "Academic", "Technology", "Workshop", "Seminar", "Conference", "Cultural", "Sports", "Other"
        ));
        categoryBox.setEditable(true);
        categoryBox.setPromptText("Select or enter event category");
        categoryBox.setMaxWidth(Double.MAX_VALUE);
        styleInput(categoryBox);

        HBox basicRow = new HBox(20,
                createField("Event Title *", titleField),
                createField("Category *", categoryBox));
        HBox.setHgrow(basicRow.getChildren().get(0), Priority.ALWAYS);
        HBox.setHgrow(basicRow.getChildren().get(1), Priority.ALWAYS);

        descriptionArea.setPromptText("Describe the event, its purpose and activities...");
        descriptionArea.setPrefRowCount(3);
        descriptionArea.setWrapText(true);
        styleInput(descriptionArea);

        Label scheduleHeading = sectionHeading("Event Schedule");
        startDatePicker.setPromptText("Start date");
        endDatePicker.setPromptText("End date");
        deadlineDatePicker.setPromptText("Registration deadline");

        startTimeField.setPromptText("09:00");
        endTimeField.setPromptText("17:00");
        deadlineTimeField.setPromptText("23:59");

        styleInput(startDatePicker);
        styleInput(endDatePicker);
        styleInput(deadlineDatePicker);
        styleInput(startTimeField);
        styleInput(endTimeField);
        styleInput(deadlineTimeField);

        HBox startRow = new HBox(15,
                createField("Start Date *", startDatePicker),
                createField("Start Time (HH:mm) *", startTimeField));
        HBox endRow = new HBox(15,
                createField("End Date *", endDatePicker),
                createField("End Time (HH:mm) *", endTimeField));
        HBox deadlineRow = new HBox(15,
                createField("Registration Deadline *", deadlineDatePicker),
                createField("Deadline Time (HH:mm) *", deadlineTimeField));

        for (HBox row : List.of(startRow, endRow, deadlineRow)) {
            HBox.setHgrow(row.getChildren().get(0), Priority.ALWAYS);
            HBox.setHgrow(row.getChildren().get(1), Priority.ALWAYS);
        }

        Label capacityHeading = sectionHeading("Registration Capacity");
        capacityField.setPromptText("Maximum number of attendees (positive integer)");
        styleInput(capacityField);
        VBox capacitySection = createField("Maximum Event Capacity *", capacityField);

        Label venueHeading = sectionHeading("SIT Campus Locations");
        Label venueDescription = new Label(
                "Select one or more active locations for this event.");
        venueDescription.setStyle("-fx-text-fill: #777777;");

        locationList.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        locationList.setPrefHeight(200);
        locationList.setMinHeight(150);
        locationList.setMaxHeight(200);
        locationList.setStyle("-fx-border-color: " + BORDER + "; -fx-background-radius: 0;");

        VBox locationSection = new VBox(8, venueDescription, locationList);

        form.getChildren().addAll(
                formHeadingLabel,
                eventFormBanner,
                basicRow,
                createField("Description", descriptionArea),
                separator(),
                scheduleHeading,
                startRow,
                endRow,
                deadlineRow,
                separator(),
                capacityHeading,
                capacitySection,
                separator(),
                venueHeading,
                locationSection
        );

        return form;
    }

    // TICKET TYPES PANEL
    private VBox createTicketsPanel() {
        VBox panel = new VBox(14);
        panel.setPadding(new Insets(25));
        panel.setStyle("-fx-background-color: white; -fx-border-color: " + BORDER + ";");

        ticketHeaderLabel.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: " + TEXT + ";");

        TableColumn<TicketType, String> nameCol = new TableColumn<>("Ticket Name");
        nameCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getTicketName()));
        nameCol.setPrefWidth(150);

        TableColumn<TicketType, String> descCol = new TableColumn<>("Description");
        descCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().getDescription() != null ? c.getValue().getDescription() : ""));
        descCol.setPrefWidth(230);

        TableColumn<TicketType, String> priceCol = new TableColumn<>("Price (ETB)");
        priceCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getPrice().toPlainString()));
        priceCol.setPrefWidth(100);

        TableColumn<TicketType, String> capCol = new TableColumn<>("Capacity");
        capCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().getTicketCapacity())));
        capCol.setPrefWidth(80);

        TableColumn<TicketType, String> confCol = new TableColumn<>("Confirmed");
        confCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().getConfirmedCount())));
        confCol.setPrefWidth(80);

        TableColumn<TicketType, String> remCol = new TableColumn<>("Remaining");
        remCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().getRemainingCapacity())));
        remCol.setPrefWidth(85);

        ticketTable.getColumns().addAll(List.of(nameCol, descCol, priceCol, capCol, confCol, remCol));
        ticketTable.setPrefHeight(150);
        ticketTable.setPlaceholder(new Label("No ticket types created for this event yet."));

        ticketNameField.setPromptText("e.g., Standard Student Pass *");
        styleInput(ticketNameField);
        ticketDescField.setPromptText("Optional ticket details");
        styleInput(ticketDescField);
        ticketPriceField.setPromptText("0.00 *");
        styleInput(ticketPriceField);
        ticketCapField.setPromptText("e.g., 50 *");
        styleInput(ticketCapField);

        HBox row = new HBox(12,
                createField("Ticket Name *", ticketNameField),
                createField("Description", ticketDescField),
                createField("Price (ETB) *", ticketPriceField),
                createField("Capacity *", ticketCapField));
        for (int i = 0; i < 4; i++) {
            HBox.setHgrow(row.getChildren().get(i), Priority.ALWAYS);
        }

        stylePrimaryButton(saveTicketBtn);
        saveTicketBtn.setOnAction(e -> saveTicketType());

        Button editTicketBtn = new Button("Edit Selected Ticket");
        styleSecondaryButton(editTicketBtn);
        editTicketBtn.setOnAction(e -> loadSelectedTicket());

        Button deleteTicketBtn = new Button("Delete Ticket");
        styleSecondaryButton(deleteTicketBtn);
        deleteTicketBtn.setOnAction(e -> deleteSelectedTicket());

        styleSecondaryButton(resetTicketBtn);
        resetTicketBtn.setOnAction(e -> clearTicketForm());

        HBox ticketActions = new HBox(10, saveTicketBtn, editTicketBtn, deleteTicketBtn, resetTicketBtn);
        panel.getChildren().addAll(ticketHeaderLabel, ticketBanner, ticketTable, row, ticketActions);
        return panel;
    }

    // LOAD REAL CAMPUS LOCATIONS
    private void loadCampusLocations() {
        try {
            List<CampusLocation> locations = locationDAO.getAllActiveLocations();
            locationList.getItems().setAll(locations);
            if (locations.isEmpty()) {
                locationList.setPlaceholder(new Label("No active SIT locations found."));
            }
        } catch (SQLException exception) {
            locationList.setPlaceholder(new Label("Unable to load campus locations."));
            UiHelper.showErrorBanner(eventFormBanner,
                    ErrorHandler.toUserMessage(exception, "Loading campus venues"));
        }
    }

    private void refreshEventsTable() {
        try {
            String st = statusFilterBox.getValue();
            EventStatus filter = UiHelper.parseEventStatusFilter(st);
            List<Event> events = eventManager.getOrganizerEvents(organizerId, searchEventsField.getText(), filter);
            eventsTable.setItems(FXCollections.observableArrayList(events));
        } catch (SQLException | SecurityException ex) {
            UiHelper.showErrorBanner(eventsBanner, ErrorHandler.toUserMessage(ex, "Loading events"));
        }
    }

    private void loadSelectedEventIntoForm() {
        Event selected = eventsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiHelper.showErrorBanner(eventsBanner, "Select an event from the table to edit.");
            return;
        }
        UiHelper.clearBanner(eventsBanner);
        loadEventIntoForm(selected);
    }

    private void loadEventIntoForm(Event selected) {
        UiHelper.clearBanner(eventFormBanner);
        editingEvent = selected;
        formHeadingLabel.setText("Edit Event #" + selected.getEventId() + " (" + UiHelper.formatEventStatus(selected.getEventStatus()) + ")");
        draftButton.setText("Save Changes (Keep/Draft)");
        publishButton.setText("Save & Announce");

        titleField.setText(selected.getTitle());
        categoryBox.setValue(selected.getCategory());
        descriptionArea.setText(selected.getDescription() != null ? selected.getDescription() : "");
        capacityField.setText(String.valueOf(selected.getCapacity()));

        startDatePicker.setValue(selected.getStartDateTime().toLocalDate());
        startTimeField.setText(selected.getStartDateTime().toLocalTime().format(TIME_FMT));
        endDatePicker.setValue(selected.getEndDateTime().toLocalDate());
        endTimeField.setText(selected.getEndDateTime().toLocalTime().format(TIME_FMT));
        deadlineDatePicker.setValue(selected.getRegistrationDeadline().toLocalDate());
        deadlineTimeField.setText(selected.getRegistrationDeadline().toLocalTime().format(TIME_FMT));

        locationList.getSelectionModel().clearSelection();
        for (int i = 0; i < locationList.getItems().size(); i++) {
            if (selected.getLocationIds().contains(locationList.getItems().get(i).getLocationId())) {
                locationList.getSelectionModel().select(i);
            }
        }
    }

    private void changeSelectedEventStatus(EventStatus newStatus) {
        Event selected = eventsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiHelper.showErrorBanner(eventsBanner, "Select an event first.");
            return;
        }
        if (newStatus == EventStatus.CANCELLED && !UiHelper.confirmAction(
                "Cancel Event", "Cancel '" + selected.getTitle() + "'? This cannot be undone.")) {
            return;
        }
        try {
            eventManager.changeEventStatus(selected.getEventId(), newStatus);
            refreshEventsTable();
            String bannerMsg = newStatus == EventStatus.PUBLISHED
                    ? "Event Announced Successfully: '" + selected.getTitle() + "'."
                    : "Event '" + selected.getTitle() + "' status updated to " + UiHelper.formatEventStatus(newStatus) + ".";
            UiHelper.showSuccessBanner(eventsBanner, bannerMsg);
        } catch (SQLException | IllegalArgumentException | IllegalStateException | SecurityException ex) {
            UiHelper.showErrorBanner(eventsBanner, ErrorHandler.toUserMessage(ex, "Updating event status"));
        }
    }

    private void deleteSelectedTicket() {
        Event selectedEvent = eventsTable.getSelectionModel().getSelectedItem();
        TicketType selectedTicket = ticketTable.getSelectionModel().getSelectedItem();
        if (selectedEvent == null || selectedTicket == null) {
            UiHelper.showErrorBanner(ticketBanner, "Select an event and a ticket type to delete.");
            return;
        }
        if (!UiHelper.confirmAction("Delete Ticket Type",
                "Delete ticket type '" + selectedTicket.getTicketName() + "'?")) {
            return;
        }
        try {
            ticketTypeManager.deleteTicketType(selectedTicket.getTicketTypeId(), selectedEvent.getEventId());
            refreshTicketsForEvent(selectedEvent);
            UiHelper.showSuccessBanner(ticketBanner, "Ticket type '" + selectedTicket.getTicketName() + "' deleted.");
        } catch (SQLException | IllegalArgumentException | IllegalStateException | SecurityException ex) {
            UiHelper.showErrorBanner(ticketBanner, ErrorHandler.toUserMessage(ex, "Deleting ticket type"));
        }
    }

    private void refreshTicketsForEvent(Event event) {
        clearTicketForm();
        if (event == null) {
            ticketHeaderLabel.setText("Ticket Types (Select an event above)");
            ticketTable.getItems().clear();
            return;
        }
        ticketHeaderLabel.setText("Ticket Types for: " + event.getTitle() + " (#" + event.getEventId() + ")");
        try {
            ticketTable.setItems(FXCollections.observableArrayList(
                    ticketTypeManager.getTicketTypesForEvent(event.getEventId())));
        } catch (SQLException ex) {
            UiHelper.showErrorBanner(ticketBanner, ErrorHandler.toUserMessage(ex, "Loading ticket types"));
        }
    }

    private void loadSelectedTicket() {
        TicketType selected = ticketTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiHelper.showErrorBanner(ticketBanner, "Select a ticket type to edit.");
            return;
        }
        UiHelper.clearBanner(ticketBanner);
        editingTicket = selected;
        ticketNameField.setText(selected.getTicketName());
        ticketDescField.setText(selected.getDescription() != null ? selected.getDescription() : "");
        ticketPriceField.setText(selected.getPrice().toPlainString());
        ticketCapField.setText(String.valueOf(selected.getTicketCapacity()));
        saveTicketBtn.setText("Save Ticket Changes");
    }

    private void saveTicketType() {
        UiHelper.clearBanner(ticketBanner);
        Event selectedEvent = eventsTable.getSelectionModel().getSelectedItem();
        if (selectedEvent == null) {
            UiHelper.showErrorBanner(ticketBanner, "Select an event in the table above first.");
            return;
        }
        try {
            String name = ValidationUtil.requireText(ticketNameField.getText(), "Ticket name", 50);
            String desc = ValidationUtil.trimMax(ticketDescField.getText(), 255, "Ticket description");
            BigDecimal price = ValidationUtil.parseNonNegativeMoney(ticketPriceField.getText(), "Ticket price");
            int cap = ValidationUtil.parsePositiveInt(ticketCapField.getText(), "Ticket capacity", selectedEvent.getCapacity());

            if (editingTicket == null) {
                TicketType t = new TicketType(selectedEvent.getEventId(), name, desc, price, cap);
                ticketTypeManager.createTicketType(t);
                refreshTicketsForEvent(selectedEvent);
                UiHelper.showSuccessBanner(ticketBanner, "Ticket type '" + name + "' added successfully.");
            } else {
                editingTicket.setTicketName(name);
                editingTicket.setDescription(desc);
                editingTicket.setPrice(price);
                editingTicket.setTicketCapacity(cap);
                ticketTypeManager.updateTicketType(editingTicket);
                refreshTicketsForEvent(selectedEvent);
                UiHelper.showSuccessBanner(ticketBanner, "Ticket type '" + name + "' updated successfully.");
            }
        } catch (IllegalArgumentException | IllegalStateException | SecurityException | SQLException ex) {
            UiHelper.showErrorBanner(ticketBanner, ErrorHandler.toUserMessage(ex, "Saving ticket type"));
        }
    }

    private void clearTicketForm() {
        editingTicket = null;
        UiHelper.clearBanner(ticketBanner);
        ticketNameField.clear();
        ticketDescField.clear();
        ticketPriceField.clear();
        ticketCapField.clear();
        saveTicketBtn.setText("Add Ticket Type");
    }

    // SAVE BUTTONS
    private HBox createActionButtons() {
        styleSecondaryButton(draftButton);
        stylePrimaryButton(publishButton);
        styleSecondaryButton(newEventButton);

        draftButton.setOnAction(event -> saveEvent(
                editingEvent != null ? editingEvent.getEventStatus() : EventStatus.DRAFT));
        publishButton.setOnAction(event -> saveEvent(EventStatus.PUBLISHED));
        newEventButton.setOnAction(event -> clearForm());

        HBox buttons = new HBox(12, draftButton, publishButton, newEventButton);
        buttons.setPadding(new Insets(0, 0, 10, 0));
        return buttons;
    }

    // CREATE OR UPDATE EVENT (preserves entered fields when validation or DB fails)
    private void saveEvent(EventStatus status) {
        UiHelper.clearBanner(eventFormBanner);
        try {
            String title = ValidationUtil.requireText(titleField.getText(), "Event title", 150);
            String category = ValidationUtil.requireText(categoryBox.getValue(), "Event category", 80);
            String description = ValidationUtil.trimMax(descriptionArea.getText(), 5000, "Description");

            if (startDatePicker.getValue() == null
                    || endDatePicker.getValue() == null
                    || deadlineDatePicker.getValue() == null) {
                throw new IllegalArgumentException("Start date, end date, and registration deadline are required.");
            }

            LocalTime startTime = ValidationUtil.parseTime(startTimeField.getText(), "Start time");
            LocalTime endTime = ValidationUtil.parseTime(endTimeField.getText(), "End time");
            LocalTime deadlineTime = ValidationUtil.parseTime(deadlineTimeField.getText(), "Registration deadline time");
            int capacity = ValidationUtil.parsePositiveInt(capacityField.getText(), "Maximum event capacity", 100000);

            LocalDateTime start = LocalDateTime.of(startDatePicker.getValue(), startTime);
            LocalDateTime end = LocalDateTime.of(endDatePicker.getValue(), endTime);
            LocalDateTime deadline = LocalDateTime.of(deadlineDatePicker.getValue(), deadlineTime);

            List<Long> selectedLocationIds = new ArrayList<>();
            for (CampusLocation location : locationList.getSelectionModel().getSelectedItems()) {
                selectedLocationIds.add(location.getLocationId());
            }
            if (selectedLocationIds.isEmpty()) {
                throw new IllegalArgumentException("Please select at least one SIT campus location.");
            }

            if (editingEvent == null) {
                Event event = new Event(
                        organizerId,
                        title,
                        description,
                        category,
                        start,
                        end,
                        deadline,
                        capacity
                );
                event.setLocationIds(selectedLocationIds);
                event.setEventStatus(status);
                eventManager.createEvent(event);

                long createdEventId = event.getEventId();
                clearForm();
                refreshEventsTable();
                String statusLabel = UiHelper.formatEventStatus(status);
                String bannerMsg = status == EventStatus.PUBLISHED
                        ? "Event Announced Successfully (#" + createdEventId + ")."
                        : "Event saved successfully (#" + createdEventId + ", status: " + statusLabel + ").";
                String alertMsg = status == EventStatus.PUBLISHED
                        ? "Event Announced Successfully!\nEvent ID: " + createdEventId
                        : "Event saved successfully!\nEvent ID: " + createdEventId + "\nStatus: " + statusLabel;
                UiHelper.showSuccessBanner(eventFormBanner, bannerMsg);
                showAlert(Alert.AlertType.INFORMATION, alertMsg);
            } else {
                long updatedId = editingEvent.getEventId();
                editingEvent.setTitle(title);
                editingEvent.setDescription(description);
                editingEvent.setCategory(category);
                editingEvent.setStartDateTime(start);
                editingEvent.setEndDateTime(end);
                editingEvent.setRegistrationDeadline(deadline);
                editingEvent.setCapacity(capacity);
                editingEvent.setLocationIds(selectedLocationIds);
                editingEvent.setEventStatus(status);
                eventManager.updateEvent(editingEvent);

                clearForm();
                refreshEventsTable();
                String statusLabel = UiHelper.formatEventStatus(status);
                String bannerMsg = status == EventStatus.PUBLISHED
                        ? "Event #" + updatedId + " announced successfully."
                        : "Event #" + updatedId + " updated successfully (status: " + statusLabel + ").";
                String alertMsg = status == EventStatus.PUBLISHED
                        ? "Event #" + updatedId + " announced successfully!\nStatus: " + statusLabel
                        : "Event #" + updatedId + " updated successfully!\nStatus: " + statusLabel;
                UiHelper.showSuccessBanner(eventFormBanner, bannerMsg);
                showAlert(Alert.AlertType.INFORMATION, alertMsg);
            }
        } catch (IllegalArgumentException | IllegalStateException | SecurityException | SQLException ex) {
            UiHelper.showErrorBanner(eventFormBanner, ErrorHandler.toUserMessage(ex, "Saving event"));
        }
    }

    // RESET FORM
    private void clearForm() {
        editingEvent = null;
        UiHelper.clearBanner(eventFormBanner);
        formHeadingLabel.setText("Create New Event");
        draftButton.setText("Save as Draft");
        publishButton.setText("Announce Event");

        titleField.clear();
        descriptionArea.clear();
        capacityField.clear();
        categoryBox.setValue(null);

        startDatePicker.setValue(null);
        endDatePicker.setValue(null);
        deadlineDatePicker.setValue(null);

        startTimeField.clear();
        endTimeField.clear();
        deadlineTimeField.clear();
        locationList.getSelectionModel().clearSelection();
    }

    // UI HELPERS
    private VBox createField(String labelText, Control input) {
        Label label = new Label(labelText);
        label.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: " + TEXT + ";");
        VBox field = new VBox(7, label, input);
        HBox.setHgrow(field, Priority.ALWAYS);
        return field;
    }

    private Label sectionHeading(String text) {
        Label label = new Label(text);
        label.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: " + TEXT + ";");
        return label;
    }

    private Region separator() {
        Region line = new Region();
        line.setPrefHeight(1);
        line.setMaxHeight(1);
        line.setStyle("-fx-background-color: " + BORDER + ";");
        return line;
    }

    private void styleInput(Control input) {
        input.setStyle(
                "-fx-background-color: white;"
                        + "-fx-border-color: #BBBBBB;"
                        + "-fx-border-radius: 0;"
                        + "-fx-background-radius: 0;"
                        + "-fx-padding: 8;"
                        + "-fx-font-size: 13px;"
        );
        input.setPrefHeight(38);
        input.setMaxWidth(Double.MAX_VALUE);
    }

    private void stylePrimaryButton(Button button) {
        button.setPrefHeight(38);
        button.setStyle(
                "-fx-background-color: " + ORANGE + ";"
                        + "-fx-text-fill: white;"
                        + "-fx-font-weight: bold;"
                        + "-fx-background-radius: 0;"
                        + "-fx-cursor: hand;"
        );
    }

    private void styleSecondaryButton(Button button) {
        button.setPrefHeight(38);
        button.setStyle(
                "-fx-background-color: white;"
                        + "-fx-text-fill: " + TEXT + ";"
                        + "-fx-border-color: #BBBBBB;"
                        + "-fx-background-radius: 0;"
                        + "-fx-border-radius: 0;"
                        + "-fx-cursor: hand;"
        );
    }

    private void showAlert(Alert.AlertType type, String message) {
        Alert alert = new Alert(type);
        alert.setTitle("SIT Event Management");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
