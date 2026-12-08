package com.example.petregistry.controller;

import com.example.petregistry.db.DataAccessException;
import com.example.petregistry.db.JpaManager;
import com.example.petregistry.repo.Repositories;
import com.example.petregistry.model.User;
import com.example.petregistry.service.AuthService;
import com.example.petregistry.service.CurrentUser;
import com.example.petregistry.service.ReviewService;
import com.example.petregistry.util.Dialogs;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.stage.Window;

import java.util.List;
import java.util.Optional;

/** Controller for main.fxml: the menu bar, the tabs and the status bar. */
public class MainController {

    // Filled by FXMLLoader: the field name must be fx:id + "Controller".
    @FXML private UsersTabController usersTabController;
    @FXML private CompaniesTabController companiesTabController;
    @FXML private ServicesTabController servicesTabController;
    @FXML private PetsTabController petsTabController;
    @FXML private ReservationsTabController reservationsTabController;

    @FXML private TabPane tabPane;
    @FXML private Tab usersTabItem;
    @FXML private Tab companiesTabItem;
    @FXML private Tab servicesTabItem;
    @FXML private Tab petsTabItem;
    @FXML private Tab reservationsTabItem;
    @FXML private Label statusLabel;

    private final AuthService auth = new AuthService();
    // These two tabs are built in code (no FXML): see CalendarPane and CommentsPane.
    private final CalendarPane calendarPane = new CalendarPane();
    private final CommentsPane commentsPane = new CommentsPane();
    private final Tab calendarTabItem = new Tab("Kalendorius", calendarPane);
    private final Tab commentsTabItem = new Tab("Komentarai", commentsPane);
    private String storageText = "Duomenų bazė";

    @FXML
    private void initialize() {
        calendarTabItem.setClosable(false);
        commentsTabItem.setClosable(false);
        // Tabs share data, so a tab reloads every time it is opened.
        tabPane.getSelectionModel().selectedItemProperty().addListener((observable, oldTab, newTab) -> {
            if (newTab == calendarTabItem) {
                calendarPane.refresh();
            } else if (newTab == commentsTabItem) {
                commentsPane.refresh();
            } else if (newTab == usersTabItem) {
                usersTabController.refresh();
            } else if (newTab == companiesTabItem) {
                companiesTabController.refresh();
            } else if (newTab == servicesTabItem) {
                servicesTabController.refresh();
            } else if (newTab == petsTabItem) {
                petsTabController.refresh();
            } else if (newTab == reservationsTabItem) {
                reservationsTabController.refresh();
            }
        });
    }
    @FXML
    private void onRefresh()
    {
        refreshAllTabs();
    }


    // ----------------------------------------------------------------- login

    /**
     * Shows the login window until somebody logs in. MainApp calls it before the main window opens.
     *
     * @return true = logged in, false = the user pressed "Atšaukti" (the program should close)
     */
    public boolean login() {
        Optional<User> user = LoginDialog.show(loginOwner(), auth);
        if (user.isEmpty()) {
            return false;
        }
        applyRole();
        return true;
    }

    private void loginAgain() {
        auth.logout();
        if (!login()) {
            Platform.exit();
        }
    }

    @FXML
    private void onSwitchUser() {
        loginAgain();
    }

    /**
     * What each role sees (requirements 2 and 3): the administrator sees every tab. A company manager sees
     * only Įmonės (his own), Paslaugos, Kalendorius, Rezervacijos and Komentarai (his company's profiles),
     * and the services only show his company's data.
     */
    private void applyRole() {
        boolean admin = CurrentUser.isAdmin();
        List<Tab> tabs = admin
                ? List.of(usersTabItem, companiesTabItem, servicesTabItem, petsTabItem, reservationsTabItem,
                calendarTabItem, commentsTabItem)
                : List.of(companiesTabItem, servicesTabItem, calendarTabItem, reservationsTabItem, commentsTabItem);
        companiesTabController.applyRole(admin);
        tabPane.getTabs().setAll(tabs);
        tabPane.getSelectionModel().selectFirst();
        refreshAllTabs();
        User user = CurrentUser.get();
        statusLabel.setText(storageText + "   |   " + user.getFullName() + " (" + user.getRole() + ")");
    }

    // ----------------------------------------------------------------- database

    /** Duomenų bazė → Pakeisti duomenų bazę…: connect to another database, then log in again (its users differ). */
    @FXML
    private void onChangeDatabase() {
        Optional<String> url = ConnectDialog.show(loginOwner());
        if (url.isEmpty()) {
            return;     // cancelled: the old connection is still open
        }
        try {
            Repositories.useDatabase();
        } catch (DataAccessException e) {
            Dialogs.error(loginOwner(), "Duomenų bazės klaida", e.getMessage());
            return;
        }
        storageText = "Prisijungta prie DB: " + url.get();
        loginAgain();
    }

    /** After a login, every visible tab must reload: their tables still hold objects of the old data. */
    private void refreshAllTabs() {
        refreshIfShown(usersTabItem, usersTabController::refresh);
        refreshIfShown(companiesTabItem, companiesTabController::refresh);
        refreshIfShown(servicesTabItem, servicesTabController::refresh);
        refreshIfShown(petsTabItem, petsTabController::refresh);
        refreshIfShown(reservationsTabItem, reservationsTabController::refresh);
        refreshIfShown(calendarTabItem, calendarPane::refresh);
        refreshIfShown(commentsTabItem, commentsPane::refresh);
    }

    private void refreshIfShown(Tab tab, Runnable refresh) {
        if (tabPane.getTabs().contains(tab)) {
            refresh.run();
        }
    }

    /** Pagalba → Apie */
    @FXML
    private void onAbout() {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.initOwner(window());
        alert.setTitle("Apie");
        alert.setHeaderText("Pet Registry");
        alert.setContentText("Gyvūnų priežiūros paslaugų registras.\n"
                + "VILNIUS TECH, Programavimo technologijos.");
        alert.showAndWait();
    }

    /** Failas → Išeiti: closes the app only on "Taip". */
//    @FXML
//    private void onExit() {
//        if (confirmExit()) {
//            Platform.exit();
//        }
//    }

    /** Asks "Ar tikrai norite išeiti?" and returns true on "Taip". Public: MainApp uses it too. */
    public boolean confirmExit() {
        return Dialogs.confirm(window(), "Išeiti", "Ar tikrai norite išeiti?");
    }

    /** The main window, owner of the alerts. */
    private Window window() {
        return statusLabel.getScene() == null ? null : statusLabel.getScene().getWindow();
    }

    /** The owner of the login dialogs: null before the main window is shown (the dialog then stands alone). */
    private Window loginOwner() {
        Window window = window();
        return window != null && window.isShowing() ? window : null;
    }
}
