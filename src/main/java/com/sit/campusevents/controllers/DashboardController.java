
package com.sit.campusevents.controllers;

import com.sit.campusevents.dao.DashboardDAO;
import com.sit.campusevents.dao.DashboardDAO.DashboardEventRow;
import com.sit.campusevents.utils.AppNavigator;
import com.sit.campusevents.utils.ErrorHandler;
import com.sit.campusevents.utils.UiHelper;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.sql.SQLException;
import java.time.format.DateTimeFormatter;
import java.util.List;

public class DashboardController {

    private static final String ORANGE = "#E65B35";
    private static final String DARK_ORANGE = "#C74726";
    private static final String TEXT = "#292929";
    private static final String MUTED = "#777777";
    private static final String BORDER = "#DDDDDD";
    private static final String BACKGROUND = "#F5F5F5";

    private final BorderPane root = new BorderPane();
    private final DashboardDAO dashboardDAO = new DashboardDAO();
    private final long organizerId;
    private final Runnable onLogout;

    public DashboardController(long organizerId) {
        this(organizerId, AppNavigator::logoutToLogin);
    }

    public DashboardController(long organizerId, Runnable onLogout) {
        this.organizerId = organizerId;
        this.onLogout = onLogout;

        root.setStyle(
                "-fx-background-color: #F5F5F5;"
        );

        root.setLeft(createSidebar());
        root.setCenter(createDashboardContent());
    }

    public Parent getView() {
        return root;
    }

    // ADMIN SIDEBAR
    private VBox createSidebar() {

        VBox sidebar = new VBox(18);

        sidebar.setPrefWidth(215);
        sidebar.setPadding(new Insets(25, 15, 20, 15));

        sidebar.setStyle(
                "-fx-background-color: white;" +
                "-fx-border-color: transparent " + BORDER +
                " transparent transparent;"
        );

        Label logo = new Label("SIT EVENTS");
        logo.setStyle(
                "-fx-text-fill: " + ORANGE + ";" +
                "-fx-font-size: 23px;" +
                "-fx-font-weight: bold;"
        );

        Label subtitle = new Label(
                "CAMPUS EVENT MANAGEMENT"
        );

        subtitle.setStyle(
                "-fx-text-fill: " + MUTED + ";" +
                "-fx-font-size: 10px;"
        );

        VBox branding = new VBox(5, logo, subtitle);

        Region separator = new Region();
        separator.setPrefHeight(1);
        separator.setMaxHeight(1);
        separator.setStyle(
                "-fx-background-color: " + BORDER + ";"
        );

        Label menuTitle = new Label("ADMINISTRATION");

        menuTitle.setStyle(
                "-fx-text-fill: " + MUTED + ";" +
                "-fx-font-size: 11px;" +
                "-fx-font-weight: bold;"
        );

        VBox navigation = new VBox(5);

        String[] menuItems = {
                "Dashboard",
                "Event Requests",
                "Events",
                "SIT Venues",
                "Registrations",
                "Special Guests",
                "Attendance",
                "Reports"
        };

        java.util.function.Consumer<String> highlightNav = itemTitle -> {
            for (javafx.scene.Node node : navigation.getChildren()) {
                if (node instanceof Button navButton) {
                    navButton.setStyle(itemTitle.equals(navButton.getText())
                            ? activeButtonStyle()
                            : inactiveButtonStyle());
                }
            }
        };

        java.util.function.BiConsumer<String, Long> navigateWithEvent = (target, eventId) -> {
            switch (target) {
                case "Registrations" -> {
                    highlightNav.accept("Registrations");
                    root.setCenter(new RegistrationController(organizerId, eventId).getView());
                }
                case "Attendance" -> {
                    highlightNav.accept("Attendance");
                    root.setCenter(new AttendanceController(organizerId, eventId).getView());
                }
                case "Reports" -> {
                    highlightNav.accept("Reports");
                    root.setCenter(new ReportsController(organizerId).getView());
                }
                default -> {
                    highlightNav.accept("Events");
                    root.setCenter(createEventsView(null));
                }
            }
        };

        for (String item : menuItems) {

            Button button = createNavigationButton(item);

            navigation.getChildren().add(button);

            if (item.equals("Dashboard")) {
                button.setStyle(activeButtonStyle());
            }
button.setOnAction(event -> {

    switch (item) {
        case "Dashboard" -> root.setCenter(createDashboardContent());
        case "Event Requests" -> root.setCenter(new AdminEventRequestsController().getView());
        case "Events" -> root.setCenter(new EventController(organizerId, navigateWithEvent).getView());
        case "SIT Venues" -> root.setCenter(new VenueController().getView());
        case "Registrations" -> root.setCenter(new RegistrationController(organizerId).getView());
        case "Special Guests" -> root.setCenter(new GuestController(organizerId).getView());
        case "Attendance" -> root.setCenter(new AttendanceController(organizerId).getView());
        case "Reports" -> root.setCenter(new ReportsController(organizerId).getView());
        default -> root.setCenter(createPlaceholder(item));
    }

    highlightNav.accept(item);
});
        }

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);

        Button logoutButton = new Button("Logout");
        logoutButton.setMaxWidth(Double.MAX_VALUE);
        UiHelper.styleSecondaryButton(logoutButton);
        logoutButton.setOnAction(e -> {
            if (onLogout != null) {
                onLogout.run();
            }
        });

        Label institution = new Label(
                "Shaggar Institute of Technology"
        );

        institution.setWrapText(true);
        institution.setStyle(
                "-fx-text-fill: " + MUTED + ";" +
                "-fx-font-size: 11px;"
        );

        sidebar.getChildren().addAll(
                branding,
                separator,
                menuTitle,
                navigation,
                spacer,
                logoutButton,
                institution
        );

        return sidebar;
    }

    private Button createNavigationButton(String text) {

        Button button = new Button(text);

        button.setMaxWidth(Double.MAX_VALUE);
        button.setPrefHeight(39);
        button.setAlignment(Pos.CENTER_LEFT);
        button.setPadding(new Insets(9, 12, 9, 12));

        button.setStyle(inactiveButtonStyle());

        return button;
    }

    private String activeButtonStyle() {

        return
                "-fx-background-color: #FFF0EA;" +
                "-fx-text-fill: " + DARK_ORANGE + ";" +
                "-fx-font-weight: bold;" +
                "-fx-border-color: transparent transparent transparent " +
                ORANGE + ";" +
                "-fx-border-width: 0 0 0 3;" +
                "-fx-background-radius: 0;" +
                "-fx-cursor: hand;";
    }

    private String inactiveButtonStyle() {

        return
                "-fx-background-color: transparent;" +
                "-fx-text-fill: " + TEXT + ";" +
                "-fx-font-size: 13px;" +
                "-fx-border-color: transparent;" +
                "-fx-background-radius: 0;" +
                "-fx-cursor: hand;";
    }

    // DASHBOARD CONTENT
    private VBox createDashboardContent() {

        VBox content = new VBox(22);

        content.setPadding(new Insets(30, 35, 30, 35));

        Label heading = new Label("Dashboard");

        heading.setStyle(
                "-fx-font-size: 25px;" +
                "-fx-font-weight: bold;" +
                "-fx-text-fill: " + TEXT + ";"
        );

        Label description = new Label(
                "Campus event administration and overview."
        );

        description.setStyle(
                "-fx-font-size: 13px;" +
                "-fx-text-fill: " + MUTED + ";"
        );

        VBox headingSection = new VBox(
                6,
                heading,
                description
        );

        Label databaseStatus = new Label();

        Button refreshButton = new Button("Refresh");
        UiHelper.styleSecondaryButton(refreshButton);
        refreshButton.setOnAction(e -> root.setCenter(createDashboardContent()));

        HBox headingRow = new HBox(
                10,
                headingSection,
                new Region(),
                databaseStatus,
                refreshButton
        );

        HBox.setHgrow(
                headingRow.getChildren().get(1),
                Priority.ALWAYS
        );

        headingRow.setAlignment(Pos.CENTER_LEFT);

        HBox statistics = new HBox(13);

        VBox eventsPanel = new VBox(15);
        eventsPanel.setPadding(new Insets(20));

        eventsPanel.setStyle(
                "-fx-background-color: white;" +
                "-fx-border-color: " + BORDER + ";" +
                "-fx-background-radius: 0;" +
                "-fx-border-radius: 0;"
        );

        Label eventsHeading = new Label("Events Overview");

        eventsHeading.setStyle(
                "-fx-font-size: 17px;" +
                "-fx-font-weight: bold;" +
                "-fx-text-fill: " + TEXT + ";"
        );

        eventsPanel.getChildren().add(eventsHeading);

        try {

            DashboardDAO.DashboardStats stats =
                    dashboardDAO.getOrganizerDashboardStats(organizerId);

            statistics.getChildren().addAll(

                    createStatCard(
                            "Total Events",
                            String.valueOf(stats.totalEvents()),
                            "Managed by you"
                    ),

                    createStatCard(
                            "Announced / Upcoming",
                            stats.publishedEvents() + " / " + stats.upcomingEvents(),
                            "Announced & upcoming"
                    ),

                    createStatCard(
                            "Registrations",
                            String.valueOf(stats.confirmedRegistrations()),
                            "Waitlisted: " + stats.waitlistedRegistrations()
                    ),

                    createStatCard(
                            "Special Guests",
                            String.valueOf(stats.totalGuests()),
                            "Invited guests"
                    )
            );

            databaseStatus.setText("Database: Connected");

            databaseStatus.setStyle(
                    "-fx-text-fill: #287343;" +
                    "-fx-background-color: #EDF7EF;" +
                    "-fx-border-color: #C9E4D0;" +
                    "-fx-padding: 7 10;" +
                    "-fx-background-radius: 0;" +
                    "-fx-font-size: 11px;"
            );

            List<DashboardEventRow> overviewRows =
                    dashboardDAO.getOrganizerEventsOverview(organizerId);

            if (overviewRows.isEmpty()) {
                Label emptyMessage = new Label("No events have been created yet.");
                emptyMessage.setStyle("-fx-text-fill: " + TEXT + "; -fx-font-size: 13px;");
                Label hint = new Label("Use the Events section in the sidebar to create and announce campus events.");
                hint.setStyle("-fx-text-fill: " + MUTED + "; -fx-font-size: 12px;");
                eventsPanel.getChildren().addAll(emptyMessage, hint);
            } else {
                DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
                TableView<DashboardEventRow> overviewTable = new TableView<>();

                TableColumn<DashboardEventRow, String> titleCol = new TableColumn<>("Title");
                titleCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().title()));
                titleCol.setPrefWidth(220);

                TableColumn<DashboardEventRow, String> catCol = new TableColumn<>("Category");
                catCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                        c.getValue().category() != null ? c.getValue().category() : "-"));
                catCol.setPrefWidth(110);

                TableColumn<DashboardEventRow, String> statusCol = new TableColumn<>("Status");
                statusCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                        UiHelper.formatEventStatus(c.getValue().status())));
                statusCol.setPrefWidth(100);

                TableColumn<DashboardEventRow, String> dateCol = new TableColumn<>("Start");
                dateCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().startDateTime().format(fmt)));
                dateCol.setPrefWidth(135);

                TableColumn<DashboardEventRow, String> confCol = new TableColumn<>("Confirmed / Cap");
                confCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                        c.getValue().confirmedCount() + " / " + c.getValue().capacity()));
                confCol.setPrefWidth(115);

                TableColumn<DashboardEventRow, String> waitCol = new TableColumn<>("Waitlist");
                waitCol.setCellValueFactory(c -> new ReadOnlyStringWrapper(
                        String.valueOf(c.getValue().waitlistedCount())));
                waitCol.setPrefWidth(80);

                overviewTable.getColumns().addAll(List.of(titleCol, catCol, statusCol, dateCol, confCol, waitCol));
                overviewTable.setItems(FXCollections.observableArrayList(overviewRows));
                overviewTable.setPrefHeight(260);

                eventsPanel.getChildren().add(overviewTable);
            }

        } catch (SQLException exception) {

            databaseStatus.setText("Database: Connection Error");

            databaseStatus.setStyle(
                    "-fx-text-fill: #B42318;" +
                    "-fx-background-color: #FEECEB;" +
                    "-fx-padding: 7 10;" +
                    "-fx-background-radius: 0;"
            );

            for (int i = 0; i < 4; i++) {

                statistics.getChildren().add(
                        createStatCard(
                                "Unavailable",
                                "--",
                                "Database error"
                        )
                );
            }

            Label error = new Label(
                    "Unable to retrieve dashboard information."
            );

            error.setStyle("-fx-text-fill: #B42318;");

            eventsPanel.getChildren().add(error);

            ErrorHandler.log("Loading dashboard overview", exception);
        }

        content.getChildren().addAll(
                headingRow,
                statistics,
                eventsPanel
        );

        return content;
    }

    private Parent createEventsView(Long unused) {
        return new EventController(organizerId).getView();
    }

    // STATISTIC CARDS
    private VBox createStatCard(
            String title,
            String value,
            String description
    ) {

        VBox card = new VBox(11);

        card.setPadding(new Insets(17));
        card.setPrefHeight(125);
        card.setMaxWidth(Double.MAX_VALUE);

        card.setStyle(
                "-fx-background-color: white;" +
                "-fx-border-color: " + BORDER + ";" +
                "-fx-background-radius: 0;" +
                "-fx-border-radius: 0;"
        );

        HBox.setHgrow(card, Priority.ALWAYS);

        Region accent = new Region();
        accent.setPrefHeight(3);
        accent.setMaxHeight(3);
        accent.setStyle(
                "-fx-background-color: " + ORANGE + ";"
        );

        Label titleLabel = new Label(title);

        titleLabel.setStyle(
                "-fx-text-fill: " + MUTED + ";" +
                "-fx-font-size: 12px;"
        );

        Label valueLabel = new Label(value);

        valueLabel.setStyle(
                "-fx-text-fill: " + TEXT + ";" +
                "-fx-font-size: 25px;" +
                "-fx-font-weight: bold;"
        );

        Label descriptionLabel = new Label(description);

        descriptionLabel.setStyle(
                "-fx-text-fill: " + MUTED + ";" +
                "-fx-font-size: 10px;"
        );

        card.getChildren().addAll(
                accent,
                titleLabel,
                valueLabel,
                descriptionLabel
        );

        return card;
    }

    // OTHER ADMINISTRATION PAGES
    private VBox createPlaceholder(String module) {

        VBox page = new VBox(12);

        page.setPadding(new Insets(35));

        Label heading = new Label(module);

        heading.setStyle(
                "-fx-font-size: 24px;" +
                "-fx-font-weight: bold;" +
                "-fx-text-fill: " + TEXT + ";"
        );

        Label message = new Label(
                "The " + module
                + " module is not implemented yet."
        );

        message.setStyle(
                "-fx-font-size: 13px;" +
                "-fx-text-fill: " + MUTED + ";"
        );

        page.getChildren().addAll(
                heading,
                message
        );

        return page;
    }
}
