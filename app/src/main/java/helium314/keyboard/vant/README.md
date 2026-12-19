# Vant

Tout ce qui est propre à Vant est dans ce dossier. Le reste est HeliBoard.

## Ce que fait cette première version

- **Apprentissage** : pour chaque lettre, le clavier retient l'écart moyen entre le centre de la
  touche et l'endroit où le doigt tombe. Une lettre aussitôt effacée n'est pas retenue.
- **Adaptation** : quand l'appui tombe près d'une frontière entre deux lettres, le clavier choisit
  la lettre la plus probable d'après ces habitudes. Un appui net au centre d'une touche gagne
  toujours, et seules les lettres sont concernées.
- **Mesure** : nombre de lettres, de retours arrière et de lettres changées par Vant, par jour.
- **Couleurs** : thèmes « Vant » (clair) et « Vant (dark) », choisis par défaut.

Tout reste sur le téléphone, dans le fichier `vant_thumbs.json`.

## Habillage Vant de l'application

- Identifiant `com.sebtos.vant`, nom « Vant », icône au point décalé.
- Réglages aux couleurs Vant et en police Sora : `latin/utils/Theme.kt`, polices dans `res/font`.
- En-tête Vant et carte des pouces dessinée : `VantScreen.kt`.
- Mention « Powered by HeliBoard » dans À propos (`app_slogan`). Les mentions de licence de
  HeliBoard et d'AOSP doivent rester : le projet est sous GPL version 3.

## Fichiers

| Fichier | Rôle |
| --- | --- |
| `VantThumbs.kt` | Mémoire des pouces, compteurs, fichier local |
| `VantKeyDetector.kt` | Choix de la touche adapté |
| `VantSpaceBar.kt` | Texte de la barre d'espace : langues actives, discrètes (« fr · nb · en ») |
| `VantAccent.kt` | Couleur de la touche Entrée (accent des thèmes Vant) |
| `VantScreen.kt` | Écran de réglages (Réglages > Vant) |

## Points d'accroche dans HeliBoard

Chercher « Vant » dans ces fichiers :

- `keyboard/MainKeyboardView.java` : utilise `VantKeyDetector`
- `keyboard/PointerTracker.java` : prévient `VantThumbs` à chaque appui et à chaque caractère envoyé
- `keyboard/KeyboardTheme.kt` et `latin/settings/Defaults.kt` : thèmes et valeurs par défaut
- `settings/SettingsNavHost.kt` et `settings/screens/MainSettingsScreen.kt` : entrée « Vant »
- `res/values/strings.xml` : noms des deux thèmes

## Réglages internes

En haut de `VantThumbs.kt` : `MIN_SAMPLES` (appuis avant de s'adapter, 20), `MAX_OFFSET`
(décalage maximal, 35 % de la touche), `MAX_SAMPLES` (fenêtre de mémoire, 150 appuis).

## Limites connues

- Écrit sans pouvoir être compilé par son auteur : la première compilation peut révéler des erreurs.
- Les habitudes sont apprises par largeur de clavier (portrait et paysage séparés), pas par langue.
- La saisie par glissement n'est ni apprise ni adaptée.
