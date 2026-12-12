package org.example;

import model.Utilisateur;
import service.UtilisateurService;

public class TestUtilisateur {
    public static void main(String[] args) {
        UtilisateurService s = new UtilisateurService();
        s.creerAdmin("admin@ecocity.tn", "Admin1234");
        s.inscrire("Test", "Amira", "amira@mail.tn", "21000000", "Amira1234");

        Utilisateur u = s.authentifier("amira@mail.tn", "Amira1234");
        System.out.println("Connecté : " + u);
        assert u != null && !u.getMotDePasse().equals("Amira1234");

        System.out.println("Mauvais mot de passe : " + s.authentifier("amira@mail.tn", "faux"));
    }
}
