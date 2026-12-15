package view;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.DatePicker;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import model.Annonce;
import model.Categorie;
import model.Citoyen;
import model.StatutAnnonce;

import java.text.DateFormat;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;

import static view.Ui.*;

final class DashboardView {
    private static final List<String> TYPES = List.of("Perdu", "Trouvé", "Don", "Échange");
    private DashboardView() {}

    static Node create(Navigation nav) {
        var hero = hero(nav::declaration);

        var search = text("Objet ou mot-clé");
        var location = text("Ville ou quartier");
        var category = choice("Toutes les catégories", nav.categories.lister());
        var type = choice("Tous les types", TYPES);
        var from = new DatePicker();
        var to = new DatePicker();
        from.setEditable(false);
        to.setEditable(false);
        var dateError = label("", "error");
        dateError.managedProperty().bind(dateError.visibleProperty());
        var filters = box("panel", 10,
                flow(12, field("Recherche", search), field("Catégorie", category),
                        field("Type", type), field("Lieu", location)),
                flow(12, field("Du", from), field("Au", to), button("Effacer", "link", () -> {
                    search.clear();
                    location.clear();
                    category.setValue(null);
                    type.setValue(null);
                    from.setValue(null);
                    to.setValue(null);
                })), dateError);
        var categories = flow(10);
        for (Categorie value : category.getItems()) {
            categories.getChildren().add(button(value.getNom(), "category", () -> category.setValue(value)));
        }

        var results = flow(14);
        var count = label("", "muted");
        Runnable refresh = () -> {
            var start = from.getValue();
            var end = to.getValue();
            boolean invalidRange = start != null && end != null && start.isAfter(end);
            dateError.setText(invalidRange ? "La date de début doit précéder ou être égale à la date de fin." : "");
            dateError.setVisible(invalidRange);
            List<Annonce> visible = List.of();
            if (!invalidRange) {
                var selected = category.getValue();
                if (search.getText().isBlank() && location.getText().isBlank() && selected == null
                        && type.getValue() == null && start == null && end == null) {
                    visible = nav.annonces.consulter();
                } else {
                    visible = nav.annonces.rechercher(search.getText(), typeCode(type.getValue()),
                            selected == null ? null : selected.getId(), filterDate(start), filterDate(end),
                            location.getText());
                }
            }
            count.setText(visible.size() + (visible.size() == 1 ? " annonce" : " annonces"));
            results.getChildren().setAll(visible.stream().map(item -> card(nav, item)).toList());
            if (visible.isEmpty() && !invalidRange) results.getChildren().add(label("Aucune annonce à afficher.", "muted"));
        };
        search.textProperty().addListener((o, old, value) -> refresh.run());
        location.textProperty().addListener((o, old, value) -> refresh.run());
        category.valueProperty().addListener((o, old, value) -> refresh.run());
        type.valueProperty().addListener((o, old, value) -> refresh.run());
        from.valueProperty().addListener((o, old, value) -> refresh.run());
        to.valueProperty().addListener((o, old, value) -> refresh.run());
        refresh.run();
        var page = page(hero, filters);
        if (!categories.getChildren().isEmpty()) {
            page.getChildren().add(col(12, label("Parcourir par catégorie", "section-title"), categories));
        }
        var heading = row(10, label("Annonces actives", "section-title"), spacer(), count);
        if (nav.users.getConnecte() instanceof Citoyen) {
            heading.getChildren().addAll(button("Mes annonces", "outline", nav::mesAnnonces),
                    button("Smart Match", "outline", nav::correspondances));
        }
        page.getChildren().add(col(12, heading, results));
        return page;
    }

    static Node hero(Runnable publier) {
        var heroCopy = col(14, label("Entraide entre voisins", "badge"),
                label("Tu as perdu quelque chose ? Retrouvons-le ensemble.", "hero-title"),
                label("Retrouve un objet perdu, signale une trouvaille ou donne une seconde vie à tes objets.", "muted"),
                button("Publier une annonce", "primary", publier));
        HBox.setHgrow(heroCopy, Priority.ALWAYS);
        var illustration = picture("communaute.jpg", 225);
        illustration.setPrefWidth(355);
        illustration.setMinWidth(240);
        var hero = row(28, heroCopy, illustration);
        hero.getStyleClass().add("hero");
        return hero;
    }

    private static Node card(Navigation nav, Annonce item) {
        var card = box("panel", 9, label(typeName(item.getType()), badge(item.getType())),
                label(item.getTitre(), "card-title"), label(item.getLocalisation() + " · "
                        + DateFormat.getDateInstance().format(item.getDatePublication()), "muted"),
                label(item.getCategorie().getNom(), "muted"),
                button("Voir les détails", "primary", () -> nav.details(item)));
        ajouterIndicationDepot(nav, item, card);
        ajouterPhoto(nav, item, card, 140);
        card.setPrefWidth(246);
        card.setMaxWidth(246);
        return card;
    }

    static Node details(Navigation nav, Annonce item, boolean publiee) {
        var itemCard = box("panel", 13, label(typeName(item.getType()), badge(item.getType())),
                label(item.getTitre(), "title"), label(nav.annonces.consulterDetails(item.getId()), "muted"));
        var appUser = nav.users.getConnecte();
        if (appUser == null || appUser instanceof Citoyen) {
            itemCard.getChildren().add(button("Signaler l’annonce", "link", () -> nav.signaler(item)));
        }
        if (nav.demandes.peutDemander(item)) {
            itemCard.getChildren().add(button("Créer une demande", "primary", () -> nav.demander(item)));
        }
        ajouterIndicationDepot(nav, item, itemCard);
        ajouterPhoto(nav, item, itemCard, 290);
        var screen = page(button("← Retour aux annonces", "link", nav::dashboard));
        if (publiee) screen.getChildren().add(label("Ton annonce a été publiée.", "badge"));
        screen.getChildren().add(itemCard);
        return screen;
    }

    static Node mesAnnonces(Navigation nav) {
        var screen = page(button("← Retour aux annonces", "link", nav::dashboard), label("Mes annonces", "title"));
        var annonces = nav.annonces.mesAnnonces();
        if (annonces.isEmpty()) screen.getChildren().add(label("Aucune annonce publiée.", "muted"));
        for (Annonce annonce : annonces.reversed()) {
            var titre = text("Titre de l’annonce");
            titre.setText(annonce.getTitre());
            var description = area("Description", 3);
            description.setText(annonce.getDescription());
            var lieu = text("Lieu");
            lieu.setText(annonce.getLocalisation());
            var erreur = label("", "error");
            var modifier = button("Enregistrer", "primary", () -> agir(nav, erreur,
                    () -> nav.annonces.modifier(annonce.getId(), titre.getText(), description.getText(), lieu.getText())));
            var cloturer = button("Clôturer", "outline", () -> agir(nav, erreur,
                    () -> nav.annonces.cloturer(annonce.getId())));
            var supprimer = button("Supprimer", "outline", () -> {
                var confirmation = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.CONFIRMATION,
                        "Supprimer « " + annonce.getTitre() + " » ?", javafx.scene.control.ButtonType.CANCEL,
                        javafx.scene.control.ButtonType.OK);
                if (confirmation.showAndWait().orElse(javafx.scene.control.ButtonType.CANCEL)
                        == javafx.scene.control.ButtonType.OK) {
                    agir(nav, erreur, () -> nav.annonces.supprimer(annonce.getId()));
                }
            });
            var actions = flow(8, supprimer);
            var contenu = box("panel", 10, label(annonce.getTitre(), "section-title"),
                    label(annonce.getStatut().toString(), "badge"), erreur);
            if (annonce.getStatut() != StatutAnnonce.CLOTUREE) {
                contenu.getChildren().addAll(field("Titre", titre), field("Description", description), field("Lieu", lieu));
                actions.getChildren().addAll(0, java.util.List.of(modifier, cloturer));
            }
            contenu.getChildren().add(actions);
            screen.getChildren().add(contenu);
        }
        return screen;
    }

    private static void agir(Navigation nav, javafx.scene.control.Label erreur, Runnable action) {
        try {
            action.run();
            nav.mesAnnonces();
        } catch (IllegalArgumentException | IllegalStateException e) {
            erreur.setText(e.getMessage());
        }
    }

    private static void ajouterIndicationDepot(Navigation nav, Annonce annonce, javafx.scene.layout.VBox contenu) {
        String depot = nav.depots.indicationDepot(annonce);
        if (!depot.isEmpty()) contenu.getChildren().add(label(depot, "muted"));
    }

    private static void ajouterPhoto(Navigation nav, Annonce item, javafx.scene.layout.VBox card, double hauteur) {
        byte[] photo = nav.annonces.photo(item.getId());
        if (photo != null) {
            var image = new javafx.scene.image.Image(new java.io.ByteArrayInputStream(photo), 650, 480, true, true);
            card.getChildren().addFirst(picture(image, hauteur));
        }
    }

    private static Date filterDate(LocalDate day) {
        return day == null ? null : Date.from(day.atStartOfDay(ZoneId.systemDefault()).toInstant());
    }

    private static String typeCode(String label) {
        if (label == null) return null;
        return switch (label) {
            case "Perdu" -> "PERDU";
            case "Trouvé" -> "TROUVE";
            case "Don" -> "DON";
            default -> "ECHANGE";
        };
    }

    static String typeName(String type) {
        return switch (type) {
            case "PERDU" -> "Perdu";
            case "TROUVE" -> "Trouvé";
            case "DON" -> "Don";
            default -> "Échange";
        };
    }

    private static String badge(String type) { return "PERDU".equals(type) ? "badge-warm" : "badge"; }
}
