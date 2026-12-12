package model;

import java.io.Serializable;

// abstract : on ne crée jamais un "Utilisateur" seul, toujours une classe fille.
// Serializable : permet d'enregistrer les objets dans un fichier.
/** Classe mère : tout ce qui est commun aux comptes. */
public abstract class Utilisateur implements Serializable {
    // Numéro de version utilisé par la sérialisation
    private static final long serialVersionUID = 1L;

    // Attributs privés (encapsulation). final : l'identifiant ne change jamais.
    private final int id;
    private String nom;
    private String prenom;
    private String email;
    private String telephone;
    private String motDePasse;   // jamais le mot de passe en clair
    private boolean actif = true;

    // Constructeur protected : appelé seulement par les classes filles avec super(...)
    protected Utilisateur(int id, String nom, String prenom, String email,
                          String telephone, String motDePasse) {
        this.id = id;
        this.nom = nom;
        this.prenom = prenom;
        this.email = email;
        this.telephone = telephone;
        this.motDePasse = motDePasse;
    }

    /** Chaque classe fille donne son rôle (polymorphisme). */
    public abstract String getRole();

    // Getters : lire les attributs
    public int getId() { return id; }
    public String getNom() { return nom; }
    public String getPrenom() { return prenom; }
    public String getEmail() { return email; }
    public String getTelephone() { return telephone; }
    public String getMotDePasse() { return motDePasse; }
    public boolean isActif() { return actif; }

    // Setters : modifier les attributs autorisés
    public void setNom(String nom) { this.nom = nom; }
    public void setPrenom(String prenom) { this.prenom = prenom; }
    public void setTelephone(String telephone) { this.telephone = telephone; }
    public void setActif(boolean actif) { this.actif = actif; }
    public void actualiserEmpreinte(String empreinte) { this.motDePasse = empreinte; }

    // Texte affiché quand on imprime un utilisateur
    @Override
    public String toString() {
        return prenom + " " + nom + " (" + getRole() + ")";
    }
}

