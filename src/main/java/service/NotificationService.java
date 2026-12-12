
package service;

import database.DataBaseConnexion;
import model.Notification;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class NotificationService {

    // Envoyer et enregistrer une notification
    public boolean envoyerNotification(
            int destinataireId, String contenu) throws SQLException {

        if (destinataireId <= 0) {
            throw new IllegalArgumentException(
                    "Identifiant utilisateur invalide.");
        }

        if (contenu == null || contenu.isBlank()) {
            throw new IllegalArgumentException(
                    "Le contenu de la notification est obligatoire.");
        }

        String sql = """
                INSERT INTO notification (message, id_utilisateur, lu)
                VALUES (?, ?, 0)
                """;

        try (Connection cnx = DataBaseConnexion.getConnection()) {

            if (cnx == null) {
                throw new SQLException("Connexion impossible.");
            }

            try (PreparedStatement ps = cnx.prepareStatement(sql)) {

                ps.setString(1, contenu);
                ps.setInt(2, destinataireId);

                return ps.executeUpdate() > 0;
            }
        }
    }

    // Afficher toutes les notifications d'un utilisateur
    public List<Notification> afficherNotifications(
            int utilisateurId) throws SQLException {

        List<Notification> notifications = new ArrayList<>();

        String sql = """
                SELECT id, id_utilisateur, message,
                       date_notification, lu
                FROM notification
                WHERE id_utilisateur = ?
                ORDER BY date_notification DESC
                """;

        try (Connection cnx = DataBaseConnexion.getConnection()) {

            if (cnx == null) {
                throw new SQLException("Connexion impossible.");
            }

            try (PreparedStatement ps = cnx.prepareStatement(sql)) {

                ps.setInt(1, utilisateurId);

                try (ResultSet rs = ps.executeQuery()) {

                    while (rs.next()) {

                        Timestamp timestamp =
                                rs.getTimestamp("date_notification");

                        Notification notification = new Notification(
                                rs.getInt("id"),
                                rs.getInt("id_utilisateur"),
                                rs.getString("message"),
                                timestamp != null
                                        ? new java.util.Date(timestamp.getTime())
                                        : null,
                                rs.getInt("lu") == 1
                        );

                        notifications.add(notification);
                    }
                }
            }
        }

        return notifications;
    }

    // Marquer une notification comme lue
    public boolean marquerCommeLue(
            int notificationId, int utilisateurId) throws SQLException {

        String sql = """
                UPDATE notification
                SET lu = 1
                WHERE id = ?
                AND id_utilisateur = ?
                """;

        try (Connection cnx = DataBaseConnexion.getConnection()) {

            if (cnx == null) {
                throw new SQLException("Connexion impossible.");
            }

            try (PreparedStatement ps = cnx.prepareStatement(sql)) {

                ps.setInt(1, notificationId);
                ps.setInt(2, utilisateurId);

                return ps.executeUpdate() > 0;
            }
        }
    }

    // Supprimer une notification
    public boolean supprimerNotification(
            int notificationId, int utilisateurId) throws SQLException {

        String sql = """
                DELETE FROM notification
                WHERE id = ?
                AND id_utilisateur = ?
                """;

        try (Connection cnx = DataBaseConnexion.getConnection()) {

            if (cnx == null) {
                throw new SQLException("Connexion impossible.");
            }

            try (PreparedStatement ps = cnx.prepareStatement(sql)) {

                ps.setInt(1, notificationId);
                ps.setInt(2, utilisateurId);

                return ps.executeUpdate() > 0;
            }
        }
    }

    // Compter les notifications non lues
    public int compterNonLues(int utilisateurId) throws SQLException {

        String sql = """
                SELECT COUNT(*)
                FROM notification
                WHERE id_utilisateur = ?
                AND lu = 0
                """;

        try (Connection cnx = DataBaseConnexion.getConnection()) {

            if (cnx == null) {
                throw new SQLException("Connexion impossible.");
            }

            try (PreparedStatement ps = cnx.prepareStatement(sql)) {

                ps.setInt(1, utilisateurId);

                try (ResultSet rs = ps.executeQuery()) {

                    if (rs.next()) {
                        return rs.getInt(1);
                    }
                }
            }
        }

        return 0;
    }
}
