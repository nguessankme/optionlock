# OptionLock

Application Android de verrouillage des applications et de protection de la vie privée.
Références : *Spécifications fonctionnelles v1.4* et *Dossier d'architecture technique v1.0*.

- Paquet : `ci.eoptions.optionlock`
- Android 10 à 16 (minSdk 29, targetSdk 36, compileSdk 37)
- Kotlin, Jetpack Compose, Material 3 ; langues : français et anglais

## Sprint 1 : prototype du moteur de verrouillage

Objectif : valider la faisabilité de l'interception et mesurer la latence réelle (RNF-01) avant de construire le reste.

| Fonction | Exigences | État |
|---|---|---|
| Création et saisie du code PIN (4 à 6 chiffres) | RF-01 | Prototype (PBKDF2 ; Argon2id au sprint 2) |
| Anti-force brute (blocage 30 s, doublé à chaque série, plafond 15 min) | RF-05 | Fait |
| Liste des applications et interrupteur de verrouillage | RF-06 | Fait |
| Interception par UsageStats + service de premier plan | RF-07 | Prototype |
| Re-verrouillage (immédiat, extinction d'écran, 1/5/15 min) | RF-09 | Fait |
| Redémarrage après démarrage de l'appareil | RG-01 | Fait (hors Direct Boot) |
| Assistant d'autorisations | RF-21 | Partiel |
| Écran Diagnostic : p50 / p95 / p99 de la latence | RNF-01, QA-04 | Fait |
| Option « Masquer l'écran des applications récentes » (service d'accessibilité) | Nouvelle exigence | Prototype |

Hors sprint 1 : coffre-fort, biométrie, récupération par e-mail, selfie d'intrus, camouflage, profils, stockage chiffré, découpage en modules et Hilt.

## Compiler

La CI GitHub Actions compile l'APK de test, lance les tests unitaires et le lint à chaque push.
L'APK est téléchargeable dans l'onglet **Actions**, artefact `optionlock-debug-apk`.

En local (Android Studio récent, JDK 17) : ouvrir le dossier du projet.
Pour ajouter le wrapper Gradle au dépôt, lancer une fois le workflow **Générer le wrapper Gradle** depuis l'onglet Actions.

## Protocole de test du prototype (QA-04)

1. Installer l'APK sur un appareil physique de référence (Pixel, Samsung, Xiaomi, Oppo).
2. Créer un code PIN, puis dans **Protection** accorder l'accès aux données d'utilisation et l'affichage par-dessus les autres applications ; exclure OptionLock de l'optimisation de la batterie ; activer la protection.
3. Dans **Applications**, verrouiller une application (par exemple la Galerie).
4. Ouvrir l'application verrouillée au moins 50 fois (revenir à l'accueil entre chaque essai, mode de re-verrouillage « immédiat »).
5. Dans **Diagnostic**, relever p95 et p99 de la ligne *Affichage* (cibles : p95 ≤ 200 ms, p99 ≤ 400 ms) et partager le CSV.

Le délai mesuré va de l'horodatage système de l'ouverture de l'application jusqu'à la première image de l'écran de déverrouillage.
Il ne tient pas compte du temps d'affichage de l'application cible elle-même : la vérification visuelle par enregistrement d'écran à 60 i/s reste nécessaire pour la recette.

## Option « Masquer l'écran des applications récentes »

Android ne permet pas à une application tierce de masquer l'aperçu d'une autre application dans les récentes.
Quand l'option est activée (onglet **Protection**), un service d'accessibilité détecte l'ouverture de l'écran des récentes
et le recouvre entièrement par la saisie du code PIN, dès qu'une application verrouillée a pu y apparaître.

- Le service ne lit que le paquet, la classe et le titre des fenêtres, jamais le contenu des applications.
- Une information explicite est affichée avant l'activation (exigence Google Play).
- APK de test installé hors Play Store : si l'interrupteur d'accessibilité est grisé, ouvrir
  Paramètres › Applications › OptionLock › menu ⋮ › *Autoriser les paramètres restreints*.
- La détection varie selon les constructeurs : l'écran **Diagnostic** affiche les dernières fenêtres vues
  (les lignes marquées ● sont reconnues comme écran des récentes) et permet de partager ce journal.
- Limite connue : une application verrouillée retirée des récentes continue de déclencher le masquage jusqu'au redémarrage.

## Identité visuelle

Voir [docs/identite-visuelle.md](docs/identite-visuelle.md).
