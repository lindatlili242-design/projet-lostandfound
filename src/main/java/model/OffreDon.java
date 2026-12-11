package model;

import java.util.Date;

public class OffreDon extends Annonce {

    private static final long serialVersionUID = 1L;

    private String etatObjet;

    public OffreDon(int id, String titre, String description, String localisation,
                    Date datePublication, StatutAnnonce statut,
                    Categorie categorie, int auteurId, String etatObjet) {
        super(id, titre, description, localisation, datePublication, statut, categorie, auteurId);
        this.etatObjet = etatObjet;
    }

    public String getEtatObjet() { return etatObjet; }
    public void setEtatObjet(String etatObjet) { this.etatObjet = etatObjet; }

    @Override
    public String getType() { return "DON"; }
}