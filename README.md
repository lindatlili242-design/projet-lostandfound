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