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
    @FXML private MenuItem connectItem;
    @FXML private MenuItem disconnectItem;

    private final AuthService auth = new AuthService();
    // These two tabs are built in code (no FXML): see CalendarPane and CommentsPane.
    private final CalendarPane calendarPane = new CalendarPane();
    private final CommentsPane commentsPane = new CommentsPane();
    private final Tab calendarTabItem = new Tab("Kalendorius", calendarPane);
    private final Tab commentsTabItem = new Tab("Komentarai", commentsPane);
    private String storageText = "Duomenys atmintyje";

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
     * "Atšaukti" while connected to the database goes back to memory data and asks again; in memory mode it ends the program.
     *
     * @return true = logged in, false = the user gave up (the program should close)
     */
    public boolean login() {
        while (true) {
            Optional<User> user = LoginDialog.show(window(), auth, this::chooseStorage, () -> storageText);
            if (user.isPresent()) {
                applyRole();
                return true;
            }
            if (!Repositories.isDatabase()) {
                return false;
            }
            switchToMemory();
        }
    }

    /** The "Duomenų bazė…" button of the login window: connect, or go back to memory data. */
    private void chooseStorage() {
        if (Repositories.isDatabase()) {
            if (Dialogs.confirm(loginOwner(), "Duomenų šaltinis", "Grįžti prie duomenų atmintyje?")) {
                switchToMemory();
            }
        } else {
            connectToDatabase();
        }
    }

    /** The users of a storage are different people, so after a switch the user must log in again. */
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
     * only Įmonės (his own), Paslaugos, Kalendorius and Rezervacijos, and the services only show his company's data.
     */
    private void applyRole() {
        boolean admin = CurrentUser.isAdmin();
        List<Tab> tabs = admin
                ? List.of(usersTabItem, companiesTabItem, servicesTabItem, petsTabItem, reservationsTabItem,
                calendarTabItem, commentsTabItem)
                : List.of(companiesTabItem, servicesTabItem, calendarTabItem, reservationsTabItem);
        companiesTabController.applyRole(admin);
        tabPane.getTabs().setAll(tabs);
        tabPane.getSelectionModel().selectFirst();
        refreshAllTabs();
        User user = CurrentUser.get();
        statusLabel.setText(storageText + "   |   " + user.getFullName() + " (" + user.getRole() + ")");
    }

    // ----------------------------------------------------------------- storage

    /** Duomenų bazė → Prisijungti…: connect, switch to the database, ask for the login again. */
    @FXML
    private void onConnect() {
        if (connectToDatabase()) {
            loginAgain();
        }
    }

    /** Duomenų bazė → Atsijungti: close the connection, go back to fresh in-memory data, ask for the login again. */
    @FXML
    private void onDisconnect() {
        switchToMemory();
        loginAgain();
    }

    /** @return true if the program now works with the database */
    private boolean connectToDatabase() {
        Optional<String> url = ConnectDialog.show(loginOwner());
        if (url.isEmpty()) {
            return false;
        }
        try {
            Repositories.useDatabase();
        } catch (DataAccessException e) {
            switchToMemory();
            Dialogs.error(loginOwner(), "Duomenų bazės klaida", e.getMessage()
                    + "\nAr įkėlėte docs/schema.sql? Dirbama su duomenimis atmintyje.");
            return false;
        }
        storageText = "Prisijungta prie DB: " + url.get();
        connectItem.setDisable(true);
        disconnectItem.setDisable(false);
        return true;
    }

    private void switchToMemory() {
        CurrentUser.clear();
        JpaManager.disconnect();
        Repositories.useMemory();
        new ReviewService().refreshAllAverages();
        storageText = "Duomenys atmintyje";
        connectItem.setDisable(false);
        disconnectItem.setDisable(true);
    }

    /** After a login or a storage switch, every visible tab must reload: their tables still hold objects of the old data. */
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
