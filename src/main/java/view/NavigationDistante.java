package view;

import distant.ClientEcocity;
import distant.Protocole;
import javafx.application.Platform;
import javafx.beans.value.ObservableValue;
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
    private Runnable apresConnexion;
    private Thread chargementPhotos;

    NavigationDistante(ClientEcocity client) {
        this.client = client;
        message.managedProperty().bind(message.textProperty().isNotEmpty());
        scroll.setFitToWidth(true);
        setCenter(scroll);
        entete();
        catalogue();
    }

    private void entete() {
        var liens = row(6, button("Annonces", "link", () -> {
            apresConnexion = null;
            catalogue();
        }));
        var session = client.session();
        if (session == null || "Citoyen".equals(session.role())) {
            liens.getChildren().add(button("Publier", "link", () -> citoyen(this::publier)));
        }
        if (session == null) {
            liens.getChildren().add(button("Connexion / Inscription", "primary", () -> {
                apresConnexion = null;
                compte(AuthView.Mode.CITOYEN);
            }));
        } else {
            switch (session.role()) {
                case "Administrateur" -> liens.getChildren().add(button("Administration", "link", this::administration));
                case "Agent de dépôt" -> liens.getChildren().add(button("Dépôt", "link", this::depot));
            }
            if (!"Administrateur".equals(session.role()))
                liens.getChildren().add(button("Réclamations", "link", this::demandes));
            liens.getChildren().addAll(button("Notifications", "link", this::notifications),
                    button("Déconnexion", "primary", () -> charger(() -> {
                        client.deconnecter();
                        return Boolean.TRUE;
                    }, resultat -> { entete(); catalogue(); })));
        }
        setTop(col(6, header(session == null ? null : session.role(), liens), message));
    }

    private void citoyen(Runnable action) {
        var session = client.session();
        if (session == null) {
            apresConnexion = action;
            compte(AuthView.Mode.CITOYEN);
        } else if ("Citoyen".equals(session.role())) {
            action.run();
        }
    }
    void afficher(Node contenu) {
        if (chargementPhotos != null) {
            chargementPhotos.interrupt();
            chargementPhotos = null;
        }
        var cadre = new StackPane(contenu);
        cadre.setAlignment(Pos.TOP_CENTER);
        scroll.setContent(cadre);
        scroll.setVvalue(0);
    }

    void dashboard() { catalogue(); }

    void scrollTo(Node noeud) { Ui.scrollTo(scroll, noeud); }

    private void catalogue() {
        charger(() -> client.lire("/annonces", Protocole.Catalogue.class), this::afficherCatalogue);
    }

    private void afficherCatalogue(Protocole.Catalogue catalogue) {
        var recherche = text("Objet ou mot-clé");
        var lieu = text("Ville ou quartier");
        var categorie = choice("Toutes les catégories", catalogue.categories());
        var type = choice("Tous les types", TYPES.stream().map(DashboardView::typeName).toList());
        var du = new DatePicker();
        var au = new DatePicker();
        du.setEditable(false);
        au.setEditable(false);
        var erreurDate = label("", "error");
        erreurDate.managedProperty().bind(erreurDate.visibleProperty());
        var filtres = box("panel", 10,
                flow(12, field("Recherche", recherche), field("Catégorie", categorie),
                        field("Type", type), field("Lieu", lieu)),
                flow(12, field("Du", du), field("Au", au), button("Effacer", "link", () -> {
                    recherche.clear();
                    lieu.clear();
                    categorie.setValue(null);
                    type.setValue(null);
                    du.setValue(null);
                    au.setValue(null);
                })), erreurDate);
        var categories = flow(10);
        for (var valeur : catalogue.categories()) {
            categories.getChildren().add(button(valeur.nom(), "category", () -> categorie.setValue(valeur)));
        }

        var cartes = new java.util.LinkedHashMap<Protocole.Annonce, javafx.scene.layout.VBox>();
        for (var annonce : catalogue.annonces()) {
            var date = LocalDate.parse(annonce.date());
            var carte = box("panel", 9,
                    label(DashboardView.typeName(annonce.type()), "PERDU".equals(annonce.type()) ? "badge-warm" : "badge"),
                    label(annonce.titre(), "card-title"),
                    label(annonce.lieu() + " · " + date.format(java.time.format.DateTimeFormatter.ofLocalizedDate(
                            java.time.format.FormatStyle.MEDIUM)), "muted"),
                    label(annonce.categorie(), "muted"), button("Voir les détails", "primary", () -> fiche(annonce.id())));
            if (!annonce.depot().isEmpty()) carte.getChildren().add(label(annonce.depot(), "muted"));
            carte.setPrefWidth(246);
            carte.setMaxWidth(246);
            cartes.put(annonce, carte);
        }

        var resultats = flow(14);
        var compteur = label("", "muted");
        Runnable filtrer = () -> {
            LocalDate debut = du.getValue();
            LocalDate fin = au.getValue();
            boolean datesInvalides = debut != null && fin != null && debut.isAfter(fin);
            erreurDate.setText(datesInvalides ? "La date de début doit précéder ou être égale à la date de fin." : "");
            erreurDate.setVisible(datesInvalides);
            String mot = recherche.getText().strip().toLowerCase(Locale.ROOT);
            String localisation = lieu.getText().strip().toLowerCase(Locale.ROOT);
            List<Node> visibles = datesInvalides ? List.of() : cartes.entrySet().stream().filter(entree -> {
                var annonce = entree.getKey();
                var date = LocalDate.parse(annonce.date());
                String texte = annonce.titre() + " " + annonce.lieu() + " " + annonce.categorie();
                return (categorie.getValue() == null || categorie.getValue().nom().equals(annonce.categorie()))
                        && (type.getValue() == null || type.getValue().equals(DashboardView.typeName(annonce.type())))
                        && (debut == null || !date.isBefore(debut)) && (fin == null || !date.isAfter(fin))
                        && annonce.lieu().toLowerCase(Locale.ROOT).contains(localisation)
                        && texte.toLowerCase(Locale.ROOT).contains(mot);
            }).map(entree -> (Node) entree.getValue()).toList();
            compteur.setText(visibles.size() + (visibles.size() == 1 ? " annonce" : " annonces"));
            resultats.getChildren().setAll(visibles);
            if (visibles.isEmpty() && !datesInvalides)
                resultats.getChildren().add(label("Aucune annonce à afficher.", "muted"));
        };
        for (var propriete : List.<ObservableValue<?>>of(recherche.textProperty(), lieu.textProperty(), categorie.valueProperty(),
                type.valueProperty(), du.valueProperty(), au.valueProperty()))
            propriete.addListener((observable, avant, apres) -> filtrer.run());
        filtrer.run();

        var accueil = page(DashboardView.hero(() -> citoyen(this::publier)), filtres);
        if (!categories.getChildren().isEmpty())
            accueil.getChildren().add(col(12, label("Parcourir par catégorie", "section-title"), categories));
        accueil.getChildren().add(col(12, row(10, label("Annonces actives", "section-title"), spacer(), compteur),
                resultats));
        afficher(accueil);
        chargementPhotos = Thread.ofVirtual().start(() -> {
            for (var entree : cartes.entrySet()) {
                if (Thread.currentThread().isInterrupted()) return;
                try {
                    var fiche = client.lire("/annonces/" + entree.getKey().id(), Protocole.Fiche.class);
                    if (fiche.photo() != null) {
                        var photo = Base64.getDecoder().decode(fiche.photo());
                        Platform.runLater(() -> {
                            if (accueil.getScene() == null) return;
                            var image = new Image(new ByteArrayInputStream(photo), 650, 480, true, true);
                            if (!image.isError()) entree.getValue().getChildren().addFirst(picture(image, 140));
                        });
                    }
                } catch (InterruptedException interruption) {
                    Thread.currentThread().interrupt();
                    return;
                } catch (java.io.IOException | IllegalArgumentException | IllegalStateException erreur) {
                    // La fiche reste consultable si sa miniature est temporairement indisponible.
                }
            }
        });
    }
    private void fiche(int id) { fiche(id, false); }

    private void fiche(int id, boolean publiee) {
        charger(() -> client.lire("/annonces/" + id, Protocole.Fiche.class), fiche -> {
            var annonce = fiche.annonce();
            var details = box("panel", 13, label(DashboardView.typeName(annonce.type()),
                    "PERDU".equals(annonce.type()) ? "badge-warm" : "badge"),
                    label(annonce.titre(), "title"), label(fiche.details(), "muted"));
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
                        () -> citoyen(() -> demander(annonce))));
            }
            var ecran = page(button("← Retour aux annonces", "link", this::catalogue));
            if (publiee) ecran.getChildren().add(label("Ton annonce a été publiée.", "badge"));
            ecran.getChildren().add(details);
            afficher(ecran);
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

    private void compte(AuthView.Mode mode) {
        afficher(AuthView.create(mode, this::compte, (saisie, feedback, effacer) -> charger(() -> {
            if (mode == AuthView.Mode.INSCRIPTION) {
                client.inscrire(new Protocole.Inscription(saisie.nom(), saisie.prenom(), saisie.email(),
                        saisie.telephone(), saisie.motDePasse()));
            } else {
                String role = switch (mode) {
                    case ADMIN -> "ADMIN";
                    case AGENT -> "AGENT";
                    default -> "CITOYEN";
                };
                client.connecter(new Protocole.Connexion(saisie.email(), saisie.motDePasse(), role));
            }
            return client.session();
        }, session -> {
            effacer.run();
            var suite = apresConnexion;
            apresConnexion = null;
            entete();
            switch (session.role()) {
                case "Administrateur" -> administration();
                case "Agent de dépôt" -> depot();
                default -> { if (suite == null) catalogue(); else suite.run(); }
            }
        }, feedback::setText)));
    }

    private void publier() {
        charger(() -> client.lire("/annonces", Protocole.Catalogue.class), catalogue ->
                afficher(DeclarationView.create(this, catalogue.categories(), catalogue.points(),
                        this::catalogue, null, (saisie, feedback) -> charger(() -> {
                            String type = switch (saisie.type()) {
                                case "Perdu" -> "PERDU";
                                case "Trouvé" -> "TROUVE";
                                case "Don" -> "DON";
                                default -> "ECHANGE";
                            };
                            String photo = null;
                            if (saisie.photo() != null) {
                                try (var entree = Files.newInputStream(saisie.photo())) {
                                    byte[] image = entree.readNBytes(5 * 1024 * 1024 + 1);
                                    if (image.length > 5 * 1024 * 1024)
                                        throw new IllegalArgumentException("Photo trop volumineuse.");
                                    photo = Base64.getEncoder().encodeToString(image);
                                }
                            }
                            var publication = new Protocole.Publication(type, saisie.titre(), saisie.description(),
                                    saisie.categorie().id(), saisie.lieu(),
                                    saisie.date() == null ? null : saisie.date().toString(), saisie.complement(),
                                    photo, saisie.depot() == null ? null : saisie.depot().id());
                            return client.envoyer("/annonces", publication, Protocole.Annonce.class);
                        }, annonce -> fiche(annonce.id(), true), feedback::setText))));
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
        charger(operation, suite, message::setText);
    }

    private <T> void charger(Callable<T> operation, Consumer<T> suite, Consumer<String> feedback) {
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
            message.setText("");
            feedback.accept(erreur instanceof java.io.IOException ? "Connexion au serveur ECOCITY impossible." : erreur.getMessage());
            entete();
        });
        Thread.ofVirtual().start(tache);
    }
}
