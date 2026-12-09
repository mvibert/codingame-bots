# codingame-bots

Bots en Java pour les puzzles d'optimisation de [CodinGame](https://www.codingame.com).

| Puzzle | Score | Rang (au 9 décembre 2026) |
|---|---|---|
| [Mars Lander](https://www.codingame.com/multiplayer/optimization/mars-lander) | 2 261 litres de fuel restant | 468 / 8 894 |
| [Code vs Zombies](https://www.codingame.com/multiplayer/optimization/code-vs-zombies) | 538 110 points | 105 / 26 053 |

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
| actuelle : v4 + attraction des zombies pour protéger les humains | en validation lors de la rédaction |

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

## Outils de test CodinGame

Les scripts `cgtest.sh` utilisent l'API publique de CodinGame. Ils lisent un jeton OAuth dans `~/.config/codingame/token`, qui n'est jamais versionné.
