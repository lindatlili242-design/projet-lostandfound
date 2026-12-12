package service;

import java.util.ArrayList;
import model.*;
import model.Citoyen;
import model.Notification;
import model.Utilisateur;

// BF19 / BF26 : notifications des utilisateurs
public class NotificationService implements java.io.Serializable {
    private static final long serialVersionUID = 1L;
    private final UtilisateurService utilisateurs;
    private final ArrayList<Notification> notifications = new ArrayList<>();
    private int prochainId = 1;

    public NotificationService(UtilisateurService utilisateurs) { this.utilisateurs = utilisateurs; }

    public Notification envoyer(int destinataireId, String contenu) {
        Notification n = new Notification(prochainId++, destinataireId, contenu);
        notifications.add(n);
        return n;
    }
    // Pour les notifications créées par SmartMatch (id = 0)
    void enregistrer(Notification n) {
        n.setId(prochainId++);
        notifications.add(n);
    }
    public ArrayList<Notification> mesNotifications() {
        Utilisateur compte = Acces.connecte(utilisateurs);
        int id = compte.getId();
        if (compte instanceof Citoyen citoyen) {
            // Les changements de statut déjà reçus par le modèle rejoignent la liste consultable.
            for (String message : citoyen.getNotifications()) envoyer(id, message);
            citoyen.getNotifications().clear();
        }
        ArrayList<Notification> r = new ArrayList<>();
        for (Notification n : notifications) if (n.getDestinataireId() == id) r.add(n);
        return r;
    }
    // Tous les messages à afficher (ceux des demandes + ceux du système)
    public ArrayList<String> consulter() {
        ArrayList<String> r = new ArrayList<>();
        for (Notification n : mesNotifications()) r.add(n.toString());
        return r;
    }
    public int nombreNonLues() {
        int total = 0;
        for (Notification n : mesNotifications()) if (!n.isEstLue()) total++;
        return total;
    }
    public void marquerLue(int id) {
        for (Notification n : mesNotifications()) {
            if (n.getId() == id) {
                n.marquerCommeLue();
                return;
            }
        }
        throw new IllegalArgumentException("Notification introuvable.");
    }

    public void marquerToutesLues() { for (Notification n : mesNotifications()) n.marquerCommeLue(); }
}
