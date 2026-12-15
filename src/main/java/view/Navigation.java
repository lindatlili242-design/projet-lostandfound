
package view;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;

import model.Admin;
import model.AgentDepot;
import model.Annonce;
import model.Citoyen;
import service.AnnonceService;
import service.CategorieService;
import service.CorrespondanceService;
import service.DemandeService;
import service.DepotService;
import service.DonneesApplication;
import service.NotificationService;
import service.SignalementService;
import service.StatistiqueService;
import service.UtilisateurService;

import static view.Ui.*;

final class Navigation extends BorderPane {
    final UtilisateurService users;
    final CategorieService categories;
    final AnnonceService annonces;
    final DemandeService demandes;
    final DepotService depots;
    final StatistiqueService statistiques;
    final CorrespondanceService correspondances;
    final NotificationService notifications;
    final SignalementService signalements;
    private Runnable afterAuth;

    Navigation(DonneesApplication donnees) {
        users = donnees.utilisateurs();
        categories = donnees.categories();
        annonces = donnees.annonces();
        demandes = donnees.demandes();
        depots = donnees.depots();
        correspondances = donnees.correspondances();
        notifications = donnees.notifications();
        signalements = donnees.signalements();
        statistiques = new StatistiqueService(users, annonces);
        dashboard();
    }

    void dashboard() { show(DashboardView.create(this)); }
    void details(Annonce listing) { show(DashboardView.details(this, listing, false)); }
    void annoncePubliee(Annonce annonce) { show(DashboardView.details(this, annonce, true)); }
    void auth(boolean register) { show(AuthView.create(this, register ? AuthView.Mode.INSCRIPTION : AuthView.Mode.CITOYEN)); }
    void adminLogin() { show(AuthView.create(this, AuthView.Mode.ADMIN)); }
    void agentLogin() { show(AuthView.create(this, AuthView.Mode.AGENT)); }
    void declaration() { citizen(() -> show(DeclarationView.create(this))); }
    void mesAnnonces() { citizen(() -> show(DashboardView.mesAnnonces(this))); }
    void demander(Annonce annonce) { citizen(() -> show(ReclamationsView.formulaire(this, annonce))); }

    void depots() {
        if (users.getConnecte() instanceof AgentDepot) show(DepotView.agent(this));
    }

    void reclamations() {
        var account = users.getConnecte();
        if (account instanceof Citoyen || account instanceof AgentDepot)
            show(ReclamationsView.create(this));
    }
    void notices() {
        if (users.getConnecte() != null) show(NotificationsView.create(this));
    }
    void correspondances() { citizen(() -> show(CorrespondancesView.create(this))); }
    void correspondance(int id) { citizen(() -> show(CorrespondancesView.details(this, id))); }

    void signaler(Annonce annonce) {
        citizen(() -> {
            var dialogue = new javafx.scene.control.TextInputDialog();
            dialogue.setTitle("Signaler l’annonce");
            dialogue.setHeaderText(annonce.getTitre());
            dialogue.setContentText("Motif du signalement");
            dialogue.showAndWait().ifPresent(motif -> {
                try {
                    signalements.signaler(annonce.getId(), motif);
                    new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.INFORMATION,
                            "Signalement envoyé.").showAndWait();
                } catch (IllegalArgumentException | IllegalStateException error) {
                    new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.ERROR,
                            error.getMessage()).showAndWait();
                }
            });
        });
    }

    void admin() {
        if (users.getConnecte() instanceof Admin) show(AdminView.create(this));
    }

    void afterLogin() {
        var next = afterAuth;
        afterAuth = null;
        var account = users.getConnecte();
        if (account instanceof Admin) admin();
        else if (account instanceof AgentDepot) depots();
        else if (next != null && account instanceof Citoyen) next.run();
        else dashboard();
    }

    private void citizen(Runnable screen) {
        var account = users.getConnecte();
        if (account instanceof Citoyen) screen.run();
        else if (account == null) {
            afterAuth = screen;
            auth(false);
        }
    }

    void scrollTo(Node node) {
        if (getCenter() instanceof ScrollPane scroll) Ui.scrollTo(scroll, node);
    }

    private void show(Node node) {
        var account = users.getConnecte();
        var links = row(6, button("Annonces", "link", () -> { afterAuth = null; dashboard(); }));
        if (account instanceof Admin) {
            links.getChildren().add(button("Administration", "link", this::admin));
        } else if (account instanceof AgentDepot) {
            links.getChildren().add(button("Dépôt", "link", this::depots));
        } else {
            links.getChildren().add(button("Publier", "link", this::declaration));
        }
        if (account instanceof Citoyen || account instanceof AgentDepot) {
            links.getChildren().add(button("Réclamations", "link", this::reclamations));
        }
        if (account != null) {
            links.getChildren().add(button("Notifications (" + notifications.nombreNonLues() + ")", "link", this::notices));
        }
        links.getChildren().add(button(account == null ? "Connexion / Inscription" : "Déconnexion", "primary", () -> {
            afterAuth = null;
            if (users.getConnecte() == null) auth(false);
            else {
                users.deconnecter();
                dashboard();
            }
        }));
        links.setAlignment(Pos.CENTER_RIGHT);
        setTop(header(account == null ? null : account.getRole(), links));
        var frame = new StackPane(node);
        frame.setAlignment(Pos.TOP_CENTER);
        var scroll = new ScrollPane(frame);
        scroll.setFitToWidth(true);
        setCenter(scroll);
    }
}
