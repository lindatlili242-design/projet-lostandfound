package service;

import model.*;
import model.Admin;
import model.AgentDepot;
import model.Citoyen;
import model.Utilisateur;

// Petites vérifications communes à tous les services (qui est connecté ? champ vide ?)
final class Acces {
    private Acces() { }

    static Utilisateur connecte(UtilisateurService u) {
        Utilisateur c = u.getConnecte();
        if (c == null) throw new IllegalStateException("Vous devez être connecté.");
        return c;
    }
    static Citoyen citoyen(UtilisateurService u) {
        Utilisateur c = connecte(u);
        if (!(c instanceof Citoyen)) throw new IllegalStateException("Réservé aux citoyens.");
        return (Citoyen) c;
    }
    static Admin admin(UtilisateurService u) {
        Utilisateur c = connecte(u);
        if (!(c instanceof Admin)) throw new IllegalStateException("Réservé à l'administrateur.");
        return (Admin) c;
    }
    static AgentDepot agent(UtilisateurService u) {
        Utilisateur c = connecte(u);
        if (!(c instanceof AgentDepot)) throw new IllegalStateException("Réservé à l'agent de dépôt.");
        return (AgentDepot) c;
    }
    static void texte(String valeur, String champ) {
        if (valeur == null || valeur.isBlank()) throw new IllegalArgumentException(champ + " obligatoire.");
    }
}
