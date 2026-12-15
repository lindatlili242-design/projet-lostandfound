package service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import javax.imageio.ImageIO;
import java.util.Date;
import model.*;
import model.Admin;
import model.AgentDepot;
import model.Annonce;
import model.AnnoncePerdue;
import model.AnnonceTrouvee;
import model.Citoyen;
import model.OffreDon;
import model.OffreEchange;
import model.StatutAnnonce;
import model.Utilisateur;

// BF01, 02, 05, 06, 07, 10, 11, 12, 15, 18, 22 : tout ce qui concerne les annonces
public class AnnonceService implements java.io.Serializable {
    private static final long serialVersionUID = 1L;
    private static final long UN_JOUR = 86_400_000L;
    private static final int TAILLE_PHOTO_MAX = 5 * 1024 * 1024;

    private final UtilisateurService utilisateurs;
    private final CategorieService categories;
    private final CorrespondanceService correspondances;
    private final ArrayList<Annonce> annonces = new ArrayList<>();
    private final HashMap<Integer, byte[]> photos = new HashMap<>();
    private int prochainId = 1;

    public AnnonceService(UtilisateurService utilisateurs, CategorieService categories,
                          CorrespondanceService correspondances) {
        this.utilisateurs = utilisateurs;
        this.categories = categories;
        this.correspondances = correspondances;
        categories.lierAnnonces(this);
    }

    // ===== Publication (citoyen connecté) =====

    // BF05
    public AnnoncePerdue publierPerdu(String titre, String description, int categorieId,
                                      Date datePerte, String lieuPerte) {
        return publierPerdu(titre, description, categorieId, datePerte, lieuPerte, null);
    }

    public AnnoncePerdue publierPerdu(String titre, String description, int categorieId,
                                      Date datePerte, String lieuPerte, Path photo) {
        Citoyen auteur = Acces.citoyen(utilisateurs);
        verifier(titre, description, lieuPerte);
        verifierDate(datePerte, "La date de perte");
        return enregistrerAvecPhoto(new AnnoncePerdue(prochainId, titre.trim(), description.trim(), lieuPerte.trim(),
                new Date(), StatutAnnonce.DISPONIBLE, categories.trouver(categorieId), auteur.getId(),
                datePerte, lieuPerte.trim()), photo);
    }
    // BF06
    public AnnonceTrouvee publierTrouve(String titre, String description, int categorieId,
                                        Date dateTrouvaille, String lieuTrouvaille) {
        return publierTrouve(titre, description, categorieId, dateTrouvaille, lieuTrouvaille, null);
    }

    public AnnonceTrouvee publierTrouve(String titre, String description, int categorieId,
                                        Date dateTrouvaille, String lieuTrouvaille, Path photo) {
        Citoyen auteur = Acces.citoyen(utilisateurs);
        verifier(titre, description, lieuTrouvaille);
        verifierDate(dateTrouvaille, "La date de trouvaille");
        return enregistrerAvecPhoto(new AnnonceTrouvee(prochainId, titre.trim(), description.trim(), lieuTrouvaille.trim(),
                new Date(), StatutAnnonce.DISPONIBLE, categories.trouver(categorieId), auteur.getId(),
                dateTrouvaille, lieuTrouvaille.trim()), photo);
    }
    // BF12
    public OffreDon publierDon(String titre, String description, int categorieId,
                               String localisation, String etatObjet) {
        Citoyen auteur = Acces.citoyen(utilisateurs);
        verifier(titre, description, localisation);
        Acces.texte(etatObjet, "L'état de l'objet");
        return enregistrer(new OffreDon(prochainId, titre.trim(), description.trim(), localisation.trim(),
                new Date(), StatutAnnonce.DISPONIBLE, categories.trouver(categorieId), auteur.getId(),
                etatObjet.trim()));
    }
    // BF15
    public OffreEchange publierEchange(String titre, String description, int categorieId,
                                       String localisation, String objetSouhaite) {
        Citoyen auteur = Acces.citoyen(utilisateurs);
        verifier(titre, description, localisation);
        Acces.texte(objetSouhaite, "L'objet souhaité");
        return enregistrer(new OffreEchange(prochainId, titre.trim(), description.trim(), localisation.trim(),
                new Date(), StatutAnnonce.DISPONIBLE, categories.trouver(categorieId), auteur.getId(),
                objetSouhaite.trim()));
    }

    // ===== Consultation (ouverte aux visiteurs) =====

    // BF01 : les annonces encore actives
    public ArrayList<Annonce> consulter() {
        ArrayList<Annonce> r = new ArrayList<>();
        for (Annonce a : annonces) if (a.getStatut() == StatutAnnonce.DISPONIBLE || a.getStatut() == StatutAnnonce.RESERVEE) r.add(a);
        return r;
    }
    // BF02 : recherche et filtres (tous les paramètres sont facultatifs : mettre null pour ignorer)
    // type : "PERDU", "TROUVE", "DON" ou "ECHANGE"
    public ArrayList<Annonce> rechercher(String motCle, String type, Integer categorieId,
                                         Date du, Date au, String lieu) {
        ArrayList<Annonce> r = new ArrayList<>();
        for (Annonce a : consulter()) {
            if (!vide(type) && !a.getType().equalsIgnoreCase(type)) continue;
            if (categorieId != null && a.getCategorie().getId() != categorieId) continue;
            if (!vide(motCle) && !contient(texteRecherche(a), motCle)) continue;
            if (!vide(lieu) && !contient(a.getLocalisation(), lieu)) continue;
            Date d = dateEvenement(a);
            if (du != null && d.before(du)) continue;
            if (au != null && d.getTime() >= au.getTime() + UN_JOUR) continue;
            r.add(a);
        }
        return r;
    }
    // BF07 : détails d'une annonce. La description d'un objet trouvé reste masquée au public
    public String consulterDetails(int id) {
        Annonce a = trouver(id);
        Utilisateur u = utilisateurs.getConnecte();
        if (a.getStatut() == StatutAnnonce.EN_ATTENTE && !(u instanceof Admin)
                && (u == null || u.getId() != a.getAuteurId()))
            throw new IllegalStateException("Annonce en attente de validation.");
        boolean autorise = u != null
                && (u.getId() == a.getAuteurId() || u instanceof Admin || u instanceof AgentDepot);
        if (a instanceof AnnonceTrouvee && !autorise) {
            AnnonceTrouvee t = (AnnonceTrouvee) a;
            return "ID : " + a.getId() + "\nType : TROUVE\nTitre : " + a.getTitre()
                    + "\nLieu : " + t.getLieuTrouvaille() + "\nDate : " + t.getDateTrouvaille()
                    + "\nCatégorie : " + a.getCategorie() + "\nStatut : " + a.getStatut()
                    + "\n(description détaillée masquée pour limiter les fausses réclamations)";
        }
        return a.afficherDetails();
    }

    // ===== Gestion de ses propres annonces =====

    // BF18
    public ArrayList<Annonce> mesAnnonces() {
        int id = Acces.citoyen(utilisateurs).getId();
        ArrayList<Annonce> r = new ArrayList<>();
        for (Annonce a : annonces) if (a.getAuteurId() == id) r.add(a);
        return r;
    }
    // BF10
    public void modifier(int id, String titre, String description, String localisation) {
        Annonce a = annonceDuConnecte(id);
        if (a.getStatut() == StatutAnnonce.CLOTUREE) throw new IllegalStateException("Annonce clôturée.");
        verifier(titre, description, localisation);
        a.modifier(titre.trim(), description.trim(), localisation.trim());
        if (a instanceof AnnoncePerdue) ((AnnoncePerdue) a).setLieuPerte(localisation.trim());
        if (a instanceof AnnonceTrouvee) ((AnnonceTrouvee) a).setLieuTrouvaille(localisation.trim());
    }
    // BF10 (le propriétaire) et BF22 (l'administrateur)
    public void supprimer(int id) {
        Annonce a = trouver(id);
        Utilisateur u = Acces.connecte(utilisateurs);
        if (u.getId() != a.getAuteurId() && !(u instanceof Admin))
            throw new IllegalStateException("Vous ne pouvez pas supprimer cette annonce.");
        a.supprimer();
        annonces.remove(a);
        photos.remove(id);
        correspondances.retirer(a);
    }
    // BF11 : objet retrouvé, restitué ou plus disponible
    public void cloturer(int id) {
        Annonce a = annonceDuConnecte(id);
        cloturerAnnonce(a);
    }

    void cloturerAnnonce(Annonce annonce) {
        annonce.setStatut(StatutAnnonce.CLOTUREE);
        correspondances.retirer(annonce);
    }

    void cloturerRestitution(Annonce annonce) {
        if (trouver(annonce.getId()) != annonce)
            throw new IllegalArgumentException("Cette annonce n'appartient pas à ce contexte.");
        if (annonce.getStatut() != StatutAnnonce.RESERVEE)
            throw new IllegalStateException("L'annonce doit être réservée avant sa restitution.");
        cloturerAnnonce(annonce);
    }

    // ===== Administration (BF22) =====

    public ArrayList<Annonce> listerTout() {
        Acces.admin(utilisateurs);
        return new ArrayList<>(annonces);
    }

    public ArrayList<Annonce> rechercherAdmin(String motCle, StatutAnnonce statut) {
        ArrayList<Annonce> resultat = new ArrayList<>();
        for (Annonce a : listerTout()) {
            if (statut != null && a.getStatut() != statut) continue;
            if (!vide(motCle) && !contient(texteComplet(a), motCle)) continue;
            resultat.add(a);
        }
        return resultat;
    }

    public void valider(int id) {
        Acces.admin(utilisateurs);
        Annonce a = trouver(id);
        if (a.getStatut() != StatutAnnonce.EN_ATTENTE)
            throw new IllegalStateException("Seule une annonce en attente peut être validée.");
        a.publier();
        correspondances.detecter(a, annonces);
    }

    // ===== Outils pour les autres services =====

    public Annonce trouver(int id) {
        for (Annonce a : annonces) if (a.getId() == id) return a;
        throw new IllegalArgumentException("Annonce introuvable.");
    }
    boolean categorieUtilisee(int categorieId) {
        for (Annonce a : annonces) if (a.getCategorie().getId() == categorieId) return true;
        return false;
    }
    // La vraie liste (pas une copie) : utilisée par le tableau de bord
    ArrayList<Annonce> liste() { return annonces; }

    void retirerPhotoLocale(int annonceId) {
        photos.remove(annonceId);
    }

    public byte[] photo(int annonceId) {
        Annonce annonce = trouver(annonceId);
        Utilisateur utilisateur = utilisateurs.getConnecte();
        if (annonce.getStatut() == StatutAnnonce.EN_ATTENTE && !(utilisateur instanceof Admin)
                && (utilisateur == null || utilisateur.getId() != annonce.getAuteurId())) return null;
        byte[] image = photos.get(annonceId);
        return image == null ? null : image.clone();
    }

    // ===== Méthodes privées =====

    private <T extends Annonce> T enregistrerAvecPhoto(T annonce, Path fichier) {
        byte[] image = fichier == null ? null : lirePhoto(fichier);
        T publiee = enregistrer(annonce);
        if (image != null) photos.put(publiee.getId(), image);
        return publiee;
    }

    private byte[] lirePhoto(Path fichier) {
        try (var entree = Files.newInputStream(fichier)) {
            byte[] image = entree.readNBytes(TAILLE_PHOTO_MAX + 1);
            if (image.length > TAILLE_PHOTO_MAX)
                throw new IllegalArgumentException("La photo doit faire au maximum 5 Mo.");
            try (var flux = ImageIO.createImageInputStream(new ByteArrayInputStream(image))) {
                var lecteurs = ImageIO.getImageReaders(flux);
                if (!lecteurs.hasNext()) throw new IllegalArgumentException("Choisissez une photo PNG ou JPEG valide.");
                var lecteur = lecteurs.next();
                try {
                    String format = lecteur.getFormatName();
                    if (!"PNG".equalsIgnoreCase(format) && !"JPEG".equalsIgnoreCase(format))
                        throw new IllegalArgumentException("Choisissez une photo PNG ou JPEG.");
                    lecteur.setInput(flux);
                    if ((long) lecteur.getWidth(0) * lecteur.getHeight(0) > 20_000_000L)
                        throw new IllegalArgumentException("Les dimensions de la photo sont trop grandes.");
                    lecteur.read(0);
                    return image;
                } finally {
                    lecteur.dispose();
                }
            }
        } catch (IOException error) {
            throw new IllegalArgumentException("Impossible de lire la photo sélectionnée.", error);
        }
    }

    private <T extends Annonce> T enregistrer(T a) {
        a.publier();
        prochainId++;
        annonces.add(a);
        if (a instanceof AnnoncePerdue || a instanceof AnnonceTrouvee)
            correspondances.detecter(a, new ArrayList<>(annonces));   // BF24
        return a;
    }
    private Annonce annonceDuConnecte(int id) {
        Annonce a = trouver(id);
        if (Acces.citoyen(utilisateurs).getId() != a.getAuteurId())
            throw new IllegalStateException("Ce n'est pas votre annonce.");
        return a;
    }
    private void verifier(String titre, String description, String lieu) {
        Acces.texte(titre, "Le titre");
        Acces.texte(description, "La description");
        Acces.texte(lieu, "Le lieu");
    }
    private void verifierDate(Date d, String champ) {
        if (d == null) throw new IllegalArgumentException(champ + " obligatoire.");
        if (d.after(new Date())) throw new IllegalArgumentException(champ + " ne peut pas être dans le futur.");
    }
    private boolean vide(String s) { return s == null || s.isBlank(); }
    private boolean contient(String texte, String mot) {
        return texte.toLowerCase().contains(mot.trim().toLowerCase());
    }
    // On ne cherche pas dans la description d'un objet trouvé (elle est masquée)
    private String texteRecherche(Annonce a) {
        return a instanceof AnnonceTrouvee ? a.getTitre() : texteComplet(a);
    }
    private String texteComplet(Annonce a) {
        return a.getTitre() + " " + a.getDescription();
    }
    private Date dateEvenement(Annonce a) {
        if (a instanceof AnnoncePerdue) return ((AnnoncePerdue) a).getDatePerte();
        if (a instanceof AnnonceTrouvee) return ((AnnonceTrouvee) a).getDateTrouvaille();
        return a.getDatePublication();
    }
}
