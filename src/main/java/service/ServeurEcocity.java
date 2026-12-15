package service;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import distant.Protocole;
import model.Annonce;
import model.Citoyen;
import model.Utilisateur;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

public final class ServeurEcocity {
    private static final Gson JSON = new Gson();
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final ZoneId FUSEAU = ZoneId.of("Africa/Tunis");
    private static final int TAILLE_REQUETE = 7 * 1024 * 1024;
    private final BaseServeur base;
    private final Supabase supabase;
    private final Map<String, Autorisation> sessions = new HashMap<>();

    private record Autorisation(int utilisateur, Instant expiration) {}
    private record Reponse(Object contenu, boolean sauvegarder) {}

    private ServeurEcocity(BaseServeur base, Supabase supabase) {
        this.base = base;
        this.supabase = supabase;
    }

    public static void main(String[] args) throws IOException, SQLException {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        Path repertoire = Path.of(System.getenv().getOrDefault("ECOCITY_SERVER_DIR", "data-serveur"));
        Files.createDirectories(repertoire);
        String urlBase = System.getenv("ECOCITY_POSTGRES_JDBC_URL");
        String motDePasseBase = System.getenv("ECOCITY_SUPABASE_DB_PASSWORD");
        if ((urlBase == null || urlBase.isBlank()) && motDePasseBase != null && !motDePasseBase.isBlank()) {
            String pooler = System.getenv("ECOCITY_SUPABASE_DB_HOST");
            String utilisateurBase = System.getenv("ECOCITY_SUPABASE_DB_USER");
            if (pooler == null || !pooler.matches("[a-z0-9-]+\\.pooler\\.supabase\\.com")
                    || utilisateurBase == null || !utilisateurBase.matches("postgres\\.[a-z0-9]+"))
                throw new IllegalArgumentException("Paramètres du pooler Supabase invalides.");
            urlBase = "jdbc:postgresql://" + pooler + ":5432/postgres?user=" + utilisateurBase
                    + "&sslmode=verify-full&sslrootcert=/app/prod-ca-2021.crt&password="
                    + java.net.URLEncoder.encode(motDePasseBase, StandardCharsets.UTF_8);
        }
        if ("true".equals(System.getenv("RENDER")) && (urlBase == null || urlBase.isBlank()))
            throw new IllegalStateException("Configurez PostgreSQL sur Render avant de démarrer.");
        if (urlBase != null && !urlBase.startsWith("jdbc:postgresql://"))
            throw new IllegalArgumentException("L’adresse PostgreSQL doit être une URL JDBC.");
        var base = new BaseServeur(repertoire.resolve("ecocity.sqlite"), urlBase);
        var donnees = base.charger();
        String email = System.getenv("ECOCITY_SERVER_ADMIN_EMAIL");
        String motDePasse = System.getenv("ECOCITY_SERVER_ADMIN_PASSWORD");
        if (email != null || motDePasse != null) {
            if (email == null || motDePasse == null) throw new IllegalStateException("Renseignez les deux paramètres du compte admin.");
            donnees.initialiserAdmin("Admin", "ECOCITY", courriel(email), motDePasse);
        }
        base.sauvegarder(donnees);
        String supabaseUrl = System.getenv("ECOCITY_SUPABASE_URL");
        if ("true".equals(System.getenv("RENDER")) && (supabaseUrl == null || supabaseUrl.isBlank()))
            throw new IllegalStateException("Configurez Supabase Auth et Storage sur Render.");
        var supabase = supabaseUrl == null || supabaseUrl.isBlank() ? null : new Supabase(supabaseUrl,
                System.getenv("ECOCITY_SUPABASE_PUBLISHABLE_KEY"), System.getenv("ECOCITY_SUPABASE_SECRET_KEY"));
        var application = new ServeurEcocity(base, supabase);
        var serveur = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 64);
        serveur.setExecutor(java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor());
        serveur.createContext("/health", requete -> {
            try (requete) {
                envoyer(requete, "/health".equals(requete.getRequestURI().getPath()) ? 200 : 404,
                        new Protocole.Texte("OK"));
            }
        });
        serveur.createContext("/", requete -> {
            if ("/".equals(requete.getRequestURI().getPath())) {
                try (requete) { envoyer(requete, 200, new Protocole.Texte("ECOCITY")); }
            } else {
                application.traiter(requete);
            }
        });
        serveur.start();
        System.out.println("ECOCITY écoute sur le port " + serveur.getAddress().getPort());
    }

    private synchronized void traiter(HttpExchange requete) throws IOException {
        try (requete) {
            try {
                try (var donnees = base.charger()) {
                    String jeton = jeton(requete);
                    Instant maintenant = Instant.now();
                    sessions.values().removeIf(session -> !session.expiration().isAfter(maintenant));
                    var session = sessions.get(jeton);
                    if (!jeton.isEmpty() && (session == null || !donnees.utilisateurs().reprendreSession(session.utilisateur()))) {
                        sessions.remove(jeton);
                        envoyer(requete, 401, new Protocole.Erreur("Session expirée. Reconnecte-toi."));
                        return;
                    }
                    var reponse = router(requete, donnees, jeton);
                    if (reponse.sauvegarder()) base.sauvegarder(donnees);
                    if (reponse.contenu() instanceof Protocole.Session nouvelle) {
                        sessions.put(nouvelle.jeton(), new Autorisation(nouvelle.id(), maintenant.plus(12, ChronoUnit.HOURS)));
                    }
                    envoyer(requete, 200, reponse.contenu());
                }
            } catch (JsonParseException | IllegalArgumentException erreur) {
                envoyer(requete, 400, new Protocole.Erreur(erreur.getMessage()));
            } catch (IllegalStateException erreur) {
                envoyer(requete, 409, new Protocole.Erreur(erreur.getMessage()));
            } catch (IOException | SQLException erreur) {
                System.err.println("Échec de la requête ECOCITY (" + erreur.getClass().getSimpleName() + ")");
                envoyer(requete, 500, new Protocole.Erreur("Le serveur n’a pas pu terminer cette opération."));
            }
        }
    }

    private Reponse router(HttpExchange requete, DonneesApplication data, String jeton) throws IOException {
        String route = requete.getRequestMethod() + " " + requete.getRequestURI().getPath();
        return switch (route) {
            case "GET /annonces" -> new Reponse(new Protocole.Catalogue(
                    data.categories().lister().stream().map(c -> new Protocole.Categorie(c.getId(), c.getNom())).toList(),
                    data.annonces().consulter().reversed().stream().map(a -> annonce(data, a)).toList(),
                    data.depots().pointsDisponibles().stream().map(GestionServeur::point).toList()), false);
            case "POST /inscription" -> {
                var formulaire = lire(requete, Protocole.Inscription.class);
                String email = courriel(formulaire.email());
                String secret = texte(formulaire.motDePasse(), 128);
                if (supabase != null) {
                    supabase.inscrire(email, secret, new Supabase.Profil(texte(formulaire.nom(), 100),
                            texte(formulaire.prenom(), 100), texte(formulaire.telephone(), 40)));
                    yield connexionSupabase(data, email, secret);
                }
                data.utilisateurs().inscrire(texte(formulaire.nom(), 100), texte(formulaire.prenom(), 100), email,
                        texte(formulaire.telephone(), 40), secret);
                yield connexion(data, email, secret, "CITOYEN");
            }
            case "POST /connexion" -> {
                var formulaire = lire(requete, Protocole.Connexion.class);
                String email = courriel(formulaire.email());
                String secret = texte(formulaire.motDePasse(), 128);
                if (supabase != null && ("CITOYEN".equals(formulaire.role()) || formulaire.role() == null
                        || formulaire.role().isEmpty())) yield connexionSupabase(data, email, secret);
                yield connexion(data, email, secret, formulaire.role());
            }
            case "POST /deconnexion" -> {
                sessions.remove(jeton);
                yield new Reponse(new Protocole.Texte("Déconnecté."), false);
            }
            case "POST /annonces" -> {
                Acces.citoyen(data.utilisateurs());
                var publication = publier(data, lire(requete, Protocole.Publication.class));
                byte[] photo = data.annonces().photo(publication.getId());
                if (supabase != null && photo != null)
                    data.associerPhotoSupabase(publication.getId(), supabase.stocker(photo));
                yield new Reponse(annonce(data, publication), true);
            }
            case "GET /demandes" -> {
                var compte = Acces.connecte(data.utilisateurs());
                yield new Reponse(new Protocole.Demandes(
                        data.demandes().recues().reversed().stream()
                                .filter(d -> GestionServeur.agentAutorise(data, d))
                                .map(d -> demande(data, d, true)).toList(),
                        compte instanceof Citoyen ? data.demandes().mesDemandes().reversed().stream()
                                .map(d -> demande(data, d, false)).toList() : java.util.List.of()), false);
            }
            case "POST /demandes" -> {
                var formulaire = lire(requete, Protocole.Demande.class);
                int id = formulaire.annonceId();
                String message = texte(formulaire.message(), 2000);
                switch (data.annonces().trouver(id).getType()) {
                    case "TROUVE" -> data.demandes().reclamer(id, message, texte(formulaire.preuve(), 2000));
                    case "DON" -> data.demandes().demanderDon(id, message);
                    case "ECHANGE" -> data.demandes().proposerEchange(id, message);
                    default -> throw new IllegalArgumentException("Cette annonce ne permet pas de demande.");
                }
                yield new Reponse(new Protocole.Texte("Demande envoyée."), true);
            }
            case "GET /notifications" -> {
                Acces.connecte(data.utilisateurs());
                yield new Reponse(new Protocole.Notifications(data.notifications().mesNotifications().reversed().stream()
                        .map(n -> new Protocole.Notification(n.getId(), n.getContenu(), n.isEstLue(), n.getIdCorrespondance()))
                        .toList()), true);
            }
            case "GET /administration" -> new Reponse(GestionServeur.administration(data), false);
            case "GET /depot" -> new Reponse(GestionServeur.depot(data), false);
            case "POST /notifications/toutes-lues" -> {
                Acces.connecte(data.utilisateurs());
                data.notifications().marquerToutesLues();
                yield new Reponse(new Protocole.Texte("Notifications lues."), true);
            }
            default -> detail(route, data, requete);
        };
    }

    private Reponse detail(String route, DonneesApplication data, HttpExchange requete) throws IOException {
        if (route.startsWith("GET /administration/") || route.startsWith("POST /administration/")
                || route.startsWith("POST /depot/") || route.startsWith("POST /signalements/")) {
            return new Reponse(GestionServeur.action(route, data, requete), route.startsWith("POST "));
        }
        if (route.startsWith("POST /demandes/")) {
            int id = numero(route, "POST /demandes/");
            var traitement = lire(requete, Protocole.Traitement.class);
            var demande = data.demandes().trouver(id);
            if (!GestionServeur.agentAutorise(data, demande))
                throw new IllegalStateException("Cette réclamation concerne un autre point de dépôt.");
            switch (texte(traitement.action(), 20)) {
                case "accepter" -> data.demandes().accepter(id);
                case "refuser" -> data.demandes().refuser(id, texte(traitement.motif(), 2000));
                case "annuler" -> data.demandes().annuler(id);
                case "remettre" -> {
                    if (demande instanceof model.DemandeRestitution) data.depots().confirmerRemise(id);
                    else data.demandes().confirmerRestitution(id);
                }
                default -> throw new IllegalArgumentException("Action inconnue.");
            }
            return new Reponse(new Protocole.Texte("Demande mise à jour."), true);
        }
        if (route.startsWith("GET /annonces/")) {
            int id = numero(route, "GET /annonces/");
            var a = data.annonces().consulter().stream().filter(item -> item.getId() == id).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Annonce indisponible."));
            String clePhoto = data.photoSupabase(id);
            byte[] photo = supabase != null && clePhoto != null ? supabase.lirePhoto(clePhoto) : data.annonces().photo(id);
            return new Reponse(new Protocole.Fiche(annonce(data, a), data.annonces().consulterDetails(id),
                    photo == null ? null : Base64.getEncoder().encodeToString(photo), data.demandes().peutDemander(a)), false);
        }
        if (route.startsWith("GET /correspondances/")) {
            return new Reponse(new Protocole.Texte(data.correspondances().consulterDetails(
                    numero(route, "GET /correspondances/"))), false);
        }
        if (route.startsWith("POST /notifications/lue/")) {
            data.notifications().marquerLue(numero(route, "POST /notifications/lue/"));
            return new Reponse(new Protocole.Texte("Notification lue."), true);
        }
        throw new IllegalArgumentException("Action inconnue.");
    }

    private static Protocole.DemandeAffichee demande(DonneesApplication data, model.Demande d, boolean recue) {
        boolean agent = data.utilisateurs().getConnecte() instanceof model.AgentDepot;
        boolean restitution = d instanceof model.DemandeRestitution;
        boolean remise = recue && d.getStatut() == model.StatutDemande.ACCEPTEE
                && d.getAnnonce().getStatut() == model.StatutAnnonce.RESERVEE
                && (restitution ? agent && GestionServeur.agentAutorise(data, d) : !agent);
        return new Protocole.DemandeAffichee(d.getId(), d.getAnnonce().getTitre(), d.getAnnonce().getType(),
                d.getStatut().name(), d.getMessage(),
                d instanceof model.DemandeRestitution preuve ? preuve.getPreuve() : "", remise);
    }

    static int numero(String route, String prefixe) {
        return Integer.parseInt(route.substring(prefixe.length()));
    }

    private static Reponse connexion(DonneesApplication donnees, String email, String secret, String role) {
        var comptes = donnees.utilisateurs();
        Utilisateur utilisateur = switch (role == null ? "" : role) {
            case "CITOYEN" -> comptes.authentifierCitoyen(email, secret);
            case "AGENT" -> comptes.authentifierAgent(email, secret);
            case "ADMIN" -> comptes.authentifierAdmin(email, secret);
            case "" -> comptes.authentifier(email, secret);
            default -> throw new IllegalArgumentException("Rôle inconnu.");
        };
        if (utilisateur == null) throw new IllegalStateException("Identifiants incorrects ou compte inactif.");
        return nouvelleSession(utilisateur);
    }

    private Reponse connexionSupabase(DonneesApplication data, String email, String secret) throws IOException {
        var identite = supabase.connecter(email, secret);
        int compte = data.compteSupabase(identite.id());
        if (compte == 0) {
            var profil = identite.user_metadata();
            if (profil == null) throw new IllegalStateException("Profil ECOCITY incomplet.");
            var citoyen = data.utilisateurs().inscrire(texte(profil.nom(), 100), texte(profil.prenom(), 100), email,
                    texte(profil.telephone(), 40), java.util.UUID.randomUUID().toString());
            compte = citoyen.getId();
            data.associerCompteSupabase(identite.id(), compte);
        }
        if (!data.utilisateurs().reprendreSession(compte))
            throw new IllegalStateException("Compte ECOCITY inactif.");
        return nouvelleSession(Acces.citoyen(data.utilisateurs()));
    }

    private static Reponse nouvelleSession(Utilisateur utilisateur) {
        byte[] octets = new byte[32];
        RANDOM.nextBytes(octets);
        String jeton = Base64.getUrlEncoder().withoutPadding().encodeToString(octets);
        return new Reponse(new Protocole.Session(jeton, utilisateur.getId(),
                utilisateur.getPrenom(), utilisateur.getRole()), true);
    }

    private static Annonce publier(DonneesApplication data, Protocole.Publication p) throws IOException {
        String titre = texte(p.titre(), 160);
        String description = texte(p.description(), 4000);
        String lieu = texte(p.lieu(), 160);
        String complement = texte(p.complement(), 300);
        var point = p.pointId() == null ? null : GestionServeur.trouverPoint(data, p.pointId());
        if (point != null && !("TROUVE".equals(p.type()) || "DON".equals(p.type())))
            throw new IllegalArgumentException("Point de dépôt réservé aux objets trouvés et aux dons.");
        Path photo = null;
        try {
            if (p.photo() != null && !p.photo().isEmpty()) {
                byte[] image = Base64.getDecoder().decode(p.photo());
                if (image.length > 5 * 1024 * 1024) throw new IllegalArgumentException("Photo trop volumineuse.");
                photo = Files.createTempFile("ecocity-photo-", ".image");
                Files.write(photo, image);
            }
            return switch (texte(p.type(), 12)) {
                case "PERDU" -> data.annonces().publierPerdu(titre, description, p.categorieId(), date(p.date()), lieu, photo);
                case "TROUVE" -> data.depots().publierTrouve(titre, description, p.categorieId(), date(p.date()), lieu, photo, point);
                case "DON" -> data.depots().publierDon(titre, description, p.categorieId(), lieu, complement, point);
                case "ECHANGE" -> data.annonces().publierEchange(titre, description, p.categorieId(), lieu, complement);
                default -> throw new IllegalArgumentException("Type d’annonce inconnu.");
            };
        } finally {
            if (photo != null) Files.deleteIfExists(photo);
        }
    }

    private static Date date(String valeur) {
        if (valeur == null || valeur.isEmpty()) throw new IllegalArgumentException("La date est obligatoire.");
        try {
            return Date.from(LocalDate.parse(valeur).atStartOfDay(FUSEAU).toInstant());
        } catch (java.time.DateTimeException erreur) {
            throw new IllegalArgumentException("La date est invalide.");
        }
    }

    static Protocole.Annonce annonce(DonneesApplication data, Annonce a) {
        return new Protocole.Annonce(a.getId(), a.getAuteurId(), a.getType(), a.getTitre(), a.getCategorie().getNom(),
                a.getLocalisation(), a.getStatut().name(),
                a.getDatePublication().toInstant().atZone(FUSEAU).toLocalDate().toString(), data.depots().indicationDepot(a));
    }

    static <T> T lire(HttpExchange requete, Class<T> type) throws IOException {
        byte[] octets = requete.getRequestBody().readNBytes(TAILLE_REQUETE + 1);
        if (octets.length > TAILLE_REQUETE) throw new IllegalArgumentException("Requête trop volumineuse.");
        T contenu = JSON.fromJson(new String(octets, StandardCharsets.UTF_8), type);
        if (contenu == null) throw new IllegalArgumentException("Formulaire vide.");
        return contenu;
    }

    static String courriel(String valeur) {
        String email = texte(valeur, 254).strip().toLowerCase(java.util.Locale.ROOT);
        if (!email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) throw new IllegalArgumentException("Adresse e-mail invalide.");
        return email;
    }

    static String texte(String valeur, int limite) {
        if (valeur == null) return "";
        if (valeur.length() > limite) throw new IllegalArgumentException("Un champ dépasse la longueur autorisée.");
        return valeur;
    }

    private static String jeton(HttpExchange requete) {
        String valeur = requete.getRequestHeaders().getFirst("Authorization");
        return valeur != null && valeur.startsWith("Bearer ") ? valeur.substring(7) : "";
    }

    private static void envoyer(HttpExchange requete, int statut, Object contenu) throws IOException {
        byte[] octets = JSON.toJson(contenu).getBytes(StandardCharsets.UTF_8);
        requete.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        requete.getResponseHeaders().set("Cache-Control", "no-store");
        requete.sendResponseHeaders(statut, octets.length);
        requete.getResponseBody().write(octets);
    }
}
