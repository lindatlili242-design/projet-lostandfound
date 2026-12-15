package view;

import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import model.AnnonceTrouvee;
import model.PointDepot;

import static view.Ui.*;

final class DepotView {
    private DepotView() {}

    static Node agent(Navigation nav) {
        var feedback = label("", "muted");
        var aRecevoir = col(8);
        var aOrienter = col(8);
        Runnable actualiser = () -> {
            remplir(nav, aRecevoir, nav.depots.aReceptionner(), "Réceptionner", feedback,
                    annonce -> {
                        nav.depots.receptionner(annonce.getId());
                        return "Objet réceptionné.";
                    });
            remplir(nav, aOrienter, nav.depots.nonReclamees(), "Orienter", feedback,
                    annonce -> "Orientation : " + nav.depots.orienter(annonce.getId()));
        };
        actualiser.run();
        return page(label("Dépôt", "title"), feedback,
                box("panel", 12, label("Objets à réceptionner", "section-title"), aRecevoir),
                box("panel", 12, label("Objets à orienter", "section-title"), aOrienter));
    }

    private static void remplir(Navigation nav, javafx.scene.layout.VBox liste, java.util.List<AnnonceTrouvee> annonces,
                                String action, Label feedback, java.util.function.Function<AnnonceTrouvee, String> faire) {
        liste.getChildren().clear();
        if (annonces.isEmpty()) liste.getChildren().add(label("Aucun objet.", "muted"));
        for (var annonce : annonces) {
            liste.getChildren().add(flow(10, label("#" + annonce.getId() + " · " + annonce.getTitre(), "muted"),
                    button(action, "outline", () -> executer(feedback, () -> {
                        String message = faire.apply(annonce);
                        nav.depots();
                        new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.INFORMATION, message).showAndWait();
                    }))));
        }
    }

    static Node admin(Navigation nav) {
        var nomPoint = text("Nom du point");
        var adresse = text("Adresse");
        var points = choice("Sélectionner un point", nav.depots.points());
        var feedback = label("", "muted");
        var nom = text("Nom de l’agent");
        var prenom = text("Prénom");
        var email = text("E-mail");
        var tel = text("Téléphone");
        var motDePasse = new PasswordField();
        motDePasse.setPromptText("Mot de passe initial");
        return box("panel", 12, label("Points de dépôt et agents", "section-title"), feedback,
                flow(10, field("Nom du point", nomPoint), field("Adresse", adresse)),
                button("Ajouter le point", "primary", () -> executer(feedback, () -> {
                    PointDepot point = nav.depots.ajouterPoint(nomPoint.getText(), adresse.getText());
                    points.getItems().setAll(nav.depots.points());
                    points.setValue(point);
                    nomPoint.clear();
                    adresse.clear();
                    feedback.setText("Point ajouté.");
                })),
                field("Point de dépôt", points),
                flow(10, field("Nom", nom), field("Prénom", prenom), field("E-mail", email),
                        field("Téléphone", tel), field("Mot de passe", motDePasse)),
                button("Créer un compte agent", "outline", () -> executer(feedback, () -> {
                    nav.depots.creerAgent(points.getValue(), nom.getText(), prenom.getText(),
                            email.getText(), tel.getText(), motDePasse.getText());
                    motDePasse.clear();
                    feedback.setText("Compte agent créé.");
                })));
    }

    private static void executer(Label feedback, Runnable action) {
        try {
            action.run();
        } catch (IllegalArgumentException | IllegalStateException error) {
            feedback.setText(error.getMessage());
        }
    }
}
