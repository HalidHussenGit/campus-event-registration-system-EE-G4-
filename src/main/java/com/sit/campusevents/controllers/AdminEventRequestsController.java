package com.sit.campusevents.controllers;

import com.sit.campusevents.dao.EventRequestDAO.RequestCounts;
import com.sit.campusevents.models.DeclineReason;
import com.sit.campusevents.models.Event;
import com.sit.campusevents.models.EventOrganizer;
import com.sit.campusevents.models.EventRequest;
import com.sit.campusevents.models.EventRequestHistory;
import com.sit.campusevents.models.Person;
import com.sit.campusevents.models.RequestStatus;
import com.sit.campusevents.services.EventManager;
import com.sit.campusevents.services.EventOrganizerService;
import com.sit.campusevents.services.EventRequestService;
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
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.sql.SQLException;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Super Admin panel for reviewing event creation requests and managing event organizers.
 */
public class AdminEventRequestsController {

    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final EventRequestService requestService = new EventRequestService();
    private final EventOrganizerService organizerService = new EventOrganizerService();
    private final EventManager eventManager = new EventManager();

    private final ScrollPane root = new ScrollPane();
    private final HBox countsRow = new HBox(12);
    private final ComboBox<String> statusFilterBox = new ComboBox<>();
    private final TextField searchField = new TextField();
    private final TableView<EventRequest> requestsTable = new TableView<>();

    private final TextArea detailArea = new TextArea();
    private final TableView<EventRequestHistory> historyTable = new TableView<>();
    private final TextArea reviewCommentsArea = new TextArea();
    private final ComboBox<DeclineReason> declineReasonBox = new ComboBox<>();
    private final TextField customDeclineField = new TextField();

    private final ComboBox<EventOption> organizerEventBox = new ComboBox<>();
    private final ComboBox<UserOption> assignableUserBox = new ComboBox<>();
    private final TableView<EventOrganizer> organizersTable = new TableView<>();

    private record EventOption(long eventId, String label) {
        @Override
        public String toString() {
            return label;
        }
    }

    private record UserOption(long userId, String label) {
        @Override
        public String toString() {
            return label;
        }
    }

    public AdminEventRequestsController() {
        VBox page = new VBox(20);
        page.setPadding(new Insets(30));
        page.setStyle("-fx-background-color: " + UiHelper.BACKGROUND + ";");

        Label heading = new Label("Event Creation Requests & Organizers");
        heading.setStyle("-fx-font-size: 25px; -fx-font-weight: bold; -fx-text-fill: " + UiHelper.TEXT + ";");
        Label subtitle = new Label("Review submitted event proposals, record decisions, and assign or revoke event organizers.");
        subtitle.setStyle("-fx-font-size: 13px; -fx-text-fill: " + UiHelper.MUTED + ";");

        page.getChildren().addAll(
                new VBox(6, heading, subtitle),
                countsRow,
                buildRequestsListCard(),
                buildReviewDetailCard(),
                buildOrganizerManagementCard()
        );

        root.setContent(page);
        root.setFitToWidth(true);
        root.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        root.setStyle("-fx-background: " + UiHelper.BACKGROUND + "; -fx-background-color: " + UiHelper.BACKGROUND + ";");

        loadInitialData();
    }

    public Parent getView() {
        return root;
    }

    private VBox buildRequestsListCard() {
        VBox card = UiHelper.createCard();
        card.setPadding(new Insets(20));

        statusFilterBox.setItems(FXCollections.observableArrayList(
                "ALL", "PENDING", "REVISION_REQUESTED", "APPROVED", "DECLINED"));
        statusFilterBox.setValue("ALL");
        statusFilterBox.setPrefWidth(175);
        UiHelper.styleInput(statusFilterBox);
        statusFilterBox.setOnAction(e -> refreshRequests());

        searchField.setPromptText("Search title, requester, email, or category...");
        searchField.setPrefWidth(280);
        UiHelper.styleInput(searchField);
        searchField.setOnAction(e -> refreshRequests());

        Button searchBtn = new Button("Search");
        UiHelper.styleSecondaryButton(searchBtn);
        searchBtn.setOnAction(e -> refreshRequests());

        Button refreshBtn = new Button("Refresh");
        UiHelper.stylePrimaryButton(refreshBtn);
        refreshBtn.setOnAction(e -> loadInitialData());

        HBox toolbar = new HBox(10, statusFilterBox, searchField, searchBtn, refreshBtn);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        TableColumn<EventRequest, String> idCol = new TableColumn<>("ID");
        idCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(String.valueOf(c.getValue().getRequestId())));
        idCol.setPrefWidth(50);

        TableColumn<EventRequest, String> titleCol = new TableColumn<>("Title");
        titleCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getTitle()));
        titleCol.setPrefWidth(180);

        TableColumn<EventRequest, String> reqCol = new TableColumn<>("Requester");
        reqCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().getRequesterName() + " (" + c.getValue().getRequesterEmail() + ")"));
        reqCol.setPrefWidth(210);

        TableColumn<EventRequest, String> catCol = new TableColumn<>("Category");
        catCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getCategory()));
        catCol.setPrefWidth(95);

        TableColumn<EventRequest, String> dateCol = new TableColumn<>("Event Date");
        dateCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getStartDateTime().format(DT_FMT)));
        dateCol.setPrefWidth(125);

        TableColumn<EventRequest, String> venueCol = new TableColumn<>("Venue");
        venueCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().getLocationName() != null ? c.getValue().getLocationName() : "-"));
        venueCol.setPrefWidth(155);

        TableColumn<EventRequest, String> subCol = new TableColumn<>("Submitted");
        subCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().getSubmittedAt() != null ? c.getValue().getSubmittedAt().format(DT_FMT) : ""));
        subCol.setPrefWidth(125);

        TableColumn<EventRequest, String> stCol = new TableColumn<>("Status");
        stCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getRequestStatus().name()));
        stCol.setPrefWidth(130);

        requestsTable.getColumns().addAll(List.of(idCol, titleCol, reqCol, catCol, dateCol, venueCol, subCol, stCol));
        requestsTable.setPrefHeight(220);
        requestsTable.setPlaceholder(new Label("No event creation requests found."));
        requestsTable.getSelectionModel().selectedItemProperty().addListener((obs, o, n) -> showRequestDetail(n));

        card.getChildren().addAll(UiHelper.sectionHeading("Submitted Requests"), toolbar, requestsTable);
        return card;
    }

    private VBox buildReviewDetailCard() {
        VBox card = UiHelper.createCard();
        card.setPadding(new Insets(20));

        detailArea.setEditable(false);
        detailArea.setWrapText(true);
        detailArea.setPrefHeight(175);
        UiHelper.styleInput(detailArea);

        TableColumn<EventRequestHistory, String> timeCol = new TableColumn<>("Time");
        timeCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().getCreatedAt() != null ? c.getValue().getCreatedAt().format(DT_FMT) : ""));
        timeCol.setPrefWidth(135);

        TableColumn<EventRequestHistory, String> actorCol = new TableColumn<>("Actor");
        actorCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getActorName()));
        actorCol.setPrefWidth(145);

        TableColumn<EventRequestHistory, String> actCol = new TableColumn<>("Action");
        actCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getActionType().name()));
        actCol.setPrefWidth(155);

        TableColumn<EventRequestHistory, String> noteCol = new TableColumn<>("Comments");
        noteCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().getComments() != null ? c.getValue().getComments() : ""));
        noteCol.setPrefWidth(420);

        historyTable.getColumns().addAll(List.of(timeCol, actorCol, actCol, noteCol));
        historyTable.setPrefHeight(140);

        reviewCommentsArea.setPromptText("Reviewer comments (required for Revision Requested, optional for Approve/Decline)");
        reviewCommentsArea.setPrefRowCount(2);
        reviewCommentsArea.setWrapText(true);
        UiHelper.styleInput(reviewCommentsArea);

        declineReasonBox.setPromptText("Select decline reason");
        UiHelper.styleInput(declineReasonBox);

        customDeclineField.setPromptText("Custom decline reason (required if 'Other')");
        UiHelper.styleInput(customDeclineField);

        Button approveBtn = new Button("Approve Request");
        UiHelper.stylePrimaryButton(approveBtn);
        approveBtn.setOnAction(e -> handleApprove());

        Button reviseBtn = new Button("Request Revision");
        UiHelper.styleSecondaryButton(reviseBtn);
        reviseBtn.setOnAction(e -> handleRevision());

        Button declineBtn = new Button("Decline Request");
        UiHelper.styleSecondaryButton(declineBtn);
        declineBtn.setOnAction(e -> handleDecline());

        HBox declineRow = new HBox(12,
                UiHelper.createField("Decline Reason", declineReasonBox),
                UiHelper.createField("Custom Reason", customDeclineField));
        HBox.setHgrow(declineRow.getChildren().get(0), Priority.ALWAYS);
        HBox.setHgrow(declineRow.getChildren().get(1), Priority.ALWAYS);

        HBox actionRow = new HBox(12, approveBtn, reviseBtn, declineBtn);
        card.getChildren().addAll(
                UiHelper.sectionHeading("Request Details, History & Review Decision"),
                detailArea,
                historyTable,
                UiHelper.createField("Review Comments", reviewCommentsArea),
                declineRow,
                actionRow
        );
        return card;
    }

    private VBox buildOrganizerManagementCard() {
        VBox card = UiHelper.createCard();
        card.setPadding(new Insets(20));

        organizerEventBox.setPrefWidth(270);
        organizerEventBox.setPromptText("Select event");
        UiHelper.styleInput(organizerEventBox);
        organizerEventBox.setOnAction(e -> refreshEventOrganizers());

        assignableUserBox.setPrefWidth(270);
        assignableUserBox.setPromptText("Select user to assign/reassign");
        UiHelper.styleInput(assignableUserBox);

        Button assignBtn = new Button("Assign Organizer");
        UiHelper.stylePrimaryButton(assignBtn);
        assignBtn.setOnAction(e -> handleAssignOrganizer());

        Button revokeBtn = new Button("Revoke Selected");
        UiHelper.styleSecondaryButton(revokeBtn);
        revokeBtn.setOnAction(e -> handleRevokeOrganizer());

        Button reassignBtn = new Button("Reassign Selected -> User");
        UiHelper.styleSecondaryButton(reassignBtn);
        reassignBtn.setOnAction(e -> handleReassignOrganizer());

        HBox controls = new HBox(10, organizerEventBox, assignableUserBox, assignBtn, revokeBtn, reassignBtn);
        controls.setAlignment(Pos.CENTER_LEFT);

        TableColumn<EventOrganizer, String> uCol = new TableColumn<>("User");
        uCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getUserName()));
        uCol.setPrefWidth(160);

        TableColumn<EventOrganizer, String> eCol = new TableColumn<>("Email");
        eCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getUserEmail()));
        eCol.setPrefWidth(190);

        TableColumn<EventOrganizer, String> byCol = new TableColumn<>("Assigned By");
        byCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getAssignedByName()));
        byCol.setPrefWidth(140);

        TableColumn<EventOrganizer, String> atCol = new TableColumn<>("Assigned At");
        atCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                c.getValue().getAssignedAt() != null ? c.getValue().getAssignedAt().format(DT_FMT) : ""));
        atCol.setPrefWidth(130);

        TableColumn<EventOrganizer, String> stCol = new TableColumn<>("Status");
        stCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().isActive() ? "ACTIVE" : "REVOKED"));
        stCol.setPrefWidth(95);

        organizersTable.getColumns().addAll(List.of(uCol, eCol, byCol, atCol, stCol));
        organizersTable.setPrefHeight(160);
        organizersTable.setPlaceholder(new Label("No organizers assigned to this event."));

        card.getChildren().addAll(UiHelper.sectionHeading("Event Organizer Assignments"), controls, organizersTable);
        return card;
    }

    private void loadInitialData() {
        try {
            RequestCounts counts = requestService.getAdminRequestCounts();
            countsRow.getChildren().setAll(
                    metricCard("Total Requests", String.valueOf(counts.total())),
                    metricCard("Pending", String.valueOf(counts.pending())),
                    metricCard("Approved", String.valueOf(counts.approved())),
                    metricCard("Declined", String.valueOf(counts.declined())),
                    metricCard("Revision Requested", String.valueOf(counts.revisionRequested()))
            );
            declineReasonBox.setItems(FXCollections.observableArrayList(requestService.getActiveDeclineReasons()));

            List<EventOption> evOpts = eventManager.getAllEvents().stream()
                    .map(ev -> new EventOption(ev.getEventId(), ev.getTitle() + " (#" + ev.getEventId() + ")"))
                    .toList();
            organizerEventBox.setItems(FXCollections.observableArrayList(evOpts));
            if (!evOpts.isEmpty() && organizerEventBox.getValue() == null) {
                organizerEventBox.setValue(evOpts.get(0));
            }

            List<UserOption> userOpts = organizerService.listAssignableUsers().stream()
                    .map(u -> new UserOption(u.getUserId(), u.getFullName() + " <" + u.getEmail() + ">"))
                    .toList();
            assignableUserBox.setItems(FXCollections.observableArrayList(userOpts));

            refreshRequests();
            refreshEventOrganizers();
        } catch (SQLException | SecurityException ex) {
            if (isMissingTable(ex)) {
                requestsTable.setItems(FXCollections.observableArrayList());
                String msg = "Event Request tables are not yet initialized. Ask a MySQL administrator to apply database/migrations/002_event_requests_and_organizers.sql.";
                requestsTable.setPlaceholder(new Label(msg));
                detailArea.setText(msg);
            } else {
                UiHelper.showAlert(Alert.AlertType.ERROR, "Admin Requests", ex.getMessage());
            }
        }
    }

    private void refreshRequests() {
        try {
            String st = statusFilterBox.getValue();
            RequestStatus filter = (st == null || "ALL".equals(st)) ? null : RequestStatus.valueOf(st);
            List<EventRequest> list = requestService.getAdminRequests(filter, searchField.getText());
            requestsTable.setItems(FXCollections.observableArrayList(list));
            if (!list.isEmpty()) {
                requestsTable.getSelectionModel().selectFirst();
            } else {
                showRequestDetail(null);
            }
        } catch (SQLException | SecurityException ex) {
            if (isMissingTable(ex)) {
                requestsTable.setItems(FXCollections.observableArrayList());
                requestsTable.setPlaceholder(new Label("Event Request tables are not yet initialized (run migration 002)."));
            } else {
                UiHelper.showAlert(Alert.AlertType.ERROR, "Admin Requests", ex.getMessage());
            }
        }
    }

    private static boolean isMissingTable(Exception ex) {
        return ex instanceof SQLException sqlEx
                && (sqlEx.getErrorCode() == 1146 || "42S02".equals(sqlEx.getSQLState()));
    }

    private void showRequestDetail(EventRequest req) {
        if (req == null) {
            detailArea.clear();
            historyTable.getItems().clear();
            return;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("Request #").append(req.getRequestId()).append(" — ").append(req.getTitle())
                .append(" [").append(req.getRequestStatus()).append("]\n");
        sb.append("Requester: ").append(req.getRequesterName()).append(" <").append(req.getRequesterEmail()).append(">");
        if (req.getRequesterContact() != null) sb.append(" | Contact: ").append(req.getRequesterContact());
        sb.append("\nCategory: ").append(req.getCategory()).append(" | Type: ").append(req.getEventType())
                .append(" | Audience: ").append(req.getTargetAudience())
                .append(" | Expected: ").append(req.getExpectedParticipants()).append("\n");
        sb.append("Schedule: ").append(req.getStartDateTime().format(DT_FMT))
                .append(" to ").append(req.getEndDateTime().format(DT_FMT))
                .append(" | Venue: ").append(req.getLocationName()).append("\n");
        sb.append("Description: ").append(req.getDescription())
                .append("\nObjectives: ").append(req.getObjectives());
        if (req.getEquipmentNeeds() != null) sb.append("\nEquipment: ").append(req.getEquipmentNeeds());
        if (req.getTechnicalNeeds() != null) sb.append("\nTechnical: ").append(req.getTechnicalNeeds());
        if (req.getSpecialArrangements() != null) sb.append("\nArrangements: ").append(req.getSpecialArrangements());
        if (!req.getFormattedDeclineReason().isEmpty()) sb.append("\nDecline Reason: ").append(req.getFormattedDeclineReason());
        if (req.getResultingEventId() != null) {
            sb.append("\nResulting Draft/Event ID: #").append(req.getResultingEventId());
            organizerEventBox.getItems().stream()
                    .filter(o -> o.eventId() == req.getResultingEventId())
                    .findFirst()
                    .ifPresent(organizerEventBox::setValue);
        }
        detailArea.setText(sb.toString());

        try {
            historyTable.setItems(FXCollections.observableArrayList(
                    requestService.getRequestHistory(req.getRequestId())));
        } catch (SQLException | SecurityException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "Request History", ex.getMessage());
        }
    }

    private void handleApprove() {
        EventRequest selected = requestsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiHelper.showAlert(Alert.AlertType.WARNING, "Approve Request", "Select a request first.");
            return;
        }
        if (!UiHelper.confirmAction("Approve Request",
                "Approve '" + selected.getTitle() + "' and create a draft event assigned to " + selected.getRequesterName() + "?")) {
            return;
        }
        try {
            EventRequest approved = requestService.approveRequest(selected.getRequestId(), reviewCommentsArea.getText());
            reviewCommentsArea.clear();
            UiHelper.showAlert(Alert.AlertType.INFORMATION, "Request Approved",
                    "Created draft event #" + approved.getResultingEventId() + " and assigned organizer.");
            loadInitialData();
        } catch (SQLException | IllegalArgumentException | IllegalStateException | SecurityException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "Approve Failed", ex.getMessage());
        }
    }

    private void handleRevision() {
        EventRequest selected = requestsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            UiHelper.showAlert(Alert.AlertType.WARNING, "Request Revision", "Select a request first.");
            return;
        }
        if (!UiHelper.confirmAction("Request Revision",
                "Send '" + selected.getTitle() + "' back for revision?")) {
            return;
        }
        try {
            requestService.requestRevision(selected.getRequestId(), reviewCommentsArea.getText());
            reviewCommentsArea.clear();
            UiHelper.showAlert(Alert.AlertType.INFORMATION, "Revision Requested", "Feedback sent to requester.");
            loadInitialData();
        } catch (SQLException | IllegalArgumentException | IllegalStateException | SecurityException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "Revision Failed", ex.getMessage());
        }
    }

    private void handleDecline() {
        EventRequest selected = requestsTable.getSelectionModel().getSelectedItem();
        DeclineReason reason = declineReasonBox.getValue();
        if (selected == null) {
            UiHelper.showAlert(Alert.AlertType.WARNING, "Decline Request", "Select a request first.");
            return;
        }
        if (reason == null) {
            UiHelper.showAlert(Alert.AlertType.WARNING, "Decline Request", "Select a decline reason.");
            return;
        }
        if (!UiHelper.confirmAction("Decline Request",
                "Decline '" + selected.getTitle() + "' for reason: " + reason.getReasonLabel() + "?")) {
            return;
        }
        try {
            requestService.declineRequest(
                    selected.getRequestId(),
                    reason.getReasonId(),
                    customDeclineField.getText(),
                    reviewCommentsArea.getText()
            );
            reviewCommentsArea.clear();
            customDeclineField.clear();
            UiHelper.showAlert(Alert.AlertType.INFORMATION, "Request Declined", "Request declined.");
            loadInitialData();
        } catch (SQLException | IllegalArgumentException | IllegalStateException | SecurityException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "Decline Failed", ex.getMessage());
        }
    }

    private void refreshEventOrganizers() {
        EventOption ev = organizerEventBox.getValue();
        if (ev == null) {
            organizersTable.getItems().clear();
            return;
        }
        try {
            organizersTable.setItems(FXCollections.observableArrayList(
                    organizerService.getEventOrganizers(ev.eventId())));
        } catch (SQLException | SecurityException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "Organizers", ex.getMessage());
        }
    }

    private void handleAssignOrganizer() {
        EventOption ev = organizerEventBox.getValue();
        UserOption user = assignableUserBox.getValue();
        if (ev == null || user == null) {
            UiHelper.showAlert(Alert.AlertType.WARNING, "Assign Organizer", "Select both an event and a user.");
            return;
        }
        try {
            organizerService.assignOrganizer(ev.eventId(), user.userId());
            refreshEventOrganizers();
        } catch (SQLException | IllegalArgumentException | IllegalStateException | SecurityException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "Assign Failed", ex.getMessage());
        }
    }

    private void handleRevokeOrganizer() {
        EventOption ev = organizerEventBox.getValue();
        EventOrganizer sel = organizersTable.getSelectionModel().getSelectedItem();
        if (ev == null || sel == null || !sel.isActive()) {
            UiHelper.showAlert(Alert.AlertType.WARNING, "Revoke Organizer", "Select an active organizer row.");
            return;
        }
        if (!UiHelper.confirmAction("Revoke Organizer",
                "Revoke organizer access for " + sel.getUserName() + " on this event?")) {
            return;
        }
        try {
            organizerService.revokeOrganizer(ev.eventId(), sel.getUserId());
            refreshEventOrganizers();
        } catch (SQLException | SecurityException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "Revoke Failed", ex.getMessage());
        }
    }

    private void handleReassignOrganizer() {
        EventOption ev = organizerEventBox.getValue();
        EventOrganizer sel = organizersTable.getSelectionModel().getSelectedItem();
        UserOption newUser = assignableUserBox.getValue();
        if (ev == null || sel == null || !sel.isActive() || newUser == null) {
            UiHelper.showAlert(Alert.AlertType.WARNING, "Reassign Organizer",
                    "Select an active organizer row and a new target user.");
            return;
        }
        if (!UiHelper.confirmAction("Reassign Organizer",
                "Replace " + sel.getUserName() + " with " + newUser.label() + "?")) {
            return;
        }
        try {
            organizerService.reassignOrganizer(ev.eventId(), sel.getUserId(), newUser.userId());
            refreshEventOrganizers();
        } catch (SQLException | IllegalArgumentException | IllegalStateException | SecurityException ex) {
            UiHelper.showAlert(Alert.AlertType.ERROR, "Reassign Failed", ex.getMessage());
        }
    }

    private VBox metricCard(String title, String value) {
        VBox card = new VBox(6);
        card.setPadding(new Insets(14));
        card.setMaxWidth(Double.MAX_VALUE);
        card.setStyle("-fx-background-color: white; -fx-border-color: " + UiHelper.BORDER + ";");
        HBox.setHgrow(card, Priority.ALWAYS);

        Region accent = new Region();
        accent.setPrefHeight(3);
        accent.setMaxHeight(3);
        accent.setStyle("-fx-background-color: " + UiHelper.ORANGE + ";");

        Label t = new Label(title);
        t.setStyle("-fx-text-fill: " + UiHelper.MUTED + "; -fx-font-size: 11px;");
        Label v = new Label(value);
        v.setStyle("-fx-text-fill: " + UiHelper.TEXT + "; -fx-font-size: 22px; -fx-font-weight: bold;");

        card.getChildren().addAll(accent, t, v);
        return card;
    }
}
