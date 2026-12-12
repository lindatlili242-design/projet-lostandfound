package service;

import java.util.ArrayList;
import model.*;

// Service : contient les actions sur les comptes (inscription, connexion...)
public class UtilisateurService {

    // La liste de tous les comptes
    private ArrayList<Utilisateur> utilisateurs = new ArrayList<>();
    // La personne connectée (null si personne)
    private Utilisateur connecte = null;
    // Compteur pour donner un id différent à chaque compte
    private int prochainId = 1;

    // BF03 : un visiteur crée un compte, il devient Citoyen
    public Citoyen inscrire(String nom, String prenom, String email,
                            String telephone, String motDePasse) {
        verifierSaisie(nom, prenom, email, motDePasse);
        Citoyen c = new Citoyen(prochainId, nom, prenom, email, telephone, MotDePasse.hacher( motDePasse));
        prochainId++;
        utilisateurs.add(c);
        return c;
    }

    // Création du premier administrateur (au démarrage de l'application)
    public Admin creerAdmin(String email, String motDePasse) {
        verifierSaisie("Admin", "Principal", email, motDePasse);
        Admin a = new Admin(prochainId, "Admin", "Principal", email, "",MotDePasse.hacher( motDePasse));
        prochainId++;
        utilisateurs.add(a);
        return a;
    }

    // BF20 : seul l'administrateur peut créer un agent
    public AgentDepot creerAgent(String nom, String prenom, String email,
                                 String telephone, String motDePasse, String pointDepot) {
        if (!(connecte instanceof Admin)) {
            System.out.println("Réservé à l'administrateur.");
            return null;
        }
        verifierSaisie(nom, prenom, email, motDePasse);
        AgentDepot a = new AgentDepot(prochainId, nom, prenom, email, telephone,MotDePasse.hacher( motDePasse), pointDepot);
        prochainId++;
        utilisateurs.add(a);
        return a;
    }

    // BF04 : connexion. Retourne l'utilisateur, ou null si les infos sont fausses
    public Utilisateur authentifier(String email, String motDePasse) {
        for (Utilisateur u : utilisateurs) {
            if (u.getEmail().equals(email) && MotDePasse.verifier(motDePasse, u.getMotDePasse()) && u.isActif()) {
                connecte = u;
                return u;
            }
        }
        return null;
    }

    // BF04 : déconnexion
    public void deconnecter() {
        connecte = null;
    }

    public Utilisateur getConnecte() {
        return connecte;
    }

    // BF20 : liste des comptes
    public ArrayList<Utilisateur> listerComptes() {
        return utilisateurs;
    }

    // BF20 : activer ou désactiver un compte
    public void changerEtat(int id, boolean actif) {
        for (Utilisateur u : utilisateurs) {
            if (u.getId() == id) {
                u.setActif(actif);
            }
        }
    }

    // Vérifie les champs : lance une erreur avec un message clair si un champ est faux
    private void verifierSaisie(String nom, String prenom, String email, String motDePasse) {
        if (nom.isEmpty() || prenom.isEmpty()) {
            throw new IllegalArgumentException("Nom et prénom obligatoires.");
        }
        if (!email.contains("@")) {
            throw new IllegalArgumentException("Email invalide.");
        }
        if (motDePasse.length() < 8) {
            throw new IllegalArgumentException("Mot de passe : 8 caractères minimum.");
        }
        for (Utilisateur u : utilisateurs) {
            if (u.getEmail().equals(email)) {
                throw new IllegalArgumentException("Cet email est déjà utilisé.");
            }
        }
    }
}
