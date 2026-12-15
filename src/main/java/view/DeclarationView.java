package view;

import javafx.scene.Node;
import javafx.scene.control.DatePicker;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.stage.FileChooser;
import java.nio.file.Path;
import model.Annonce;
import model.PointDepot;
import javafx.util.StringConverter;

import java.util.Date;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static view.Ui.*;

final class DeclarationView {
    private DeclarationView() {}

    static Node create(Navigation nav) {
        return create(nav, nav.categories.lister(), nav.depots.pointsDisponibles(), nav::dashboard,
                new StringConverter<PointDepot>() {
                    @Override public String toString(PointDepot point) {
                        return point == null ? "" : point.getNom() + " · " + point.getAdresse();
                    }
                    @Override public PointDepot fromString(String texte) { return null; }
                }, (valeurs, feedback) -> {
                    int id = valeurs.categorie().getId();
                    var date = valeurs.date() == null ? null
                            : Date.from(valeurs.date().atStartOfDay(ZoneId.systemDefault()).toInstant());
                    try {
                        Annonce item = switch (valeurs.type()) {
                            case "Perdu" -> nav.annonces.publierPerdu(valeurs.titre(), valeurs.description(),
                                    id, date, valeurs.lieu(), valeurs.photo());
                            case "Trouvé" -> nav.depots.publierTrouve(valeurs.titre(), valeurs.description(),
                                    id, date, valeurs.lieu(), valeurs.photo(), valeurs.depot());
                            case "Don" -> nav.depots.publierDon(valeurs.titre(), valeurs.description(),
                                    id, valeurs.lieu(), valeurs.complement(), valeurs.depot());
                            default -> nav.annonces.publierEchange(valeurs.titre(), valeurs.description(),
                                    id, valeurs.lieu(), valeurs.complement());
                        };
                        nav.annoncePubliee(item);
                    } catch (IllegalArgumentException | IllegalStateException error) {
                        feedback.setText(error.getMessage());
                    }
                });
    }

    record Saisie<C, P>(String type, String titre, String description, C categorie, LocalDate date,
                       String lieu, String complement, Path photo, P depot) {}

    static <C, P> Node create(Node parent, List<C> categories, List<P> points, Runnable retour,
                              StringConverter<P> convertisseur,
                              java.util.function.BiConsumer<Saisie<C, P>, javafx.scene.control.Label> publier) {
        if (categories.isEmpty()) return page(label("Publier une annonce", "title"),
                label("Un administrateur doit ajouter une catégorie avant la première publication.", "muted"),
                button("Retour aux annonces", "outline", retour));
        var types = new ToggleGroup();
        var options = flow(10);
        for (String type : List.of("Perdu", "Trouvé", "Don", "Échange")) {
            var option = new ToggleButton(type);
            option.setToggleGroup(types);
            option.setUserData(type);
            option.getStyleClass().add("type-option");
            options.getChildren().add(option);
        }
        types.selectToggle(types.getToggles().getFirst());
        var title = text("Ex. Sac à dos bleu");
        var description = area("Couleur, marque, matière ou caractéristiques", 4);
        var category = choice("Sélectionne une catégorie", categories);
        var date = new DatePicker(LocalDate.now());
        var dateLabel = label("Date de perte", "caption");
        dateLabel.setLabelFor(date);
        date.setMaxWidth(Double.MAX_VALUE);
        var dateField = col(6, dateLabel, date);
        HBox.setHgrow(dateField, Priority.ALWAYS);
        var location = text("Ex. Gare de La Marsa");
        var extra = text("Objet souhaité ou état de l’objet");
        var extraLabel = label("", "caption");
        extraLabel.setLabelFor(extra);
        extra.setMaxWidth(Double.MAX_VALUE);
        var extraField = col(6, extraLabel, extra);
        var depot = choice("Sélectionne un point de dépôt", points);
        if (convertisseur != null) depot.setConverter(convertisseur);
        var depotField = col(6, field("Point de dépôt (facultatif)", depot),
                depot.getItems().isEmpty() ? label("Aucun point de dépôt disponible.", "muted")
                        : button("Effacer le choix", "link", () -> depot.setValue(null)));
        depotField.managedProperty().bind(depotField.visibleProperty());
        depotField.setVisible(false);
        var feedback = label("", "error");
        feedback.managedProperty().bind(feedback.textProperty().isNotEmpty());
        dateField.managedProperty().bind(dateField.visibleProperty());
        extraField.managedProperty().bind(extraField.visibleProperty());
        extraField.setVisible(false);
        var photo = new javafx.beans.property.SimpleObjectProperty<Path>();
        var filename = label("Aucune photo choisie", "muted");
        var photoField = col(6, label("Photo facultative · PNG ou JPEG, 5 Mo maximum", "caption"),
                row(10, button("Choisir une photo", "outline", () -> {
                    var chooser = new FileChooser();
                    chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PNG ou JPEG", "*.png", "*.jpg", "*.jpeg"));
                    var selection = chooser.showOpenDialog(parent.getScene().getWindow());
                    if (selection != null) {
                        photo.set(selection.toPath());
                        filename.setText(selection.getName());
                    }
                }), button("Retirer", "link", () -> {
                    photo.set(null);
                    filename.setText("Aucune photo choisie");
                }), filename));
        photoField.managedProperty().bind(photoField.visibleProperty());
        types.selectedToggleProperty().addListener((o, old, selected) -> {
            if (selected == null) {
                types.selectToggle(old);
                return;
            }
            String type = (String) selected.getUserData();
            boolean dated = "Perdu".equals(type) || "Trouvé".equals(type);
            dateField.setVisible(dated);
            photoField.setVisible(dated);
            depotField.setVisible("Trouvé".equals(type) || "Don".equals(type));
            dateLabel.setText("Perdu".equals(type) ? "Date de perte" : "Date de trouvaille");
            extraField.setVisible(!dated);
            extraLabel.setText("Don".equals(type) ? "État de l’objet" : "Objet souhaité");
            extra.clear();
        });
        var content = box("panel", 15, label("Informations de l’annonce", "section-title"),
                row(12, field("Titre de l’annonce", title), field("Catégorie", category)),
                field("Description", description), row(12, dateField, field("Lieu", location)), extraField, photoField, depotField, feedback);
        var publish = button("Publier l’annonce", "primary", () -> {
            if (category.getValue() == null) {
                feedback.setText("Choisis une catégorie.");
                return;
            }
            publier.accept(new Saisie<>(types.getSelectedToggle().getUserData().toString(), title.getText(),
                    description.getText(), category.getValue(), date.getValue(), location.getText(),
                    extra.getText(), photoField.isVisible() ? photo.get() : null,
                    depotField.isVisible() ? depot.getValue() : null), feedback);
        });
        return page(label("Publier une annonce", "title"),
                col(10, label("Choisis le type d’annonce", "section-title"), options), content,
                row(10, button("Annuler", "outline", retour), spacer(), publish));
    }
}
