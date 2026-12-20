# Mire — coach de cadrage photo pour Android

Tu vises une scène, tu appuies sur **Scan** : l'IA trouve le meilleur cadrage dans ton viseur,
puis Mire te guide (tourne-toi, lève, zoome, redresse) jusqu'à ce que le cadre devienne vert.
Ensuite, retouche avec des films et des cadres.

## Installer sur ton téléphone

1. Ouvre le dossier `mire` dans **Android Studio** (File › Open). Laisse-le synchroniser Gradle
   (il télécharge ce qu'il faut la première fois, quelques minutes).
2. Sur ton téléphone : active les **Options pour les développeurs** (Paramètres › À propos ›
   tape 7 fois sur « Numéro de build »), puis le **Débogage USB**.
3. Branche le téléphone, choisis-le en haut d'Android Studio et appuie sur ▶️ **Run**.

Il faut Android 10 ou plus récent.

## Clé API (pour le Scan)

1. Va sur <https://console.anthropic.com>, rubrique **API Keys**, crée une clé.
2. Dans Mire : ⚙️ › colle la clé › Enregistrer.

Chaque scan envoie une image réduite (1024 px) à Claude et est facturé à l'usage sur ton compte.
La clé reste sur le téléphone. Le modèle par défaut est `claude-haiku-5-5` ; tu peux le changer
dans les réglages.

Sans clé, tout le reste marche : cadre dessiné à la main (bouton ✂️), niveau, retouche, galerie.

## Comment ça marche

| Écran | Ce que tu fais |
|---|---|
| Viseur | **Scan** (✨) ou **Dessiner** (cadre au doigt), pince pour zoomer, « Zoom auto » applique le zoom conseillé, tape sur « ×1.0 » pour revenir. Vibration + cadre vert = déclenche. |
| Retouche | Onglets **Films** (11 rendus + intensité), **Réglages** (lumière, contraste, saturation, chaleur), **Cadres** (marge, instantané, pellicule, galerie). **Enregistrer** crée une copie, l'original n'est pas touché. |
| Galerie | Les photos de Mire (dossier `Pictures/Mire` de ta galerie). Tape pour retoucher. |

Après un scan, le cadre suit tes mouvements grâce au capteur de rotation du téléphone
(pas besoin de rescanner quand tu bouges). Si tu te déplaces beaucoup physiquement, rescanne.

## Code

- `guide/Guidance.kt` : calcul du cadre suivi, consignes, niveau (testé).
- `ai/` : appel à l'API et lecture de la réponse (testé).
- `edit/` : mathématiques des couleurs et films (testés), rendu grain / vignettage / cadres.
- `camera/` : viseur CameraX et superposition.

Tests unitaires : dans Android Studio, clic droit sur `app/src/test` › Run Tests
(ou `./gradlew test`).

## Limites de la v1

- Photos en portrait uniquement.
- Le suivi du cadre gère les rotations et le zoom, pas les déplacements à pied.
- Projet pas encore compilé : s'il y a une erreur au premier build, copie-la-moi.
