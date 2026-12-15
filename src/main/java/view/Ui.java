package view;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;

import java.util.HashMap;
import java.util.Map;

final class Ui {
    private static final Map<String, Image> images = new HashMap<>();
    private Ui() {}

    static Label label(String value, String style) {
        var label = new Label(value);
        label.getStyleClass().add(style);
        label.setWrapText(true);
        label.setMinHeight(Region.USE_PREF_SIZE);
        return label;
    }

    static Button button(String value, String style, Runnable action) {
        var button = new Button(value);
        button.getStyleClass().add(style);
        button.setOnAction(event -> action.run());
        return button;
    }

    static VBox col(double gap, Node... children) { return new VBox(gap, children); }

    static HBox row(double gap, Node... children) {
        var box = new HBox(gap, children);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    static FlowPane flow(double gap, Node... children) {
        var pane = new FlowPane(gap, gap, children);
        pane.setRowValignment(javafx.geometry.VPos.TOP);
        return pane;
    }

    static VBox box(String style, double gap, Node... children) {
        var box = col(gap, children);
        box.getStyleClass().add(style);
        return box;
    }

    static VBox page(Node... children) {
        var page = box("page", 24, children);
        page.setMaxWidth(1300);
        return page;
    }

    static HBox header(String role, Node links) {
        var logo = new ImageView(new Image(Ui.class.getResource("/view/logo.png").toExternalForm(),
                42, 42, true, true));
        logo.setAccessibleText("Logo Lost and Found");
        var header = row(12, logo, label("Lost & Found", "brand"));
        if (role != null) header.getChildren().add(label(role, "badge"));
        header.getChildren().addAll(spacer(), links);
        header.getStyleClass().add("header");
        return header;
    }

    static void scrollTo(ScrollPane scroll, Node noeud) {
        var contenu = scroll.getContent();
        double hauteur = contenu.getLayoutBounds().getHeight() - scroll.getViewportBounds().getHeight();
        if (hauteur <= 0) return;
        var haut = noeud.localToScene(noeud.getBoundsInLocal()).getMinY();
        var origine = contenu.localToScene(contenu.getBoundsInLocal()).getMinY();
        scroll.setVvalue(Math.clamp((haut - origine - 12) / hauteur, 0, 1));
    }

    static Region spacer() {
        var spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        return spacer;
    }

    static VBox field(String title, Control input) {
        var caption = label(title, "caption");
        caption.setLabelFor(input);
        input.setMaxWidth(Double.MAX_VALUE);
        var field = col(6, caption, input);
        HBox.setHgrow(field, Priority.ALWAYS);
        return field;
    }

    static TextField text(String prompt) {
        var field = new TextField();
        field.setPromptText(prompt);
        return field;
    }

    static TextArea area(String prompt, int rows) {
        var input = new TextArea();
        input.setPromptText(prompt);
        input.setPrefRowCount(rows);
        input.setWrapText(true);
        return input;
    }

    static <T> ComboBox<T> choice(String prompt, java.util.List<T> options) {
        var picker = new ComboBox<T>();
        picker.setPromptText(prompt);
        picker.getItems().setAll(options);
        return picker;
    }

    static StackPane picture(String asset, double height) {
        var image = images.computeIfAbsent(asset, key -> {
            var url = Ui.class.getResource("/view/" + key);
            return url == null ? null : new Image(url.toExternalForm(), 800, 600, true, true);
        });
        return picture(image, height);
    }

    static StackPane picture(Image image, double height) {
        var holder = new StackPane();
        holder.getStyleClass().add("picture");
        holder.setMinWidth(0);
        holder.setMinHeight(height);
        holder.setPrefHeight(height);
        holder.setMaxHeight(height);

        if (image == null) return holder;
        var imageView = new ImageView(image);
        imageView.setPreserveRatio(true);
        imageView.fitWidthProperty().bind(holder.widthProperty().subtract(18));
        imageView.setFitHeight(height - 14);
        holder.getChildren().add(imageView);
        return holder;
    }

    static void info(String title, String details) {
        var alert = new Alert(Alert.AlertType.INFORMATION, details);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.showAndWait();
    }
}
