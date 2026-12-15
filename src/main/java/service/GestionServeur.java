package service;

import com.sun.net.httpserver.HttpExchange;
import distant.Protocole;
import model.AgentDepot;
import model.Demande;
import model.DemandeRestitution;
import model.NatureObjet;
import model.PointDepot;

import java.io.IOException;
import java.util.LinkedHashMap;

import static service.ServeurEcocity.annonce;
import static service.ServeurEcocity.courriel;
import static service.ServeurEcocity.lire;
import static service.ServeurEcocity.numero;
import static service.ServeurEcocity.texte;

final class GestionServeur {
    private GestionServeur() {}

    static Protocole.Administration administration(DonneesApplication data) {
        Acces.admin(data.utilisateurs());
        var service = new StatistiqueService(data.utilisateurs(), data.annonces());
        var stats = service.consulter();
        var mois = new LinkedHashMap<String, Integer>();
        service.annoncesParMois().forEach((date, total) -> mois.put(date.toString(), total));
        var statistiques = new Protocole.Statistiques(stats.getNombreUtilisateurs(), stats.getNombreAnnonces(),
                stats.getNombreDons(), stats.getNombreEchanges(), mois, service.annoncesParType());
        return new Protocole.Administration(
                data.utilisateurs().listerComptes().stream()
                        .map(c -> new Protocole.Compte(c.id(), c.nom(), c.prenom(), c.role(), c.actif())).toList(),
                data.depots().points().stream().map(GestionServeur::point).toList(),
                data.annonces().listerTout().reversed().stream().map(a -> annonce(data, a)).toList(),
                data.categories().lister().stream().map(c -> new Protocole.GestionCategorie(
                        c.getId(), c.getNom(), c.getDescription(), data.categories().getNature(c).name())).toList(),
                data.signalements().lister().reversed().stream().map(s -> new Protocole.Signalement(s.getId(),
                        s.getAnnonce().getTitre(), s.getMotif(), s.getStatut(), s.getAdministrateur() == null ? ""
                        : s.getAdministrateur().getPrenom() + " " + s.getAdministrateur().getNom())).toList(),
                statistiques);
    }

    static Protocole.Depot depot(DonneesApplication data) {
        AgentDepot agent = Acces.agent(data.utilisateurs());
        return new Protocole.Depot(agent.getPointDepot(),
                data.depots().aReceptionner().stream().map(a -> annonce(data, a)).toList(),
                data.depots().nonReclamees().stream().map(a -> annonce(data, a)).toList());
    }

    static Object action(String route, DonneesApplication data, HttpExchange requete) throws IOException {
        if (route.startsWith("GET /administration/") || route.startsWith("POST /administration/"))
            Acces.admin(data.utilisateurs());
        if (route.startsWith("POST /depot/")) Acces.agent(data.utilisateurs());

        return switch (route) {
            case "POST /administration/points" -> {
                var valeurs = lire(requete, Protocole.NouveauPoint.class);
                yield point(data.depots().ajouterPoint(texte(valeurs.nom(), 120), texte(valeurs.adresse(), 200)));
            }
            case "POST /administration/agents" -> {
                var valeurs = lire(requete, Protocole.NouvelAgent.class);
                data.depots().creerAgent(trouverPoint(data, valeurs.pointId()), texte(valeurs.nom(), 100),
                        texte(valeurs.prenom(), 100), courriel(valeurs.email()), texte(valeurs.telephone(), 40),
                        texte(valeurs.motDePasse(), 128));
                yield new Protocole.Texte("Compte agent créé.");
            }
            case "POST /administration/comptes" -> {
                var valeurs = lire(requete, Protocole.EtatCompte.class);
                data.utilisateurs().changerEtat(valeurs.id(), valeurs.actif());
                yield new Protocole.Texte("Compte mis à jour.");
            }
            case "POST /administration/categories" -> {
                var valeurs = lire(requete, Protocole.GestionCategorie.class);
                var nature = NatureObjet.valueOf(texte(valeurs.nature(), 40));
                String nom = texte(valeurs.nom(), 100);
                String description = texte(valeurs.description(), 1000);
                if (valeurs.id() == 0) data.categories().ajouter(nom, description, nature);
                else data.categories().modifier(valeurs.id(), nom, description, nature);
                yield new Protocole.Texte("Catégorie enregistrée.");
            }
            case "POST /administration/signalements" -> {
                var valeurs = lire(requete, Protocole.TraitementSignalement.class);
                data.signalements().traiter(valeurs.id(), valeurs.supprimerAnnonce());
                yield new Protocole.Texte("Signalement traité.");
            }
            default -> actionIdentifiee(route, data, requete);
        };
    }

    private static Object actionIdentifiee(String route, DonneesApplication data, HttpExchange requete) throws IOException {
        for (String prefixe : java.util.List.of("GET /administration/coordonnees/", "POST /administration/supprimer/",
                "POST /administration/valider/", "POST /administration/categories/supprimer/",
                "POST /depot/receptionner/", "POST /depot/orienter/", "POST /signalements/")) {
            if (!route.startsWith(prefixe)) continue;
            int id = numero(route, prefixe);
            switch (prefixe) {
                case "GET /administration/coordonnees/" -> {
                    var c = data.utilisateurs().coordonneesCitoyen(id);
                    return new Protocole.Coordonnees(c.email(), c.telephone());
                }
                case "POST /administration/supprimer/" -> data.annonces().supprimer(id);
                case "POST /administration/valider/" -> data.annonces().valider(id);
                case "POST /administration/categories/supprimer/" -> data.categories().supprimer(id);
                case "POST /depot/receptionner/" -> data.depots().receptionner(id);
                case "POST /depot/orienter/" -> {
                    return new Protocole.Texte("Orientation : " + data.depots().orienter(id));
                }
                case "POST /signalements/" -> data.signalements().signaler(id,
                        texte(lire(requete, Protocole.Texte.class).texte(), 2000));
                default -> throw new IllegalArgumentException("Action inconnue.");
            }
            return new Protocole.Texte("Action enregistrée.");
        }
        throw new IllegalArgumentException("Action inconnue.");
    }

    static PointDepot trouverPoint(DonneesApplication data, int id) {
        return data.depots().pointsDisponibles().stream().filter(point -> point.getId() == id)
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Point de dépôt indisponible."));
    }

    static Protocole.Point point(PointDepot point) {
        return new Protocole.Point(point.getId(), point.getNom(), point.getAdresse());
    }

    static boolean agentAutorise(DonneesApplication data, Demande demande) {
        if (!(data.utilisateurs().getConnecte() instanceof AgentDepot agent)) return true;
        if (!(demande instanceof DemandeRestitution)) return false;
        var annonce = demande.getAnnonce();
        if (demande.getStatut() == model.StatutDemande.RESTITUEE)
            return annonce.getPointDepotPrevu() != null && agent.getPointDepot().equals(annonce.getPointDepotPrevu().getNom());
        return agent.getPointDepot().equals(data.depots().pointDe(annonce.getId()));
    }
}
