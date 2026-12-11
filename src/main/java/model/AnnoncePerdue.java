package model;

import java.util.Date;

public class AnnoncePerdue extends Annonce {

    private static final long serialVersionUID = 1L;

    private Date datePerte;
    private String lieuPerte;

    public AnnoncePerdue(int id, String titre, String description, String localisation,
                         Date datePublication, StatutAnnonce statut,
                         Categorie categorie, int auteurId,
                         Date datePerte, String lieuPerte) {
        super(id, titre, description, localisation, datePublication, statut, categorie, auteurId);
        this.datePerte = datePerte;
        this.lieuPerte = lieuPerte;
    }

    public Date getDatePerte() { return datePerte; }
    public String getLieuPerte() { return lieuPerte; }
    public void setDatePerte(Date datePerte) { this.datePerte = datePerte; }
    public void setLieuPerte(String lieuPerte) { this.lieuPerte = lieuPerte; }

    @Override
    public String getType() { return "PERDU"; }
}