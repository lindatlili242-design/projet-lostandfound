package model;

import java.io.Serializable;
import java.util.Date;

public abstract class Annonce implements IPubliable, Serializable {

    private static final long serialVersionUID = 1L;

    protected int id;
    protected String titre;
    protected String description;
    protected String localisation;
    protected Date datePublication;
    protected StatutAnnonce statut;
    protected Categorie categorie;
    protected int auteurId;
    private PointDepot pointDepotPrevu;
    private final java.util.ArrayList<Signalement> signalements = new java.util.ArrayList<>();

    public void ajouterSignalement(Signalement signalement) {
        signalements.add(signalement);
    }

    public Annonce(int id, String titre, String description, String localisation,
                   Date datePublication, StatutAnnonce statut,
                   Categorie categorie, int auteurId) {
        this.id = id;
        this.titre = titre;
        this.description = description;
        this.localisation = localisation;
        this.datePublication = datePublication;
        this.statut = statut;
        this.categorie = categorie;
        this.auteurId = auteurId;
    }

    // Getters
    public int getId() { return id; }
    public String getTitre() { return titre; }
    public String getDescription() { return description; }
    public String getLocalisation() { return localisation; }
    public Date getDatePublication() { return datePublication; }
    public StatutAnnonce getStatut() { return statut; }
    public Categorie getCategorie() { return categorie; }
    public int getAuteurId() { return auteurId; }

    public PointDepot getPointDepotPrevu() { return pointDepotPrevu; }
    public void setPointDepotPrevu(PointDepot point) { pointDepotPrevu = point; }

    // Setters
    public void setId(int id) { this.id = id; }
    public void setTitre(String titre) { this.titre = titre; }
    public void setDescription(String description) { this.description = description; }
    public void setLocalisation(String localisation) { this.localisation = localisation; }
    public void setDatePublication(Date datePublication) { this.datePublication = datePublication; }
    public void setStatut(StatutAnnonce statut) { this.statut = statut; }
    public void setCategorie(Categorie categorie) { this.categorie = categorie; }

    // Chaque sous-classe donne son type
    public abstract String getType();

    @Override
    public void publier() {
        this.statut = StatutAnnonce.DISPONIBLE;
        if (this.datePublication == null) {
            this.datePublication = new Date();
        }
    }

    @Override
    public void modifier(String titre, String description, String localisation) {
        this.titre = titre;
        this.description = description;
        this.localisation = localisation;
    }

    public void supprimer() {
        this.statut = StatutAnnonce.CLOTUREE;
    }

    public String afficherDetails() {
        return toString();
    }


    // Appelée quand une demande est acceptée : l'objet n'est plus disponible
    public void reserver() {
        this.statut = StatutAnnonce.RESERVEE;
    }

    // Appelée quand une demande est refusée ou annulée : l'objet redevient disponible
    public void liberer() {
        this.statut = StatutAnnonce.DISPONIBLE;
    }

    @Override
    public String toString() {
        return "ID : " + id +
                "\nType : " + getType() +
                "\nTitre : " + titre +
                "\nDescription : " + description +
                "\nLocalisation : " + localisation +
                "\nCatégorie : " + categorie +
                "\nDate de publication : " + datePublication +
                "\nStatut : " + statut;
    }
}