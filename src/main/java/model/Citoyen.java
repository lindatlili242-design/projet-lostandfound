package model;

import java.util.ArrayList;

// Héritage : Citoyen récupère tous les attributs et méthodes d'Utilisateur
public class Citoyen extends Utilisateur {
    private static final long serialVersionUID = 1L;

    // Messages reçus (notifications)
    private ArrayList<String> notifications = new ArrayList<>();
    private final ArrayList<Signalement> signalements = new ArrayList<>();

    public void ajouterSignalement(Signalement signalement) {
        signalements.add(signalement);
    }

    // super(...) appelle le constructeur de la classe mère
    public Citoyen(int id, String nom, String prenom, String email,
                   String telephone, String motDePasse) {
        super(id, nom, prenom, email, telephone, motDePasse);
    }

    // Reçoit un message (appelée par Demande : accepter, refuser...)
    public void recevoir(String message) {
        notifications.add(message);
    }

    public ArrayList<String> getNotifications() {
        return notifications;
    }

    // Redéfinition de la méthode abstraite (polymorphisme)
    @Override
    public String getRole() { return "Citoyen"; }
}