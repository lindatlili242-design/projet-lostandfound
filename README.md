# LOST & FOUND (ECOCITY)

Application **Java / JavaFX** qui centralise les déclarations d'objets perdus et trouvés afin de faciliter leur recherche et leur restitution. Elle s'appuie sur des points de dépôt et sur un mécanisme de rapprochement (SmartMatch) entre les annonces de perte et de trouvaille.

## Problématique

Les annonces de perte et de trouvaille sont dispersées entre différents canaux. La personne qui perd un objet et celle qui le trouve peuvent difficilement se retrouver. Les objets non réclamés risquent également de rester inutilisés ou d'être jetés.

## Solution

L'application regroupe les annonces, recherche des correspondances potentielles entre objets perdus et trouvés, et organise la réclamation ainsi que la restitution à travers un agent et un point de dépôt.

## Objectifs

- Centraliser les déclarations d'objets perdus et trouvés.
- Faciliter la recherche et le rapprochement des annonces.
- Vérifier la preuve de propriété avant la restitution.
- Gérer les objets non réclamés après le délai prévu.
- Suivre l'activité à l'aide de statistiques.

## Fonctionnalités

- Gestion des utilisateurs
- Publication d'annonces d'objets perdus et trouvés
- Correspondance automatique entre annonces (SmartMatch)
- Consultation des réclamations reçues
- Approbation ou rejet des réclamations
- Statistiques d'activité

## Technologies

- Java 25
- JavaFX
- Maven

## Lancer l'application

Avec un JDK 25, Maven et une session graphique, lancer depuis la racine du projet :

```sh
mvn compile javafx:run
```

Maven sélectionne les bibliothèques natives JavaFX du système. Sous Windows,
`run-frontend.ps1` utilise la même commande et peut trouver le Maven intégré à IntelliJ.

Le fichier local `ecocity-data.ser` est chargé au démarrage et sauvegardé à la
fermeture normale de l'application.

## Équipe

- lindatlili242-design
- tasnymabbes2025-debug
- ghassenmallouli5-ship-it
## Parcours et règles de la version actuelle

- **Publication.** JavaFX appelle les services depuis les vues. Une publication valide apparaît immédiatement avec le statut `DISPONIBLE`. La validation administrative est réservée aux annonces déjà au statut `EN_ATTENTE`, que le catalogue public masque. Une notification de correspondance est envoyée seulement si Smart Match détecte une paire.
- **Restitution.** Dans Administration, ajouter un point de dépôt puis créer un compte agent associé. L’agent réceptionne l’objet dans **Dépôt**. Après acceptation d’une réclamation, l’agent du point concerné confirme la remise dans **Réclamations**. Une confirmation clôture l’annonce et retire les correspondances associées. Depuis 90 jours, un objet déposé et non réclamé peut être orienté par l’agent de son point.
- **BNF4.** Une fermeture normale sauvegarde les comptes, annonces, photos, demandes, correspondances, notifications et dépôts dans `ecocity-data.ser`. Les catégories sont enregistrées dans SQLite. Le message affiché à la publication confirme l’ajout à la session.
- **BNF7.** Seul un administrateur actif peut consulter les coordonnées du citoyen.
- **Correspondance avec le modèle.** Le rôle administrateur est représenté par `Admin`. Les opérations de gestion sont dans les services. Les associations vers l’auteur d’une annonce et le destinataire d’une notification utilisent leurs identifiants. Le statut `RESERVEE` indique qu’une demande a été acceptée. Dans le calcul Smart Match, le nom et la description alimentent ensemble le critère des mots-clés.
