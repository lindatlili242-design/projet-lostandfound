package view;

import distant.Protocole;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.PasswordField;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.util.List;

import static view.Ui.*;

final class GestionDistanteView {
    private GestionDistanteView() {}

    static Node administration(NavigationDistante nav, Protocole.Administration donnees) {
        var stats = donnees.statistiques();
        var total = flow(12, AdminView.metric("Utilisateurs", stats.utilisateurs()),
                AdminView.metric("Annonces", stats.annonces()), AdminView.metric("Dons", stats.dons()),
                AdminView.metric("Échanges", stats.echanges()));
        var mois = new java.util.TreeMap<java.time.YearMonth, Integer>();
        stats.parMois().forEach((date, nombre) -> mois.put(java.time.YearMonth.parse(date), nombre));
        var graphiques = flow(15);
        if (!mois.isEmpty()) graphiques.getChildren().add(AdminView.plot("Publications par mois", AdminView.monthlyChart(mois)));
        if (!stats.parType().isEmpty()) graphiques.getChildren().add(AdminView.plot("Répartition par type", AdminView.distribution(stats.parType())));
        if (graphiques.getChildren().isEmpty()) graphiques.getChildren().add(label("Aucune donnée à représenter.", "muted"));
        var moderation = annonces(nav, donnees);
        var utilisateurs = box("panel", 12, label("Comptes", "section-title"), comptes(nav, donnees));
        var categories = box("panel", 12, label("Catégories", "section-title"), categories(nav, donnees));
        var signalements = box("panel", 12, label("Signalements", "section-title"), signalements(nav, donnees));
        var depots = box("panel", 12, label("Points et agents de dépôt", "section-title"), points(nav, donnees));
        var menu = box("admin-menu", 14, label("Lost & Found", "admin-brand"), label("Administration", "admin-tag"),
                button("Vue d’ensemble", "admin-action", nav::administration),
                button("Modération", "admin-action", () -> nav.scrollTo(moderation)),
                button("Statistiques", "admin-action", () -> nav.scrollTo(graphiques)),
                button("Comptes", "admin-action", () -> nav.scrollTo(utilisateurs)),
                button("Catégories", "admin-action", () -> nav.scrollTo(categories)),
                button("Signalements", "admin-action", () -> nav.scrollTo(signalements)),
                button("Points de dépôt", "admin-action", () -> nav.scrollTo(depots)),
                button("Voir le site", "admin-action", nav::dashboard));
        menu.setMinWidth(160);
        var contenu = col(18, label("Supervision & Statistiques", "title"), total, graphiques,
                moderation, utilisateurs, categories, signalements, depots);
        javafx.scene.layout.HBox.setHgrow(contenu, javafx.scene.layout.Priority.ALWAYS);
        var layout = row(18, menu, contenu);
        layout.setAlignment(javafx.geometry.Pos.TOP_LEFT);
        return page(layout);
    }
    private static VBox comptes(NavigationDistante nav, Protocole.Administration donnees) {
        var liste = col(10);
        for (var compte : donnees.comptes()) {
            var ligne = flow(8, label(compte.prenom() + " " + compte.nom() + " · " + compte.role()
                    + " · " + (compte.actif() ? "Actif" : "Désactivé"), "muted"));
            ligne.getChildren().add(button(compte.actif() ? "Désactiver" : "Activer", "outline", () ->
                    modifier(nav, "/administration/comptes", new Protocole.EtatCompte(compte.id(), !compte.actif()))));
            if ("Citoyen".equals(compte.role())) ligne.getChildren().add(button("Coordonnées", "link", () ->
                    nav.charger(() -> nav.client.lire("/administration/coordonnees/" + compte.id(), Protocole.Coordonnees.class),
                            contact -> new Alert(Alert.AlertType.INFORMATION,
                                    contact.email() + "\n" + (contact.telephone().isBlank() ? "Téléphone non renseigné"
                                            : contact.telephone())).showAndWait())));
            liste.getChildren().add(ligne);
        }
        return liste;
    }

    private static VBox annonces(NavigationDistante nav, Protocole.Administration donnees) {
        var table = new javafx.scene.control.TableView<Protocole.Annonce>();
        table.getColumns().add(AdminView.column("Annonce", Protocole.Annonce::titre));
        table.getColumns().add(AdminView.column("Type", annonce -> DashboardView.typeName(annonce.type())));
        table.getColumns().add(AdminView.column("Lieu", Protocole.Annonce::lieu));
        table.getColumns().add(AdminView.column("Statut", Protocole.Annonce::statut));
        table.setPrefHeight(235);
        table.setPlaceholder(label("Aucune annonce.", "muted"));
        table.setColumnResizePolicy(javafx.scene.control.TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        var recherche = text("Titre de l’annonce");
        var statut = choice("Tous les statuts", List.of(model.StatutAnnonce.values()));
        Runnable filtrer = () -> {
            String mot = recherche.getText().strip().toLowerCase(java.util.Locale.ROOT);
            table.getItems().setAll(donnees.annonces().stream().filter(annonce ->
                    annonce.titre().toLowerCase(java.util.Locale.ROOT).contains(mot)
                    && (statut.getValue() == null || statut.getValue().name().equals(annonce.statut()))).toList());
        };
        recherche.textProperty().addListener((observable, avant, apres) -> filtrer.run());
        statut.valueProperty().addListener((observable, avant, apres) -> filtrer.run());
        filtrer.run();
        var selection = table.getSelectionModel().selectedItemProperty();
        var valider = button("Valider l’annonce", "primary", () ->
                modifier(nav, "/administration/valider/" + selection.get().id(), vide()));
        valider.disableProperty().bind(javafx.beans.binding.Bindings.createBooleanBinding(
                () -> selection.get() == null || !"EN_ATTENTE".equals(selection.get().statut()), selection));
        var supprimer = button("Supprimer l’annonce", "outline", () -> {
            var annonce = selection.get();
            if (confirmer("Supprimer « " + annonce.titre() + " » ?"))
                modifier(nav, "/administration/supprimer/" + annonce.id(), vide());
        });
        supprimer.disableProperty().bind(selection.isNull());
        return box("panel", 12, label("Supervision des annonces", "section-title"),
                row(12, field("Mot-clé", recherche), field("Statut", statut), button("Effacer", "link", () -> {
                    recherche.clear();
                    statut.setValue(null);
                })), table, row(10, valider, supprimer));
    }
    private static VBox categories(NavigationDistante nav, Protocole.Administration donnees) {
        var choix = choice("Choisir une catégorie", donnees.categories());
        choix.setConverter(new StringConverter<Protocole.GestionCategorie>() {
            @Override public String toString(Protocole.GestionCategorie categorie) {
                return categorie == null ? "" : categorie.nom();
            }
            @Override public Protocole.GestionCategorie fromString(String texte) { return null; }
        });
        var nom = text("Nom");
        var description = text("Description");
        var nature = choice("Nature", List.of("PERSONNEL", "ELECTRONIQUE", "DOCUMENT_OFFICIEL"));
        nature.setValue("PERSONNEL");
        choix.valueProperty().addListener((o, ancienne, categorie) -> {
            nom.setText(categorie == null ? "" : categorie.nom());
            description.setText(categorie == null ? "" : categorie.description());
            nature.setValue(categorie == null ? "PERSONNEL" : categorie.nature());
        });
        var supprimer = button("Supprimer", "outline", () -> {
            var categorie = choix.getValue();
            if (categorie != null && confirmer("Supprimer « " + categorie.nom() + " » ?"))
                modifier(nav, "/administration/categories/supprimer/" + categorie.id(), vide());
        });
        supprimer.disableProperty().bind(choix.valueProperty().isNull());
        return col(10, flow(10, field("Catégorie", choix),
                        button("Nouvelle catégorie", "link", () -> choix.setValue(null))),
                flow(10, field("Nom", nom), field("Description", description), field("Nature", nature)),
                flow(8, button("Enregistrer", "primary", () -> modifier(nav, "/administration/categories",
                        new Protocole.GestionCategorie(choix.getValue() == null ? 0 : choix.getValue().id(),
                                nom.getText(), description.getText(), nature.getValue()))), supprimer));
    }

    private static VBox signalements(NavigationDistante nav, Protocole.Administration donnees) {
        var liste = col(10);
        for (var signalement : donnees.signalements()) {
            var carte = box("panel", 8, label(signalement.annonce() + " · " + signalement.statut(), "card-title"),
                    label(signalement.motif(), "muted"));
            if (!signalement.traitePar().isBlank()) carte.getChildren().add(label(signalement.traitePar(), "muted"));
            if ("EN_ATTENTE".equals(signalement.statut())) carte.getChildren().add(flow(8,
                    button("Traiter", "primary", () -> modifier(nav, "/administration/signalements",
                            new Protocole.TraitementSignalement(signalement.id(), false))),
                    button("Traiter et supprimer l’annonce", "outline", () -> {
                        if (confirmer("Supprimer « " + signalement.annonce() + " » ?"))
                            modifier(nav, "/administration/signalements",
                                    new Protocole.TraitementSignalement(signalement.id(), true));
                    })));
            liste.getChildren().add(carte);
        }
        if (liste.getChildren().isEmpty()) liste.getChildren().add(label("Aucun signalement.", "muted"));
        return liste;
    }

    private static VBox points(NavigationDistante nav, Protocole.Administration donnees) {
        var nomPoint = text("Nom du point");
        var adresse = text("Adresse");
        var choix = choice("Point de dépôt", donnees.points());
        var nom = text("Nom de l’agent");
        var prenom = text("Prénom");
        var email = text("E-mail");
        var telephone = text("Téléphone");
        var passe = new PasswordField();
        var ajouterAgent = button("Créer le compte agent", "primary", () -> {
            if (choix.getValue() == null) return;
            var agent = new Protocole.NouvelAgent(choix.getValue().id(), nom.getText(), prenom.getText(),
                    email.getText(), telephone.getText(), passe.getText());
            modifier(nav, "/administration/agents", agent);
        });
        ajouterAgent.disableProperty().bind(choix.valueProperty().isNull());
        return col(16, label("Ajouter un point", "section-title"),
                flow(10, field("Nom", nomPoint), field("Adresse", adresse)),
                button("Ajouter le point", "primary", () -> modifier(nav, "/administration/points",
                        new Protocole.NouveauPoint(nomPoint.getText(), adresse.getText()))),
                label("Créer un compte agent", "section-title"), field("Point de dépôt", choix),
                flow(10, field("Nom", nom), field("Prénom", prenom), field("E-mail", email),
                        field("Téléphone", telephone), field("Mot de passe", passe)), ajouterAgent);
    }

    static Node depot(NavigationDistante nav, Protocole.Depot depot) {
        return page(label(depot.point(), "title"), button("Actualiser", "outline", nav::depot),
                objets(nav, "Objets à réceptionner", depot.aReceptionner(), "Réceptionner", "/depot/receptionner/"),
                objets(nav, "Objets à orienter", depot.aOrienter(), "Orienter", "/depot/orienter/"));
    }

    private static VBox objets(NavigationDistante nav, String titre, List<Protocole.Annonce> annonces,
                               String action, String route) {
        var panneau = box("panel", 10, label(titre, "section-title"));
        for (var annonce : annonces) panneau.getChildren().add(flow(8, label(annonce.titre(), "muted"),
                button(action, "primary", () -> nav.charger(
                        () -> nav.client.envoyer(route + annonce.id(), vide(), Protocole.Texte.class), retour -> {
                            new Alert(Alert.AlertType.INFORMATION, retour.texte()).showAndWait();
                            nav.depot();
                        }))));
        if (annonces.isEmpty()) panneau.getChildren().add(label("Aucun objet.", "muted"));
        return panneau;
    }

    private static void modifier(NavigationDistante nav, String route, Object donnees) {
        nav.charger(() -> nav.client.envoyer(route, donnees, Object.class), retour -> nav.administration());
    }

    private static boolean confirmer(String message) {
        return new Alert(Alert.AlertType.CONFIRMATION, message, ButtonType.CANCEL, ButtonType.OK)
                .showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK;
    }

    private static Protocole.Texte vide() { return new Protocole.Texte(""); }
}
