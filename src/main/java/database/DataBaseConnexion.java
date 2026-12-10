package database;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DataBaseConnexion {

    private static final String URL = "jdbc:sqlite:lostfound.db";

    public static Connection getConnection() {

        try {
            Connection connection = DriverManager.getConnection(URL);
            System.out.println("Connexion à la base de données réussie !");
            return connection;

        } catch (SQLException e) {
            System.out.println("Erreur de connexion à la base de données !");
            e.printStackTrace();
            return null;
        }
    }
}