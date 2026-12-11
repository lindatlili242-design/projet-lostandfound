package model;

import java.util.Date;

public class AnnonceTrouvee extends Annonce {

    private static final long serialVersionUID = 1L;

    private Date dateTrouvaille;
    private String lieuTrouvaille;

    public AnnonceTrouvee(int id, String titre, String description, String localisation,
                          Date datePublication, StatutAnnonce statut,
                          Categorie categorie, int auteurId,
                          Date dateTrouvaille, String lieuTrouvaille) {
        super(id, titre, description, localisation, datePublication, statut, categorie, auteurId);
        this.dateTrouvaille = dateTrouvaille;
        this.lieuTrouvaille = lieuTrouvaille;
    }

    public Date getDateTrouvaille() { return dateTrouvaille; }
    public String getLieuTrouvaille() { return lieuTrouvaille; }
    public void setDateTrouvaille(Date dateTrouvaille) { this.dateTrouvaille = dateTrouvaille; }
    public void setLieuTrouvaille(String lieuTrouvaille) { this.lieuTrouvaille = lieuTrouvaille; }

    @Override
    public String getType() { return "TROUVE"; }
}