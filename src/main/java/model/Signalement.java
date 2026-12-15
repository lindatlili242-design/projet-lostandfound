package model;

import java.io.Serializable;
import java.util.Date;

public class Signalement implements Serializable {
    private static final long serialVersionUID = 1276798187096381475L;
    private Admin administrateur;
    private final int id;
    private final String motif;
    private final Date dateSignalement = new Date();
    private String statut = "EN_ATTENTE";
    private final Citoyen createur;
    private final Annonce annonce;

    public Signalement(int id, String motif, Citoyen createur, Annonce annonce) {
        this.id = id;
        this.motif = motif;
        this.createur = createur;
        this.annonce = annonce;
        createur.ajouterSignalement(this);
        annonce.ajouterSignalement(this);
    }
    public void traiter() { statut = "TRAITE"; }
    public void traiter(Admin auteur) {
        administrateur = auteur;
        traiter();
    }
    public Admin getAdministrateur() { return administrateur; }
    public int getId() { return id; }
    public String getMotif() { return motif; }
    public Date getDateSignalement() { return dateSignalement; }
    public String getStatut() { return statut; }
    public Citoyen getCreateur() { return createur; }
    public Annonce getAnnonce() { return annonce; }
}
