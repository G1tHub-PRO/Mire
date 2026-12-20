# Mire — coach de cadrage photo pour Android (design court)

## Intention
Célian veut sur Android l'équivalent de « Framed – Take Aesthetic Photos » (iPhone only) :
viser une scène, l'IA dit où bouger / zoomer / quand déclencher, puis retouche avec looks argentiques et cadres.
Usage personnel, sur son téléphone. Appli originale (nom, logo, écrans propres), pas une copie de Framed.

## Objectifs
- Viseur avec bouton Scan : l'aperçu part vers un modèle IA, qui renvoie un cadre cible + zoom + conseil.
- Guidage : flèches de déplacement, indicateur de zoom, niveau d'horizon ; cadre vert quand c'est aligné.
- Cadre manuel : dessiner au doigt le cadre voulu, même guidage.
- Éditeur : lumière, contraste, saturation, chaleur ; ~10 looks argentiques ; cadres (Polaroid, marge blanche, pellicule).
- Galerie des photos de l'appli.

## Non-objectifs
Pas de compte, pas d'abonnement, pas de Play Store, pas d'iOS.

## Approches considérées
1. **Analyse en ligne par un modèle IA (choisie)** — meilleurs conseils, coût de quelques centimes par scan, clé API perso.
2. Analyse sur l'appareil (ML Kit + règles) — gratuit/hors ligne mais conseils basiques.
Choix validé par Célian (« Va y »).

## Choix techniques (mes choix)
- Kotlin, Jetpack Compose, CameraX, minSdk 29 (Android 10+).
- IA : API Anthropic (Claude Haiku 5.5, vision), clé saisie dans Réglages, stockée localement.
- Suivi du cadre après scan : capteur de rotation du téléphone (delta d'angle × champ de vision → décalage en pixels), pas de tracking vidéo.
- Retouche : ColorMatrix Android + grain + vignettage ; export dans Pictures/Mire.
- Pas d'APK compilé (Google Maven bloqué dans l'environnement) : livraison du projet Android Studio.
