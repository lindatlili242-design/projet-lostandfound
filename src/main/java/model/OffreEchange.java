package model;

import java.util.Date;

public class OffreEchange extends Annonce {

    private static final long serialVersionUID = 1L;

    private String objetSouhaite;

    public OffreEchange(int id, String titre, String description, String localisation,
                        Date datePublication, StatutAnnonce statut,
                        Categorie categorie, int auteurId, String objetSouhaite) {
        super(id, titre, description, localisation, datePublication, statut, categorie, auteurId);
        this.objetSouhaite = objetSouhaite;
    }

    public String getObjetSouhaite() { return objetSouhaite; }
    public void setObjetSouhaite(String objetSouhaite) { this.objetSouhaite = objetSouhaite; }

    @Override
    public String getType() { return "ECHANGE"; }
}
