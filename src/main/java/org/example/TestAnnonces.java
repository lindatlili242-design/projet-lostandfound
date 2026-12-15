package org.example;

import database.RestitutionDAO;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Date;
import model.*;
import model.AnnoncePerdue;
import model.AnnonceTrouvee;
import model.Categorie;
import model.Citoyen;
import model.DemandeDon;
import model.DemandeRestitution;
import model.NatureObjet;
import model.OffreDon;
import model.Orientation;
import model.Signalement;
import model.StatutAnnonce;
import service.*;

// Scénario complet : annonces, correspondance, réclamation, restitution, signalement, statistiques
public class TestAnnonces {
    static Date ilYa(int jours) { return new Date(System.currentTimeMillis() - jours * 86_400_000L); }

    static void refuse(Runnable r, String attendu) {
        try { r.run(); throw new AssertionError("aurait dû échouer : " + attendu); }
        catch (IllegalStateException | IllegalArgumentException e) { System.out.println("OK refus -> " + e.getMessage()); }
    }

    public static void main(String[] args) throws Exception {
        UtilisateurService users = new UtilisateurService();
        NotificationService notifs = new NotificationService(users);
        CategorieService cats = new CategorieService(users);
        CorrespondanceService corr = new CorrespondanceService(users, notifs);
        AnnonceService annonces = new AnnonceService(users, cats, corr);
        DemandeService demandes = new DemandeService(users, annonces, notifs);
        Path restitutionDb = Files.createTempFile("ecocity-bf09-", ".db");
        restitutionDb.toFile().deleteOnExit();
        demandes.ouvrirPersistanceSQLite(restitutionDb);
        DepotService depot = new DepotService(users, annonces, demandes, cats, notifs);
        SignalementService signalements = new SignalementService(users, annonces, notifs);
        StatistiqueService stats = new StatistiqueService(users, annonces);

        users.creerAdmin("admin@lf.tn", "motdepasse1");
        Citoyen ali = users.inscrire("Ben", "Ali", "ali@lf.tn", "111", "motdepasse1");
        Citoyen sara = users.inscrire("Trabelsi", "Sara", "sara@lf.tn", "222", "motdepasse1");
        Citoyen omar = users.inscrire("Kallel", "Omar", "omar@lf.tn", "333", "motdepasse1");
        users.authentifier("admin@lf.tn", "motdepasse1");
        users.creerAgent("Agent", "Un", "agent@lf.tn", "444", "motdepasse1", "Point Centre");
        Categorie sac = cats.ajouter("Sac", "Sacs et bagages", NatureObjet.PERSONNEL);
        Categorie tel = cats.ajouter("Téléphone", "Appareils", NatureObjet.ELECTRONIQUE);
        refuse(() -> cats.ajouter("sac", "", null), "doublon");
        users.deconnecter();

        refuse(() -> annonces.publierPerdu("x", "y", sac.getId(), ilYa(1), "Gare"), "non connecté");

        // Ali perd un sac, Sara le trouve -> correspondance + notification
        users.authentifier("ali@lf.tn", "motdepasse1");
        AnnoncePerdue perdu = annonces.publierPerdu("Sac à dos noir", "sac à dos noir avec clés", sac.getId(), ilYa(3), "Gare de Tunis");
        refuse(() -> annonces.publierPerdu("x", "y", sac.getId(), new Date(System.currentTimeMillis() + 86_400_000L), "Gare"), "date future");
        users.deconnecter();
        users.authentifier("sara@lf.tn", "motdepasse1");
        AnnonceTrouvee trouve = annonces.publierTrouve("Sac à dos noir", "sac à dos noir avec clés", sac.getId(), ilYa(2), "Gare de Tunis");
        OffreDon don = annonces.publierDon("Vélo", "vélo enfant", tel.getId(), "Tunis", "bon état");
        refuse(() -> cats.supprimer(sac.getId()), "catégorie utilisée / non admin");
        users.deconnecter();
        users.authentifier("ali@lf.tn", "motdepasse1");
        assert corr.mesCorrespondances().size() == 1 : "correspondance attendue";
        System.out.println("Notifications d'Ali : " + notifs.consulter());

        // Recherche et confidentialité
        assert annonces.rechercher("vélo", "DON", null, null, null, null).size() == 1;
        assert annonces.rechercher(null, "TROUVE", sac.getId(), ilYa(5), new Date(), "gare").size() == 1;
        assert !annonces.consulterDetails(trouve.getId()).contains("clés") : "description masquée";
        users.deconnecter();
        assert !annonces.consulterDetails(trouve.getId()).contains("clés");

        // Réclamation -> acceptation -> restitution
        users.authentifier("ali@lf.tn", "motdepasse1");
        refuse(() -> demandes.reclamer(perdu.getId(), "", "preuve"), "pas un objet trouvé");
        refuse(() -> demandes.reclamer(trouve.getId(), "", " "), "preuve obligatoire");
        DemandeRestitution rec = demandes.reclamer(trouve.getId(), "C'est mon sac", "photo + clés");
        refuse(() -> demandes.reclamer(trouve.getId(), "", "autre"), "doublon");
        DemandeDon dd = demandes.demanderDon(don.getId(), "Pour ma fille");
        refuse(() -> demandes.accepter(rec.getId()), "demandeur non autorisé à accepter");
        refuse(() -> demandes.refuser(rec.getId(), "preuve insuffisante"), "demandeur non autorisé à refuser");
        users.deconnecter();
        users.authentifier("omar@lf.tn", "motdepasse1");
        DemandeRestitution autreRec = demandes.reclamer(trouve.getId(), "Je reconnais cet objet", "photo du reçu");
        users.deconnecter();
        users.authentifier("sara@lf.tn", "motdepasse1");
        refuse(() -> demandes.demanderDon(don.getId(), ""), "propre annonce");
        assert demandes.recues().size() == 3;
        demandes.refuser(dd.getId(), "");          // refus d'un don sans motif : permis
        refuse(() -> demandes.refuser(rec.getId(), ""), "motif obligatoire pour une réclamation");
        demandes.refuser(autreRec.getId(), "Preuve insuffisante");
        assert autreRec.getStatut() == StatutDemande.REFUSEE;
        assert "Preuve insuffisante".equals(autreRec.getMotifRefus());
        refuse(() -> demandes.confirmerRestitution(rec.getId()), "demande en attente");
        refuse(() -> demandes.confirmerRestitution(autreRec.getId()), "demande refusée");
        demandes.accepter(rec.getId());
        assert trouve.getStatut() == StatutAnnonce.RESERVEE;
        refuse(() -> demandes.accepter(rec.getId()), "demande déjà acceptée");
        refuse(() -> demandes.refuser(rec.getId(), "changement d'avis"), "demande déjà traitée");
        users.deconnecter();
        users.authentifier("ali@lf.tn", "motdepasse1");
        refuse(() -> demandes.confirmerRestitution(rec.getId()), "demandeur non autorisé à restituer");
        users.deconnecter();
        users.authentifier("agent@lf.tn", "motdepasse1");
        depot.receptionner(trouve.getId());
        demandes.confirmerRestitution(rec.getId());
        assert rec.getStatut() == StatutDemande.RESTITUEE;
        assert trouve.getStatut() == StatutAnnonce.CLOTUREE;
        assert new RestitutionDAO(restitutionDb).restitutionEnregistree(rec.getId(),
            rec.getDateDemande().getTime(), trouve.getId(), rec.getDemandeur().getId());
        assert notifs.mesNotifications().stream()
            .anyMatch(notification -> notification.getContenu().contains("Restitution confirmée"));
        refuse(() -> demandes.confirmerRestitution(rec.getId()), "restitution déjà confirmée");
        System.out.println("Point de dépôt : " + depot.pointDe(trouve.getId()));
        users.deconnecter();
        users.authentifier("ali@lf.tn", "motdepasse1");
        assert notifs.mesNotifications().stream()
            .anyMatch(notification -> notification.getContenu().contains("a été restituée"));
        users.deconnecter();

        // Objet non réclamé depuis plus de 90 jours
        users.authentifier("omar@lf.tn", "motdepasse1");
        AnnonceTrouvee vieux = annonces.publierTrouve("Téléphone", "iphone gris", tel.getId(), ilYa(100), "Parc");
        OffreDon mauvais = annonces.publierDon("Lampe", "lampe", sac.getId(), "Tunis", "neuve");
        users.deconnecter();
        users.authentifier("agent@lf.tn", "motdepasse1");
        depot.receptionner(vieux.getId());
        assert depot.nonReclamees().contains(vieux);
        assert depot.orienter(vieux.getId()) == Orientation.RECYCLAGE;
        users.deconnecter();

        // Signalement et statistiques
        users.authentifier("sara@lf.tn", "motdepasse1");
        Signalement s = signalements.signaler(mauvais.getId(), "Annonce suspecte");
        users.deconnecter();
        users.authentifier("admin@lf.tn", "motdepasse1");
        assert signalements.aTraiter().size() == 1;
        signalements.traiter(s.getId(), true);
        assert signalements.aTraiter().isEmpty();
        stats.consulter().afficherStatistiques();
        users.deconnecter();
        refuse(() -> stats.consulter(), "admin uniquement");
        System.out.println("TOUS LES TESTS PASSENT");
    }
}
