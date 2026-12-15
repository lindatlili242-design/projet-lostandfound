package service;

import database.CategoriesSqlite;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import model.*;
import model.Categorie;
import model.NatureObjet;

// BF21 : l'administrateur gère les catégories d'objets
public class CategorieService implements java.io.Serializable {
    private static final long serialVersionUID = 1L;
    private final UtilisateurService utilisateurs;
    private final ArrayList<Categorie> categories = new ArrayList<>();
    // Nature de chaque catégorie (sert à orienter les objets non réclamés)
    private final HashMap<Integer, NatureObjet> natures = new HashMap<>();
    private AnnonceService annonces;
    private int prochainId = 1;
    private boolean catalogueSqlite;
    private transient CategoriesSqlite stockage;

    boolean ouvrirCatalogue(Path fichier) throws SQLException {
        return ouvrirCatalogue(new CategoriesSqlite(fichier));
    }

    boolean ouvrirCatalogue(CategoriesSqlite catalogueSource) throws SQLException {
        stockage = catalogueSource;
        stockage.initialiser();
        var lignes = stockage.lister();
        var ids = new HashMap<Integer, Integer>();
        boolean migration = !catalogueSqlite;
        if (migration) {
            for (Categorie ancienne : categories) {
                var connue = lignes.stream().filter(ligne -> ligne.nom().equalsIgnoreCase(ancienne.getNom())).findFirst();
                int id = connue.isPresent() ? connue.get().id()
                        : stockage.ajouter(ancienne.getNom(), ancienne.getDescription(), getNature(ancienne));
                ids.put(ancienne.getId(), id);
            }
            lignes = stockage.lister();
        }

        var catalogue = new HashMap<Integer, Categorie>();
        categories.clear();
        natures.clear();
        for (var ligne : lignes) {
            var categorie = new Categorie(ligne.id(), ligne.nom(), ligne.description());
            catalogue.put(ligne.id(), categorie);
            categories.add(categorie);
            natures.put(ligne.id(), ligne.nature());
        }
        for (Annonce annonce : annonces.liste()) {
            int ancienId = annonce.getCategorie().getId();
            var categorie = catalogue.get(ids.getOrDefault(ancienId, ancienId));
            if (categorie == null) throw new SQLException("Catégorie manquante pour l’annonce " + annonce.getId());
            annonce.setCategorie(categorie);
        }
        catalogueSqlite = true;
        return migration;
    }

    public CategorieService(UtilisateurService utilisateurs) { this.utilisateurs = utilisateurs; }

    void lierAnnonces(AnnonceService annonces) { this.annonces = annonces; }

    public Categorie ajouter(String nom, String description, NatureObjet nature) {
        Acces.admin(utilisateurs);
        Acces.texte(nom, "Le nom de la catégorie");
        verifierNomUnique(nom, -1);
        String texte = description == null ? "" : description.trim();
        NatureObjet valeur = nature == null ? NatureObjet.PERSONNEL : nature;
        try {
            int id = stockage == null ? prochainId++ : stockage.ajouter(nom.trim(), texte, valeur);
            var c = new Categorie(id, nom.trim(), texte);
            categories.add(c);
            natures.put(id, valeur);
            return c;
        } catch (SQLException erreur) {
            throw new IllegalStateException("Impossible d’ajouter la catégorie dans SQLite.", erreur);
        }
    }
    public void modifier(int id, String nom, String description, NatureObjet nature) {
        Acces.admin(utilisateurs);
        Acces.texte(nom, "Le nom de la catégorie");
        Categorie c = trouver(id);
        verifierNomUnique(nom, id);
        String texte = description == null ? "" : description.trim();
        NatureObjet valeur = nature == null ? getNature(c) : nature;
        try {
            if (stockage != null) stockage.modifier(id, nom.trim(), texte, valeur);
        } catch (SQLException erreur) {
            throw new IllegalStateException("Impossible de modifier la catégorie dans SQLite.", erreur);
        }
        c.setNom(nom.trim());
        c.setDescription(texte);
        natures.put(id, valeur);
    }
    public void supprimer(int id) {
        Acces.admin(utilisateurs);
        Categorie c = trouver(id);
        if (annonces != null && annonces.categorieUtilisee(id))
            throw new IllegalStateException("Catégorie utilisée par des annonces : suppression impossible.");
        try {
            if (stockage != null) stockage.supprimer(id);
        } catch (SQLException erreur) {
            throw new IllegalStateException("Impossible de supprimer la catégorie dans SQLite.", erreur);
        }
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
