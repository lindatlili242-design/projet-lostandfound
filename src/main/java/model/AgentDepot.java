package model;

// Agent de dépôt : un utilisateur rattaché à un point de dépôt
public class AgentDepot extends Utilisateur {
    private static final long serialVersionUID = 1L;

    // À remplacer par la classe PointDepot quand elle sera prête
    private String pointDepot;

    // super(...) initialise la partie commune, puis on ajoute le point de dépôt
    public AgentDepot(int id, String nom, String prenom, String email,
                      String telephone, String motDePasseHache, String pointDepot) {
        super(id, nom, prenom, email, telephone, motDePasseHache);
        this.pointDepot = pointDepot;
    }

    public String getPointDepot() { return pointDepot; }
    public void setPointDepot(String pointDepot) { this.pointDepot = pointDepot; }

    // Rôle propre à cette classe
    @Override
    public String getRole() { return "Agent de dépôt"; }
}
