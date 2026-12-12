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

import java.util.Date;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static view.Ui.*;

final class DeclarationView {
    private DeclarationView() {}

    static Node create(Navigation nav) {
        var categories = nav.categories.lister();
        if (categories.isEmpty()) return page(label("Publier une annonce", "title"),
                label("Un administrateur doit ajouter une catégorie avant la première publication.", "muted"),
                button("Retour aux annonces", "outline", nav::dashboard));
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
                    var selection = chooser.showOpenDialog(nav.getScene().getWindow());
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
            dateLabel.setText("Perdu".equals(type) ? "Date de perte" : "Date de trouvaille");
            extraField.setVisible(!dated);
            extraLabel.setText("Don".equals(type) ? "État de l’objet" : "Objet souhaité");
            extra.clear();
        });
        var content = box("panel", 15, label("Informations de l’annonce", "section-title"),
                row(12, field("Titre de l’annonce", title), field("Catégorie", category)),
                field("Description", description), row(12, dateField, field("Lieu", location)), extraField, photoField, feedback);
        var publish = button("Publier l’annonce", "primary", () -> {
            if (category.getValue() == null) {
                feedback.setText("Choisis une catégorie.");
                return;
            }
            int id = category.getValue().getId();
            String kind = types.getSelectedToggle().getUserData().toString();
            var eventDate = date.getValue() == null ? null
                    : Date.from(date.getValue().atStartOfDay(ZoneId.systemDefault()).toInstant());
            try {
                Annonce item = switch (kind) {
                    case "Perdu" -> nav.annonces.publierPerdu(title.getText(), description.getText(), id, eventDate, location.getText(), photo.get());
                    case "Trouvé" -> nav.annonces.publierTrouve(title.getText(), description.getText(), id, eventDate, location.getText(), photo.get());
                    case "Don" -> nav.annonces.publierDon(title.getText(), description.getText(), id, location.getText(), extra.getText());
                    default -> nav.annonces.publierEchange(title.getText(), description.getText(), id, location.getText(), extra.getText());
                };
                nav.annoncePubliee(item);
            } catch (IllegalArgumentException | IllegalStateException error) {
                feedback.setText(error.getMessage());
            }
        });
        return page(label("Publier une annonce", "title"),
                col(10, label("Choisis le type d’annonce", "section-title"), options), content,
                row(10, button("Annuler", "outline", nav::dashboard), spacer(), publish));
    }
}
