package model;

import java.io.Serializable;
import java.util.List;

public class TableauDeBord implements IStatistique, Serializable {
    private final List<Utilisateur> utilisateurs;
    private final List<Annonce> annonces;
    private int nombreUtilisateurs, nombreAnnonces, nombreDons, nombreEchanges;

    public TableauDeBord(List<Utilisateur> utilisateurs, List<Annonce> annonces) {
        this.utilisateurs = utilisateurs;
        this.annonces = annonces;
    }
    @Override public void calculerStatistiques() {
        nombreUtilisateurs = utilisateurs.size();
        nombreAnnonces = annonces.size();
        nombreDons = (int) annonces.stream().filter(a -> a instanceof OffreDon).count();
        nombreEchanges = (int) annonces.stream().filter(a -> a instanceof OffreEchange).count();
    }
    @Override public void actualiserStatistiques() { calculerStatistiques(); }
    public void afficherStatistiques() {
        System.out.println("Utilisateurs: " + nombreUtilisateurs + ", annonces: " + nombreAnnonces
                + ", dons: " + nombreDons + ", échanges: " + nombreEchanges);
    }
    public int getNombreUtilisateurs() { return nombreUtilisateurs; }
    public int getNombreAnnonces() { return nombreAnnonces; }
    public int getNombreDons() { return nombreDons; }
    public int getNombreEchanges() { return nombreEchanges; }
}
