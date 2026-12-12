package model;

import java.io.Serializable;
import java.util.Date;

public class Notification implements Serializable {

    private static final long serialVersionUID = 1L;

    private int id;
    private int destinataireId;   // l'utilisateur qui reçoit la notification
    private String contenu;
    private Date dateEnvoi;
    private boolean estLue;
    private int idCorrespondance;

    public Notification(int id, int destinataireId, String contenu) {
        this.id = id;
        this.destinataireId = destinataireId;
        this.contenu = contenu;
        this.dateEnvoi = new Date();
        this.estLue = false;
    }

    public int getId() { return id; }
    public int getDestinataireId() { return destinataireId; }
    public String getContenu() { return contenu; }
    public Date getDateEnvoi() { return dateEnvoi; }
    public boolean isEstLue() { return estLue; }
    public int getIdCorrespondance() { return idCorrespondance; }

    public void setIdCorrespondance(int idCorrespondance) { this.idCorrespondance = idCorrespondance; }

    public void setId(int id) { this.id = id; }

    public void marquerCommeLue() {
        this.estLue = true;
    }

    @Override
    public String toString() {
        return (estLue ? "[lue] " : "[NOUVEAU] ") + dateEnvoi + " - " + contenu;
    }

    public Notification(int id, int destinataireId, String contenu,
                        Date dateEnvoi, boolean estLue) {
        this.id = id;
        this.destinataireId = destinataireId;
        this.contenu = contenu;
        this.dateEnvoi = dateEnvoi;
        this.estLue = estLue;
    }

}