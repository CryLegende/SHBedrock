# SHBedrock

Plugin Paper (26.3) du serveur SkyHand. Il adapte aux joueurs Bedrock, qui jouent par [Geyser](https://geysermc.org), ce que le client Java fait seul.

Un joueur Bedrock est reconnu sans Floodgate sur le serveur de jeu : pseudo préfixé par Floodgate sur le proxy (`.` par défaut) ou UUID Floodgate (`00000000-0000-0000-…`).

## Chat cliquable

Bedrock ne peut pas cliquer dans le chat. Pour un joueur Bedrock seulement, chaque message système est réécrit juste avant l'envoi :

- la commande d'un texte cliquable est ajoutée quand le message ne la montre pas : « [Accepter] (/tpaccept Pseudo) » ;
- un lien est ajouté de la même façon : « clique ici (skyhand.fr/vote) » ;
- une demande (TPA, duel, échange, invitation d'île : expressions dans `config.yml`) ouvre aussi une fenêtre avec un bouton par choix, que Geyser montre en formulaire Bedrock.

## Émojis

Bedrock n'a aucun caractère au-delà de U+FFFF : un émoji s'affiche en « ? ». Le pack Bedrock du serveur (SkyHandBedrock) dessine les émojis U+1F000 à U+1FAFF dans la zone privée U+E200 et suivants. Pour un joueur Bedrock, chaque émoji du chat, des titres, de la barre d'action, des barres de boss, du scoreboard, des noms flottants et des menus est remplacé par son caractère privé.

Les joueurs Java reçoivent le message d'origine. Aucun autre plugin n'a besoin d'être modifié.

## Commandes et permissions

| Commande | Permission | Effet |
|---|---|---|
| `/shbedrock reload` | `shbedrock.admin.reload` | relit `config.yml` et `messages.yml` |

`shbedrock.admin` (op) donne toutes les commandes.

## Dépendances

- Paper 26.3, Java 25
- [packetevents](https://github.com/retrooper/packetevents) 2.14

## Construire

```
mvn package
```
