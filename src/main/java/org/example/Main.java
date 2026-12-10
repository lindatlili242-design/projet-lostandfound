package org.example;

import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.stage.Stage;

public class Main extends Application {

    @Override
    public void start(Stage stage) {

        Label titre = new Label("LOST & FOUND");
        titre.setFont(new Font("Arial", 32));

        Label description = new Label(
                "Retrouvez les objets perdus et donnez une seconde vie aux objets."
        );

        Button btnConnexion = new Button("Se connecter");
        Button btnInscription = new Button("Créer un compte");
        Button btnExplorer = new Button("Explorer les annonces");

        VBox layout = new VBox(20);
        layout.setAlignment(Pos.CENTER);
        layout.setPadding(new Insets(30));

        layout.getChildren().addAll(
                titre,
                description,
                btnConnexion,
                btnInscription,
                btnExplorer
        );

        Scene scene = new Scene(layout, 800, 500);

        stage.setTitle("Lost & Found");
        stage.setScene(scene);
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}