# codingame-bots

Bots en Java pour des puzzles d'optimisation et de bot programming de [CodinGame](https://www.codingame.com).

| Puzzle | Type | Résultat | Rang |
|---|---|---|---|
| [Mars Lander](https://www.codingame.com/multiplayer/optimization/mars-lander) | optimisation | 2 261 litres de fuel restant | 468 / 8 894 |
| [Code vs Zombies](https://www.codingame.com/multiplayer/optimization/code-vs-zombies) | optimisation | 538 110 points | 105 / 26 053 |
| [SnakeByte](https://www.codingame.com/multiplayer/bot-programming/winter-challenge-2026-snakebyte) (Winter Challenge 2026) | bot programming | ligue Gold (Bronze → Silver → Gold sans retouche) | 451 / 2 552, soit 5e de Gold |

Rangs relevés le 10 décembre 2026.

Chaque dossier contient le bot soumis (`Player.java`), ses versions précédentes et les outils de test.

## Mars Lander

Le but est de poser l'atterrisseur sur la zone plate en gardant le plus de fuel possible.

**Approche :** un algorithme génétique à horizon glissant, relancé à chaque tour (environ 85 ms).

- Un plan est une suite de consignes (angle, puissance), une par tour, de 220 tours au plus.
- La physique du jeu est simulée exactement. Le bot garde son état interne en `double` et ne se resynchronise sur l'arbitre qu'en cas d'écart.
- La fonction de score fonctionne par paliers :
  - atterrissage réussi : 1 000 000 + fuel restant ;
  - crash sur la zone plate : pénalité selon l'excès de vitesse et l'angle ;
  - crash ailleurs : pénalité selon la distance à la zone, mesurée le long du sol.
- Opérateurs génétiques : croisement arithmétique et à un point, mutations par segments, plus de petites variations autour du meilleur plan.
- La collision est vérifiée sur tout le trajet d'un tour. Le sol étant une ligne brisée, il suffit de tester les deux extrémités du déplacement et chaque sommet du relief survolé. Les coins de la zone plate comptent : passer dessous revient à toucher la pente.

**Marges de sécurité :** le bot vise 19,7 m/s à l'horizontale et 39,7 m/s à la verticale, au lieu des limites de 20 et 40. Il reste à 12 m des bords de la zone et à 8 m au-dessus du relief.

**Limite :** la poussée maximale (4 m/s²) dépasse à peine la gravité (3,711 m/s²), donc le fuel consommé est à peu près proportionnel à la durée du vol. Le bot descend déjà près de 40 m/s presque tout le temps : le gain restant est faible.

### Fichiers

- `Player.java` : le bot soumis.
- `versions/Player_v1_first_submission.java` : la première version soumise (2 202 litres).
- `referee.py` : un arbitre local avec les 5 cartes de test.
- `cgtest.sh` : lance les tests sur CodinGame via l'API.

```bash
cd mars-lander
mkdir -p build && javac -d build Player.java
python3 referee.py build          # les 5 cartes
python3 referee.py build 4 5      # seulement certaines cartes
```

## Code vs Zombies

Ash doit tuer tous les zombies en sauvant le plus d'humains possible. Un zombie tué rapporte 10 × (humains vivants)², multiplié par la suite de Fibonacci quand plusieurs zombies meurent au même tour. Les combos sont donc le levier principal.

**Approche :** une recherche Monte-Carlo sur un moteur exact, relancée à chaque tour (environ 80 ms).

- `Game` reproduit les règles à l'identique : déplacements arrondis à l'entier inférieur, tir à 2 000 unités, ordre des phases, multiplicateur de Fibonacci. Il a été vérifié contre les transitions de l'arbitre CodinGame : aucune désynchronisation sur les 21 tests.
- Chaque simulation joue la partie jusqu'au bout. Le meilleur plan est conservé d'un tour à l'autre, puis réévalué et muté.
- Une simulation enchaîne quatre phases :
  1. un préfixe optionnel du meilleur plan, qui sert de mutation ;
  2. des points de passage aléatoires : un point quelconque, un pas dans une direction, un humain, un humain menacé, ou rester sur place ;
  3. le **rabattage**. Ash ne joue que des déplacements qui ne tuent aucun zombie, en privilégiant ceux qui attirent le plus de zombies vers lui plutôt que vers les humains. Il frappe dès qu'un seul tir peut tuer au moins un seuil tiré au hasard, biaisé vers les gros combos ;
  4. la **chasse** : il prend en priorité le tir qui tue le plus de zombies, sinon il poursuit un zombie (au hasard, le plus proche ou le plus menaçant).

**Évolution du score :**

| Version | Score CodinGame |
|---|---|
| v2 : poursuite simple avec points de passage | 178 520 (rang 958) |
| v4 : rabattage et combos | 538 110 (rang 105) |
| actuelle (`Player.java`) : v4 + attraction des zombies pour protéger les humains | inférieur à 538 110 : la meilleure soumission reste la v4 |

La version actuelle fait mieux que la v4 en local (+10 % en moyenne sur 9 graines), mais elle n'a pas battu la v4 sur les validateurs. Le meilleur score reste celui de `versions/Player_v4_combos.java`.

**Testé et abandonné :**
- Frapper en priorité le zombie qui va manger un humain : environ -15 % en local, parce que ça casse les regroupements.
- Réduire le calcul des tirs candidats en échantillonnant les zombies : ce n'était pas plus rapide, et le bot ratait des combos.

### Fichiers

- `Player.java` : le bot soumis, qui contient aussi le moteur `Game`.
- `versions/` : l'historique des versions.
- `tools/Referee.java` : un arbitre local, qui lance le bot dans un processus séparé et mesure les temps de réponse.
- `tools/SimsBench.java` : mesure le nombre de simulations par tour.
- `tools/DumpPlayer.java` : un bot minimal qui écrit l'état du jeu sur stderr, utilisé pour récupérer les cartes.
- `tools/cgtest.sh` : lance les tests sur CodinGame via l'API.
- `data/` : les états initiaux des 21 tests, et les premières transitions qui servent à vérifier le moteur.

```bash
cd code-vs-zombies
mkdir -p build && javac -d build Player.java tools/Referee.java tools/SimsBench.java
cd data
java -cp ../build Referee check                        # vérifie le moteur contre les transitions CodinGame
java -cp ../build Referee play ../build                # les 21 cartes
SEED=3 java -cp ../build Referee play ../build 17 18   # une autre graine, certaines cartes
```

La variance d'un passage à l'autre est forte : de 280 000 à 590 000 sur les 7 cartes les plus lourdes, selon la graine. Pour comparer deux variantes, il faut plusieurs graines (`SEED`).

## SnakeByte (Winter Challenge 2026)

Jeu à deux joueurs, chacun avec plusieurs snakebots sur une grille soumise à la gravité. Manger de l'énergie fait grandir un serpent, et le joueur qui a le plus de segments à la fin gagne. Le bot dispose de 50 ms par tour (1 000 ms au premier).

**Moteur :** c'est un portage exact de l'[arbitre officiel](https://github.com/CodinGame/WinterChallenge2026-Exotec). Un tour enchaîne :
1. les déplacements (un ordre de demi-tour est ignoré et le serpent continue tout droit) ;
2. les repas ;
3. les décapitations : une tête dans un mur ou dans un corps est détruite, et un serpent de 3 segments ou moins meurt ;
4. les chutes : un serpent reste en place si l'un de ses segments repose sur un mur, de l'énergie ou un serpent déjà posé. Sinon il tombe, et il meurt s'il sort de la grille.

Le moteur a été validé avec `tools/Replay.java` sur une partie complète : 198 tours rejoués, aucun écart avec l'arbitre.

**Recherche :** pour chacun de mes serpents, une recherche en profondeur avec approfondissement itératif, sur 6 à 9 coups selon le temps disponible.
- **Évaluation :** énergie mangée (plus tôt vaut mieux), mort (très pénalisée), têtes perdues, et distance à l'énergie la plus proche par un parcours en largeur.
- **Ordre de planification :** mes serpents sont planifiés l'un après l'autre. Ceux déjà planifiés jouent leur premier coup, ce qui évite les collisions entre eux.
- **Adversaires :** leurs serpents sont supposés continuer tout droit.

**Essai non retenu : prédire les adversaires (`versions/Player_v2_greedy_opponents.java`).**
- **Prédiction :** à chaque tour simulé, les autres serpents (adverses, ou les miens pas encore planifiés) suivent une politique gloutonne. Ils évitent murs et corps, puis se rapprochent de l'énergie, d'après un parcours en largeur multi-sources calculé une fois par tour.
- **Prudence au premier coup :** quand la tête d'un adversaire peut rejoindre la mienne en deux tours, ses autres coups possibles sont aussi évalués. La valeur retenue mélange le cas prédit et le pire cas (`RISK` = 0,5).
- **Pertes adverses :** les segments perdus par l'adversaire comptent dans l'évaluation.
- **En local,** la v2 bat la v1 : sur 180 parties, 87 victoires, 51 défaites et 42 nuls, avec en moyenne 1,7 segment de plus. `RISK` = 0, 0,5 et 0,8 donnent des résultats à égalité, aux écarts aléatoires près.
- **Contre le boss Gold sur CodinGame,** il n'y a pas de gain. Sur les 18 graines jouées normalement par les deux versions (sans refus de l'API ni boss hors délai), la v1 gagne 10 fois et la v2 9 fois. L'écart moyen de segments avec le boss est de +0,6 pour la v1 et de −2,0 pour la v2.
- **Dans les défaites de la v2,** aucun serpent ne meurt : c'est le boss qui ramasse plus d'énergie. Hypothèse, non vérifiée : la prudence fait reculer la v2 devant l'énergie disputée. La v1 se laisse prendre en local, ce qui fausse l'arène. Prochain essai : `RISK` = 0, testé directement contre le boss.

**Leçons tirées des parties de test :**
- **Démarrer le chronomètre à la réception de l'entrée du tour,** pas avant de la lire : sinon le temps d'attente de l'adversaire est décompté, et la recherche ne tourne jamais.
- **Toujours calculer le premier niveau de recherche** (3 simulations), même en retard, pour garantir un coup qui évite la mort immédiate.
- **Prévoir une large marge de temps en Java sur CodinGame.** Avec un budget de 25 ms, la mesure locale donnait 25 ms et CodinGame jusqu'à 47 ms (ramasse-miettes, machine partagée). Le budget est donc de 18 ms, et le pic observé de 34 ms. Le tableau de l'énergie est partagé entre les copies d'état et dupliqué seulement quand un serpent mange, pour produire moins d'objets temporaires.

**Limites connues :** le bot ignore les intentions de l'adversaire. Il ne fait ni blocage, ni évitement des collisions tête contre tête, ni anticipation de l'énergie disputée. La prédiction gloutonne de la v2 n'a pas suffi (voir plus haut).

### Fichiers

- `Player.java` : le bot soumis. Avec `DEBUG = true`, il écrit sur stderr la carte et l'entrée complète de chaque tour.
- `tools/Replay.java` : rejoue le journal d'une partie de test (avec `DEBUG = true`) dans le moteur, signale les écarts avec l'arbitre et liste les morts.
- `tools/cgtest.sh` : lance une partie de test sur CodinGame contre le boss ou un adversaire, avec une graine optionnelle, et enregistre le journal.
- `tools/Arena.java` : une arène locale. Le moteur du bot sert d'arbitre, et les cartes suivent le générateur officiel (ligue Gold), sans l'étape d'abaissement de l'île la plus basse. Chaque graine est jouée deux fois, côtés inversés.
- `tools/arena.sh` : lance plusieurs JVM d'arène en parallèle et totalise les résultats. Au-delà de 4 JVM, la machine sature et des tours dépassent 50 ms. Le bilan local ne prédit pas toujours le résultat contre le boss : confirmer avec `tools/cgtest.sh`.
- `versions/Player_v2_greedy_opponents.java` : l'essai de prédiction des adversaires, non retenu.

```bash
cd snakebyte
mkdir -p build && javac -d build Player.java tools/Replay.java tools/Arena.java
mkdir -p build/v1 build/v2 && javac -d build/v1 Player.java && javac -d build/v2 versions/Player_v2_greedy_opponents.java
tools/arena.sh build/v2 build/v1 4 40              # 160 parties locales, v2 contre v1
tools/cgtest.sh Player.java boss                   # une partie contre le boss -> last.log
java -Dmoff=1 -Doff=1 -cp build Replay last.log    # vérifie le moteur (décalage d'un tour des sorties dans le journal)
```

## Outils de test CodinGame

Les scripts `cgtest.sh` utilisent l'API publique de CodinGame. Ils lisent un jeton OAuth dans `~/.config/codingame/token`, qui n'est jamais versionné. Le jeton s'obtient par le flux OAuth « device » décrit dans la [documentation pour agents](https://www.codingame.com/api/v1/docs/llms.txt). Les scripts ont aussi besoin de `jq`. L'API accepte au plus 20 parties de test par tranche de 5 minutes.
