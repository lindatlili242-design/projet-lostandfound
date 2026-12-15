package view;

import distant.ClientEcocity;
import distant.Protocole;
import javafx.concurrent.Task;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.Image;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.stage.FileChooser;

import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

import static view.Ui.*;

final class NavigationDistante extends BorderPane {
    private static final List<String> TYPES = List.of("PERDU", "TROUVE", "DON", "ECHANGE");
    final ClientEcocity client;
    private final Label message = label("", "error");
    private final ScrollPane scroll = new ScrollPane();
    private boolean charge;

    NavigationDistante(ClientEcocity client) {
        this.client = client;
        message.managedProperty().bind(message.textProperty().isNotEmpty());
        scroll.setFitToWidth(true);
        setCenter(scroll);
        entete();
        catalogue();
    }

    private void entete() {
        var liens = flow(8, button("Annonces", "link", this::catalogue));
        var session = client.session();
        if (session == null) {
            liens.getChildren().addAll(button("Connexion", "primary", () -> compte(false)),
                    button("Inscription", "outline", () -> compte(true)));
        } else {
            switch (session.role()) {
                case "Citoyen" -> liens.getChildren().add(button("Publier", "primary", this::publier));
                case "Administrateur" -> liens.getChildren().add(button("Administration", "primary", this::administration));
                case "Agent de dépôt" -> liens.getChildren().add(button("Dépôt", "primary", this::depot));
            }
            liens.getChildren().addAll(button("Demandes", "link", this::demandes), button("Notifications", "link", this::notifications),
                    button("Déconnexion", "outline", () -> charger(() -> {
                        client.deconnecter();
                        return Boolean.TRUE;
                    }, resultat -> { entete(); catalogue(); })));
        }
        var barre = row(12, label("ECOCITY", "brand"), spacer(), liens);
        barre.getStyleClass().add("header");
        setTop(col(6, barre, message));
    }

    void afficher(Node contenu) {
        var cadre = new StackPane(contenu);
        cadre.setAlignment(Pos.TOP_CENTER);
        scroll.setContent(cadre);
        scroll.setVvalue(0);
    }

    private void catalogue() {
        charger(() -> client.lire("/annonces", Protocole.Catalogue.class), catalogue -> {
            var recherche = text("Titre, lieu ou catégorie");
            var type = choice("Tous les types", TYPES);
            var resultats = flow(12);
            Runnable filtrer = () -> {
                resultats.getChildren().clear();
                String mot = recherche.getText().strip().toLowerCase(Locale.ROOT);
                for (var annonce : catalogue.annonces()) {
                    String texte = annonce.titre() + " " + annonce.lieu() + " " + annonce.categorie();
                    if ((type.getValue() != null && !type.getValue().equals(annonce.type()))
                            || !texte.toLowerCase(Locale.ROOT).contains(mot)) continue;
                    var carte = box("panel", 9, label(DashboardView.typeName(annonce.type()), "badge"),
                            label(annonce.titre(), "card-title"), label(annonce.lieu() + " · " + annonce.date(), "muted"),
                            label(annonce.categorie(), "muted"), button("Voir les détails", "primary", () -> fiche(annonce.id())));
                    if (!annonce.depot().isEmpty()) carte.getChildren().add(label(annonce.depot(), "muted"));
                    carte.setPrefWidth(250);
                    resultats.getChildren().add(carte);
                }
                if (resultats.getChildren().isEmpty()) resultats.getChildren().add(label("Aucune annonce.", "muted"));
            };
            recherche.textProperty().addListener((o, avant, apres) -> filtrer.run());
            type.valueProperty().addListener((o, avant, apres) -> filtrer.run());
            filtrer.run();
            afficher(page(label("Annonces actives", "title"),
                    flow(10, field("Rechercher", recherche), field("Type", type),
                            button("Actualiser", "outline", this::catalogue)), resultats));
        });
    }

    private void fiche(int id) {
        charger(() -> client.lire("/annonces/" + id, Protocole.Fiche.class), fiche -> {
            var annonce = fiche.annonce();
            var details = box("panel", 10, label(annonce.titre(), "title"), label(fiche.details(), "muted"));
            if (!annonce.depot().isEmpty()) details.getChildren().add(label(annonce.depot(), "muted"));
            if (fiche.photo() != null) {
                var flux = new ByteArrayInputStream(Base64.getDecoder().decode(fiche.photo()));
                details.getChildren().addFirst(picture(new Image(flux, 650, 480, true, true), 290));
            }
            if (client.session() != null && "Citoyen".equals(client.session().role())
                    && client.session().id() != annonce.auteurId()) {
                details.getChildren().add(button("Signaler", "link", () -> {
                    var fenetre = new javafx.scene.control.TextInputDialog();
                    fenetre.setHeaderText("Motif du signalement");
                    fenetre.showAndWait().ifPresent(motif -> charger(
                            () -> client.envoyer("/signalements/" + id, new Protocole.Texte(motif), Protocole.Texte.class),
                            resultat -> message.setText("Signalement envoyé.")));
                }));
            }
            if (fiche.demandePossible()) {
                details.getChildren().add(button("Créer une demande", "primary",
                        () -> { if (client.session() == null) compte(false); else demander(annonce); }));
            }
            afficher(page(button("Retour aux annonces", "link", this::catalogue), details));
        });
    }

    private void demander(Protocole.Annonce annonce) {
        var message = area("Message", 4);
        var preuve = area("Preuve de propriété", 3);
        var form = box("panel", 10, label(annonce.titre(), "section-title"), field("Message", message));
        if ("TROUVE".equals(annonce.type())) form.getChildren().add(field("Preuve de propriété", preuve));
        form.getChildren().add(button("Envoyer la demande", "primary", () -> {
            var demande = new Protocole.Demande(annonce.id(), message.getText(), preuve.getText());
            charger(() -> client.envoyer("/demandes", demande, Protocole.Texte.class),
                    resultat -> afficher(page(label(resultat.texte(), "title"),
                            button("Retour aux annonces", "link", this::catalogue))));
        }));
        afficher(page(label("Créer une demande", "title"), form));
    }

    private void compte(boolean inscription) {
        var email = text("Adresse e-mail");
        var motDePasse = new PasswordField();
        var nom = text("Nom");
        var prenom = text("Prénom");
        var telephone = text("Téléphone");
        var role = choice("Type de compte", List.of("Citoyen", "Agent de dépôt", "Administrateur"));
        role.setValue("Citoyen");
        var form = box("panel", 12, label(inscription ? "Créer un compte citoyen" : "Se connecter", "title"));
        if (!inscription) form.getChildren().add(field("Type de compte", role));
        if (inscription) form.getChildren().addAll(field("Nom", nom), field("Prénom", prenom), field("Téléphone", telephone));
        form.getChildren().addAll(field("Adresse e-mail", email), field("Mot de passe", motDePasse),
                button(inscription ? "Créer un compte" : "Se connecter", "primary", () -> {
                    String codeRole = switch (role.getValue()) {
                        case "Agent de dépôt" -> "AGENT";
                        case "Administrateur" -> "ADMIN";
                        default -> "CITOYEN";
                    };
                    var identifiants = new Protocole.Connexion(email.getText(), motDePasse.getText(), codeRole);
                    var valeurs = new Protocole.Inscription(nom.getText(), prenom.getText(),
                            identifiants.email(), telephone.getText(), identifiants.motDePasse());
                    charger(() -> {
                        if (inscription) client.inscrire(valeurs); else client.connecter(identifiants);
                        return client.session();
                    }, resultat -> {
                        entete();
                        switch (resultat.role()) {
                            case "Administrateur" -> administration();
                            case "Agent de dépôt" -> depot();
                            default -> catalogue();
                        }
                    });
                }));
        afficher(page(form));
    }

    private void publier() {
        charger(() -> client.lire("/annonces", Protocole.Catalogue.class), this::formulairePublication);
    }

    private void formulairePublication(Protocole.Catalogue catalogue) {
        var type = choice("Type d’annonce", TYPES);
        type.setValue("PERDU");
        var categorie = choice("Catégorie", catalogue.categories());
        var point = choice("Point de dépôt facultatif", catalogue.points());
        var pointField = flow(8, field("Point de dépôt", point),
                button("Effacer le point", "link", () -> point.setValue(null)));
        var titre = text("Titre de l’annonce");
        var description = area("Description", 4);
        var lieu = text("Lieu");
        var date = new DatePicker(LocalDate.now(ZoneId.of("Africa/Tunis")));
        date.setEditable(false);
        var complement = text("État de l’objet ou objet souhaité");
        var photo = new javafx.beans.property.SimpleObjectProperty<Path>();
        var nomPhoto = label("Aucune photo", "muted");
        var photoField = flow(8, button("Choisir une photo", "outline", () -> {
            var chooser = new FileChooser();
            chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PNG ou JPEG", "*.png", "*.jpg", "*.jpeg"));
            var fichier = chooser.showOpenDialog(getScene().getWindow());
            if (fichier != null) {
                photo.set(fichier.toPath());
                nomPhoto.setText(fichier.getName());
            }
        }), nomPhoto);
        var dateField = field("Date de perte ou de trouvaille", date);
        var complementField = field("État de l’objet ou objet souhaité", complement);
        Runnable adapter = () -> {
            boolean perduTrouve = "PERDU".equals(type.getValue()) || "TROUVE".equals(type.getValue());
            dateField.setVisible(perduTrouve);
            photoField.setVisible(perduTrouve);
            complementField.setVisible(!perduTrouve);
            pointField.setVisible("TROUVE".equals(type.getValue()) || "DON".equals(type.getValue()));
        };
        for (Node noeud : List.of(dateField, photoField, complementField, pointField)) noeud.managedProperty().bind(noeud.visibleProperty());
        adapter.run();
        type.valueProperty().addListener((o, avant, apres) -> adapter.run());
        afficher(page(label("Publier une annonce", "title"), box("panel", 12,
                flow(12, field("Type", type), field("Catégorie", categorie)), field("Titre", titre),
                field("Description", description), field("Lieu", lieu), dateField, complementField, photoField, pointField,
                button("Publier", "primary", () -> {
                    if (categorie.getValue() == null) { message.setText("Choisis une catégorie."); return; }
                    var brouillon = new Protocole.Publication(type.getValue(), titre.getText(), description.getText(),
                            categorie.getValue().id(), lieu.getText(), date.getValue() == null ? null : date.getValue().toString(),
                            complement.getText(), null, pointField.isVisible() && point.getValue() != null
                                    ? point.getValue().id() : null);
                    Path fichier = photoField.isVisible() ? photo.get() : null;
                    charger(() -> {
                        String contenu = null;
                        if (fichier != null) {
                            try (var entree = Files.newInputStream(fichier)) {
                                byte[] image = entree.readNBytes(5 * 1024 * 1024 + 1);
                                if (image.length > 5 * 1024 * 1024) throw new IllegalArgumentException("Photo trop volumineuse.");
                                contenu = Base64.getEncoder().encodeToString(image);
                            }
                        }
                        var publication = new Protocole.Publication(brouillon.type(), brouillon.titre(), brouillon.description(),
                                brouillon.categorieId(), brouillon.lieu(), brouillon.date(), brouillon.complement(), contenu, brouillon.pointId());
                        return client.envoyer("/annonces", publication, Protocole.Annonce.class);
                    }, annonce -> fiche(annonce.id()));
                }))));
    }

    private void demandes() {
        charger(() -> client.lire("/demandes", Protocole.Demandes.class), resultat -> {
            var liste = page(label("Demandes", "title"), button("Actualiser", "outline", this::demandes));
            afficherDemandes(liste, "Demandes reçues", resultat.recues(), true);
            afficherDemandes(liste, "Demandes envoyées", resultat.envoyees(), false);
            afficher(liste);
        });
    }

    private void afficherDemandes(javafx.scene.layout.VBox liste, String titre,
                                  List<Protocole.DemandeAffichee> demandes, boolean recues) {
        liste.getChildren().add(label(titre, "section-title"));
        if (demandes.isEmpty()) liste.getChildren().add(label("Aucune demande.", "muted"));
        for (var demande : demandes) {
            var carte = box("panel", 8, label(demande.titre(), "card-title"),
                    label(demande.statut(), "badge"), label(demande.message(), "muted"));
            if (!demande.preuve().isBlank()) carte.getChildren().add(label("Preuve : " + demande.preuve(), "muted"));
            if ("EN_ATTENTE".equals(demande.statut())) {
                if (recues) carte.getChildren().add(flow(8,
                        button("Accepter", "primary", () -> traiter(demande, "accepter", "")),
                        button("Refuser", "outline", () -> {
                            var dialogue = new javafx.scene.control.TextInputDialog();
                            dialogue.setHeaderText("Motif du refus");
                            dialogue.showAndWait().ifPresent(motif -> traiter(demande, "refuser", motif));
                        })));
                else carte.getChildren().add(button("Annuler ma demande", "outline", () -> traiter(demande, "annuler", "")));
            }
            if (demande.remisePossible()) carte.getChildren().add(button("Confirmer la remise", "primary", () -> {
                var confirmation = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.CONFIRMATION,
                        "Confirmer la remise de « " + demande.titre() + " » ?", javafx.scene.control.ButtonType.CANCEL,
                        javafx.scene.control.ButtonType.OK);
                if (confirmation.showAndWait().orElse(javafx.scene.control.ButtonType.CANCEL)
                        == javafx.scene.control.ButtonType.OK) traiter(demande, "remettre", "");
            }));
            liste.getChildren().add(carte);
        }
    }

    void administration() {
        charger(() -> client.lire("/administration", Protocole.Administration.class),
                donnees -> afficher(GestionDistanteView.administration(this, donnees)));
    }

    void depot() {
        charger(() -> client.lire("/depot", Protocole.Depot.class),
                donnees -> afficher(GestionDistanteView.depot(this, donnees)));
    }

    private void traiter(Protocole.DemandeAffichee demande, String action, String motif) {
        charger(() -> client.envoyer("/demandes/" + demande.id(), new Protocole.Traitement(action, motif),
                Protocole.Texte.class), resultat -> demandes());
    }

    private void notifications() {
        charger(() -> client.lire("/notifications", Protocole.Notifications.class), resultat -> {
            var liste = page(label("Notifications", "title"), flow(8, button("Actualiser", "outline", this::notifications),
                    button("Tout marquer comme lu", "outline", () -> charger(
                            () -> client.envoyer("/notifications/toutes-lues", new Protocole.Texte(""), Protocole.Texte.class),
                            retour -> notifications()))));
            if (resultat.notifications().isEmpty()) liste.getChildren().add(label("Aucune notification.", "muted"));
            for (var notification : resultat.notifications()) {
                var carte = box("panel", 10, label(notification.lue() ? "Lue" : "Non lue", "badge"),
                        label(notification.contenu(), "muted"));
                if (!notification.lue()) carte.getChildren().add(button("Marquer comme lue", "link", () -> charger(
                        () -> client.envoyer("/notifications/lue/" + notification.id(), new Protocole.Texte(""),
                                Protocole.Texte.class), retour -> notifications())));
                if (notification.correspondance() != 0) carte.getChildren().add(button("Voir la correspondance", "outline",
                        () -> charger(() -> client.lire("/correspondances/" + notification.correspondance(), Protocole.Texte.class),
                                correspondance -> afficher(page(label("Smart Match", "title"),
                                        label(correspondance.texte(), "muted"))))));
                liste.getChildren().add(carte);
            }
            afficher(liste);
        });
    }

    <T> void charger(Callable<T> operation, Consumer<T> suite) {
        if (charge) return;
        charge = true;
        message.setText("Chargement…");
        var tache = new Task<T>() {
            @Override protected T call() throws Exception { return operation.call(); }
        };
        tache.setOnSucceeded(event -> { charge = false; message.setText(""); suite.accept(tache.getValue()); });
        tache.setOnFailed(event -> {
            charge = false;
            var erreur = tache.getException();
            message.setText(erreur instanceof java.io.IOException ? "Connexion au serveur ECOCITY impossible." : erreur.getMessage());
            entete();
        });
        Thread.ofVirtual().start(tache);
    }
}
