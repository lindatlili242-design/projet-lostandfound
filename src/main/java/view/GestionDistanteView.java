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
        var total = flow(12, label("Comptes : " + stats.utilisateurs(), "badge"),
                label("Annonces : " + stats.annonces(), "badge"), label("Dons : " + stats.dons(), "badge"),
                label("Échanges : " + stats.echanges(), "badge"));
        var details = col(8);
        stats.parMois().forEach((mois, nombre) -> details.getChildren().add(label(mois + " · " + nombre, "muted")));
        var onglets = new javafx.scene.control.TabPane();
        ajouterOnglet(onglets, "Statistiques", col(14, total, label("Publications par mois", "section-title"), details));
        ajouterOnglet(onglets, "Comptes", comptes(nav, donnees));
        ajouterOnglet(onglets, "Annonces", annonces(nav, donnees));
        ajouterOnglet(onglets, "Catégories", categories(nav, donnees));
        ajouterOnglet(onglets, "Signalements", signalements(nav, donnees));
        ajouterOnglet(onglets, "Points et agents", points(nav, donnees));
        return page(label("Administration", "title"), button("Actualiser", "outline", nav::administration), onglets);
    }

    private static void ajouterOnglet(javafx.scene.control.TabPane onglets, String nom, Node contenu) {
        var tab = new javafx.scene.control.Tab(nom, box("panel", 12, contenu));
        tab.setClosable(false);
        onglets.getTabs().add(tab);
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
        var liste = col(10);
        for (var annonce : donnees.annonces()) {
            var actions = flow(8, label(annonce.titre() + " · " + annonce.statut(), "muted"));
            if ("EN_ATTENTE".equals(annonce.statut())) actions.getChildren().add(button("Valider", "primary", () ->
                    modifier(nav, "/administration/valider/" + annonce.id(), vide())));
            actions.getChildren().add(button("Supprimer", "outline", () -> {
                if (confirmer("Supprimer « " + annonce.titre() + " » ?"))
                    modifier(nav, "/administration/supprimer/" + annonce.id(), vide());
            }));
            liste.getChildren().add(actions);
        }
        if (liste.getChildren().isEmpty()) liste.getChildren().add(label("Aucune annonce.", "muted"));
        return liste;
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
