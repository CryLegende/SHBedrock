<div align="center">

<img src="assets/logo.png" alt="SkyHand" width="140">

# SHBedrock

*Adapte aux joueurs Bedrock ce que le client Java fait seul (textes cliquables du chat, émojis).*

<img src="https://img.shields.io/badge/Paper-26.4-f2a900?style=for-the-badge" alt="Paper 26.4"> <img src="https://img.shields.io/badge/Java-25-e76f00?style=for-the-badge" alt="Java 25"> <img src="https://img.shields.io/badge/SkyHand-Opale%20%C2%B7%20Lobby-3aa655?style=for-the-badge" alt="SkyHand Opale · Lobby">

</div>

---

## Présentation

Adapte aux joueurs Bedrock ce que le client Java fait seul (textes cliquables du chat, émojis).

Les joueurs Bedrock jouent par [Geyser](https://geysermc.org). Un joueur Bedrock est reconnu sans Floodgate sur le serveur de jeu : pseudo préfixé par Floodgate sur le proxy (`.` par défaut) ou UUID Floodgate (`00000000-0000-0000-…`).

Utilisé sur : **Opale · Lobby**.

## Chat cliquable

Bedrock ne peut pas cliquer dans le chat. Pour un joueur Bedrock seulement, chaque message système est réécrit juste avant l'envoi :

- la commande d'un texte cliquable est ajoutée quand le message ne la montre pas : « [Accepter] (/tpaccept Pseudo) » ;
- un lien est ajouté de la même façon : « clique ici (skyhand.fr/vote) » ;
- une demande (TPA, duel, échange, invitation d'île : expressions dans `config.yml`) ouvre aussi une fenêtre avec un bouton par choix, que Geyser montre en formulaire Bedrock.

## Émojis

Bedrock n'a aucun caractère au-delà de U+FFFF : un émoji s'affiche en « ? ». Le pack Bedrock du serveur (SkyHandBedrock) dessine les émojis U+1F000 à U+1FAFF dans la zone privée U+E200 et suivants. Pour un joueur Bedrock, chaque émoji du chat, des titres, de la barre d'action, des barres de boss, du scoreboard, des noms flottants et des menus est remplacé par son caractère privé.

Les joueurs Java reçoivent le message d'origine. Aucun autre plugin n'a besoin d'être modifié.

## Dépendances

- Obligatoires : `packetevents`

## Commandes

| Commande | Alias | Description | Permission |
|---|---|---|---|
| `/shbedrock reload` | — | Relit `config.yml` et `messages.yml`. Un fichier illisible laisse l'ancienne configuration en place, et le message dit la ligne à corriger. | `shbedrock.admin.reload` |

## Permissions

| Permission | Description | Par défaut |
|---|---|---|
| `shbedrock.admin` | Toutes les commandes de SHBedrock. | `op` |
| `shbedrock.admin.reload` | /shbedrock reload | `op` |

## Configuration

Fichiers par défaut, avec des valeurs d'exemple. Cliquez sur un fichier pour l'ouvrir :

<pre>
plugins/SHBedrock/
├── <a href="src/main/resources/config.yml">config.yml</a>   reconnaissance des joueurs Bedrock, chat cliquable, émojis
└── <a href="src/main/resources/messages.yml">messages.yml</a>   messages du plugin
</pre>

## Compilation

Java 25 et Maven :

```bash
mvn clean package
```

Le pom parent et les classes communes viennent de [SHSocle](https://github.com/CryLegende/SHSocle) : `mvn install` dans son dossier avant la première compilation.

Le jar est généré dans `target/`.

packetevents vient du dépôt CodeMC ; sa version est tenue par le pom commun des plugins SkyHand.

---

<div align="center">

<sub>Développé par <b>Cry_Legende</b> pour le serveur <b>SkyHand</b> · Tous droits réservés</sub>

</div>
