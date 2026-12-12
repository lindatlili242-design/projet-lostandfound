package service;

import java.util.ArrayList;
import java.util.HashMap;
import model.*;
import model.Categorie;
import model.NatureObjet;

// BF21 : l'administrateur gère les catégories d'objets
public class CategorieService {
    private final UtilisateurService utilisateurs;
    private final ArrayList<Categorie> categories = new ArrayList<>();
    // Nature de chaque catégorie (sert à orienter les objets non réclamés)
    private final HashMap<Integer, NatureObjet> natures = new HashMap<>();
    private AnnonceService annonces;
    private int prochainId = 1;

    public CategorieService(UtilisateurService utilisateurs) { this.utilisateurs = utilisateurs; }

    void lierAnnonces(AnnonceService annonces) { this.annonces = annonces; }

    public Categorie ajouter(String nom, String description, NatureObjet nature) {
        Acces.admin(utilisateurs);
        Acces.texte(nom, "Le nom de la catégorie");
        verifierNomUnique(nom, -1);
        Categorie c = new Categorie(prochainId++, nom.trim(), description == null ? "" : description.trim());
        categories.add(c);
        natures.put(c.getId(), nature == null ? NatureObjet.PERSONNEL : nature);
        return c;
    }
    public void modifier(int id, String nom, String description, NatureObjet nature) {
        Acces.admin(utilisateurs);
        Acces.texte(nom, "Le nom de la catégorie");
        Categorie c = trouver(id);
        verifierNomUnique(nom, id);
        c.setNom(nom.trim());
        c.setDescription(description == null ? "" : description.trim());
        if (nature != null) natures.put(id, nature);
    }
    public void supprimer(int id) {
        Acces.admin(utilisateurs);
        Categorie c = trouver(id);
        if (annonces != null && annonces.categorieUtilisee(id))
            throw new IllegalStateException("Catégorie utilisée par des annonces : suppression impossible.");
        categories.remove(c);
        natures.remove(id);
    }
    public ArrayList<Categorie> lister() { return new ArrayList<>(categories); }

    public Categorie trouver(int id) {
        for (Categorie c : categories) if (c.getId() == id) return c;
        throw new IllegalArgumentException("Catégorie introuvable.");
    }
    NatureObjet getNature(Categorie c) { return natures.getOrDefault(c.getId(), NatureObjet.PERSONNEL); }

    private void verifierNomUnique(String nom, int idIgnore) {
        for (Categorie c : categories)
            if (c.getId() != idIgnore && c.getNom().equalsIgnoreCase(nom.trim()))
                throw new IllegalArgumentException("Cette catégorie existe déjà.");
    }
}
