package service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import model.*;

// Service : contient les actions sur les comptes (inscription, connexion...)
public class UtilisateurService implements java.io.Serializable {
    private static final long serialVersionUID = 1L;

    public record Coordonnees(String email, String telephone) {}

    public record Compte(int id, String nom, String prenom, String role, boolean actif) {}

    // La liste de tous les comptes
    private ArrayList<Utilisateur> utilisateurs = new ArrayList<>();
    // La personne connectée (null si personne)
    private transient Utilisateur connecte;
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
        return creerAdmin("Admin", "Principal", email, motDePasse);
    }

    public Admin creerAdmin(String nom, String prenom, String email, String motDePasse) {
        if (getConnecte() != null || aUnAdministrateur()) Acces.admin(this);
        verifierSaisie(nom, prenom, email, motDePasse);
        Admin a = new Admin(prochainId, nom, prenom, email, "", MotDePasse.hacher(motDePasse));
        prochainId++;
        utilisateurs.add(a);
        return a;
    }

    // BF20 : seul l'administrateur peut créer un agent
    public AgentDepot creerAgent(String nom, String prenom, String email,
                                 String telephone, String motDePasse, String pointDepot) {
        Acces.admin(this);
        verifierSaisie(nom, prenom, email, motDePasse);
        AgentDepot a = new AgentDepot(prochainId, nom, prenom, email, telephone,MotDePasse.hacher( motDePasse), pointDepot);
        prochainId++;
        utilisateurs.add(a);
        return a;
    }

    // BF04 : connexion. Retourne l'utilisateur, ou null si les infos sont fausses
    public Utilisateur authentifier(String email, String motDePasse) {
        return authentifier(email, motDePasse, Utilisateur.class);
    }

    public Admin authentifierAdmin(String email, String motDePasse) {
        return (Admin) authentifier(email, motDePasse, Admin.class);
    }

    public Citoyen authentifierCitoyen(String email, String motDePasse) {
        return (Citoyen) authentifier(email, motDePasse, Citoyen.class);
    }

    public AgentDepot authentifierAgent(String email, String motDePasse) {
        return (AgentDepot) authentifier(email, motDePasse, AgentDepot.class);
    }

    private Utilisateur authentifier(String email, String motDePasse, Class<? extends Utilisateur> role) {
        deconnecter();
        for (Utilisateur u : utilisateurs) {
            if (!role.isInstance(u)) continue;
            if (u.isActif() && u.getEmail().equals(email) && MotDePasse.verifier(motDePasse, u.getMotDePasse())) {
                if (MotDePasse.estAncienne(u.getMotDePasse())) u.actualiserEmpreinte(MotDePasse.hacher(motDePasse));
                connecte = u;
                return u;
            }
        }
        return null;
    }

    // BF04 : déconnexion
    boolean reprendreSession(int identifiant) {
        deconnecter();
        for (Utilisateur utilisateur : utilisateurs) {
            if (utilisateur.getId() == identifiant && utilisateur.isActif()) {
                connecte = utilisateur;
                return true;
            }
        }
        return false;
    }

    public void deconnecter() {
        connecte = null;
    }

    public Utilisateur getConnecte() {
        if (connecte != null && !connecte.isActif()) deconnecter();
        return connecte;
    }

    boolean aUnAdministrateur() {
        for (Utilisateur u : utilisateurs) if (u instanceof Admin) return true;
        return false;
    }

    List<Utilisateur> comptesPourStatistiques() {
        return Collections.unmodifiableList(utilisateurs);
    }

    // BF20 : coordonnées et empreintes exclues de la liste administrative
    public ArrayList<Compte> listerComptes() {
        Acces.admin(this);
        var comptes = new ArrayList<Compte>();
        for (Utilisateur u : utilisateurs) {
            comptes.add(new Compte(u.getId(), u.getNom(), u.getPrenom(), u.getRole(), u.isActif()));
        }
        return comptes;
    }

    public Coordonnees coordonneesCitoyen(int id) {
        Acces.admin(this);
        for (Utilisateur u : utilisateurs) {
            if (u.getId() == id && u instanceof Citoyen) {
                return new Coordonnees(u.getEmail(), u.getTelephone());
            }
        }
        throw new IllegalArgumentException("Citoyen introuvable.");
    }

    public void changerEtat(int id, boolean actif) {
        Admin admin = Acces.admin(this);
        if (!actif && id == admin.getId())
            throw new IllegalArgumentException("Vous ne pouvez pas désactiver votre propre compte.");
        for (Utilisateur u : utilisateurs) {
            if (u.getId() == id) {
                u.setActif(actif);
                return;
            }
        }
        throw new IllegalArgumentException("Compte introuvable.");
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
