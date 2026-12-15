package service;

import java.io.IOException;
import java.io.InputStream;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.nio.channels.FileChannel;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.sql.SQLException;

public final class DonneesApplication implements Serializable, AutoCloseable {
    private static final long serialVersionUID = 1L;

    private final UtilisateurService utilisateurs = new UtilisateurService();
    private final CategorieService categories = new CategorieService(utilisateurs);
    private final NotificationService notifications = new NotificationService(utilisateurs);
    private final CorrespondanceService correspondances = new CorrespondanceService(utilisateurs, notifications);
    private final AnnonceService annonces = new AnnonceService(utilisateurs, categories, correspondances);
    private final DemandeService demandes = new DemandeService(utilisateurs, annonces, notifications);
    private SignalementService signalements;
    private DepotService depots;
    private java.util.HashMap<String, Integer> comptesSupabase;
    private java.util.HashMap<Integer, String> photosSupabase;
    private transient Path fichier;
    private transient FileChannel verrou;

    DonneesApplication() {}

    public static DonneesApplication ouvrir(Path fichier) throws IOException {
        Path destination = fichier.toAbsolutePath().normalize();
        var canal = FileChannel.open(destination.resolveSibling(destination.getFileName() + ".lock"),
                StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        try {
            if (canal.tryLock() == null) throw new IOException("ECOCITY est déjà ouvert avec cette sauvegarde.");
            var donnees = lire(destination);
            donnees.fichier = destination;
            donnees.verrou = canal;
            try {
                boolean migration = donnees.categories.ouvrirCatalogue(destination.resolveSibling("lostfound.db"));
                donnees.demandes.ouvrirPersistanceSQLite(destination.resolveSibling("lostfound.db"));
                if (migration && Files.exists(destination)) donnees.sauvegarder();
            } catch (SQLException erreur) {
                throw new IOException("Impossible d’initialiser les catégories ou les restitutions SQLite.", erreur);
            }
            return donnees;
        } catch (OverlappingFileLockException error) {
            canal.close();
            throw new IOException("ECOCITY est déjà ouvert avec cette sauvegarde.", error);
        } catch (IOException | RuntimeException error) {
            canal.close();
            throw error;
        }
    }

    private static DonneesApplication lire(Path fichier) throws IOException {
        if (Files.notExists(fichier)) return new DonneesApplication();
        return lireEtat(Files.newInputStream(fichier));
    }

    static DonneesApplication lireEtat(InputStream flux) throws IOException {
        try (var entree = new ObjectInputStream(flux)) {
            entree.setObjectInputFilter(ObjectInputFilter.Config.createFilter(
                    "maxdepth=40;maxarray=5242880;service.*;model.*;java.base/java.lang.*;java.base/java.util.*;!*"));
            if (entree.readObject() instanceof DonneesApplication donnees) return donnees;
            throw new IOException("Le fichier de sauvegarde ECOCITY est invalide.");
        } catch (ClassNotFoundException error) {
            throw new IOException("Le fichier de sauvegarde ECOCITY est incompatible.", error);
        }
    }

    void ouvrirCatalogues(Path base) throws SQLException {
        categories.ouvrirCatalogue(base);
        demandes.ouvrirPersistanceSQLite(base);
    }

    void ouvrirCataloguesPostgres(String url) throws SQLException {
        categories.ouvrirCatalogue(new database.CategoriesPostgres(url));
        demandes.ouvrirRestitutions(new database.RestitutionDAO(url));
    }

    public void sauvegarder() throws IOException {
        if (verrou == null || !verrou.isOpen()) throw new IOException("La sauvegarde ECOCITY est fermée.");
        Path temporaire = Files.createTempFile(fichier.getParent(), "ecocity-", ".tmp");
        try {
            try (var sortie = new ObjectOutputStream(Files.newOutputStream(temporaire))) {
                sortie.writeObject(this);
            }
            Files.move(temporaire, fichier, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporaire);
        }
    }

    @Override public void close() throws IOException {
        if (verrou != null) verrou.close();
    }

    int compteSupabase(String identite) {
        return comptesSupabase == null ? 0 : comptesSupabase.getOrDefault(identite, 0);
    }

    void associerCompteSupabase(String identite, int compte) {
        if (comptesSupabase == null) comptesSupabase = new java.util.HashMap<>();
        comptesSupabase.put(identite, compte);
    }

    String photoSupabase(int annonce) {
        return photosSupabase == null ? null : photosSupabase.get(annonce);
    }

    void associerPhotoSupabase(int annonce, String cle) {
        if (photosSupabase == null) photosSupabase = new java.util.HashMap<>();
        photosSupabase.put(annonce, cle);
        annonces.retirerPhotoLocale(annonce);
    }

    public UtilisateurService utilisateurs() { return utilisateurs; }
    public CategorieService categories() { return categories; }
    public AnnonceService annonces() { return annonces; }
    public DemandeService demandes() { return demandes; }
    public CorrespondanceService correspondances() { return correspondances; }
    public NotificationService notifications() { return notifications; }

    public DepotService depots() {
        if (depots == null) depots = new DepotService(utilisateurs, annonces, demandes, categories, notifications);
        return depots;
    }

    public SignalementService signalements() {
        if (signalements == null) signalements = new SignalementService(utilisateurs, annonces, notifications);
        return signalements;
    }

    public void initialiserAdmin(String nom, String prenom, String email, String motDePasse) {
        if (utilisateurs.aUnAdministrateur()) return;
        utilisateurs.creerAdmin(nom, prenom, email, motDePasse);
    }
}
