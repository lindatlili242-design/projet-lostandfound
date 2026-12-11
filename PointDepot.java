package model;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class PointDepot implements Serializable {
    private final int id;
    private String nom;
    private String adresse;
    private final List<AnnonceTrouvee> objets = new ArrayList<>();

    public PointDepot(int id, String nom, String adresse) {
        this.id = id;
        this.nom = nom;
        this.adresse = adresse;
    }
    void ajouter(AnnonceTrouvee a) { if (!objets.contains(a)) objets.add(a); }
    void retirer(AnnonceTrouvee a) { objets.remove(a); }
    public boolean contient(AnnonceTrouvee a) { return objets.contains(a); }
    public List<AnnonceTrouvee> getObjets() { return List.copyOf(objets); }
    public int getId() { return id; }
    public String getNom() { return nom; }
    public String getAdresse() { return adresse; }
    public void setNom(String nom) { this.nom = nom; }
    public void setAdresse(String adresse) { this.adresse = adresse; }
}
