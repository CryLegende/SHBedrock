package org.Cry_Legende.sHBedrock;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.Cry_Legende.socle.FichierConfig;
import org.Cry_Legende.socle.Socle;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Adapte aux joueurs Bedrock (Geyser) ce que le client Java fait seul. Le joueur Bedrock est reconnu sans Floodgate,
 * qui n'est installé que sur le proxy : pseudo préfixé (« . ») ou UUID Floodgate (00000000-0000-0000-…).
 */
public final class SHBedrock extends JavaPlugin {

    record Settings(String prefix, Set<String> testNames, boolean showCommands, boolean showLinks, TextColor color,
                    boolean requestDialog, Component dialogTitle, Component closeLabel, List<Pattern> requestCommands,
                    long dedupMillis, int dialogTextWidth, int dialogButtonWidth, int dialogColumns, String hintFormat,
                    boolean emojis) {
    }

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();

    /** Un échec par minute au plus dans la console : packetevents mis à jour peut en donner un à chaque paquet. */
    private static final long QUIET_MS = 60_000;

    private volatile Settings settings;
    private final AtomicLong lastFailure = new AtomicLong();
    private YamlConfiguration messages;
    private ChatRewriter chat;
    private TextPackets texts;

    @Override
    public void onEnable() {
        Socle.demarrer(this);
        String error = load();
        if (error != null) getLogger().severe("Erreur dans " + error + " : valeurs du jar utilisées");
        chat = new ChatRewriter(this);
        chat.register();
        texts = new TextPackets(this);
        texts.register();
    }

    @Override
    public void onDisable() {
        if (chat != null) chat.unregister();
        if (texts != null) texts.unregister();
    }

    Settings settings() {
        return settings;
    }

    /** Appelé pour chaque paquet envoyé à chaque joueur : rien n'y est alloué. */
    boolean isBedrock(String name, UUID uuid) {
        Settings s = settings;
        if (uuid != null && uuid.getMostSignificantBits() == 0L) return true;
        if (name == null) return false;
        return (!s.prefix().isEmpty() && name.startsWith(s.prefix())) || s.testNames().contains(name);
    }

    void failed(String what, Throwable cause) {
        long now = System.currentTimeMillis(), last = lastFailure.get();
        if (now - last >= QUIET_MS && lastFailure.compareAndSet(last, now)) getLogger().warning(what + " : " + cause);
    }

    /**
     * Relit config.yml et messages.yml, en y ajoutant les options nouvelles du jar. Un fichier illisible laisse
     * l'ancienne configuration en place ; rend son nom, la ligne et le problème, ou null si tout est lu. Au démarrage, il
     * n'y a rien à garder : les valeurs du jar s'appliquent.
     */
    private String load() {
        String error = null;
        YamlConfiguration c;
        YamlConfiguration m;
        try {
            c = FichierConfig.charger(this, "config.yml");
        } catch (IOException | InvalidConfigurationException e) {
            if (settings != null) return problem("config.yml", e);
            c = jarDefaults("config.yml");
            error = problem("config.yml", e);
        }
        try {
            m = FichierConfig.charger(this, "messages.yml");
        } catch (IOException | InvalidConfigurationException e) {
            if (messages != null) return problem("messages.yml", e);
            m = jarDefaults("messages.yml");
            error = error == null ? problem("messages.yml", e) : error;
        }
        messages = m;

        Set<String> tests = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        tests.addAll(c.getStringList("bedrock.noms-de-test"));
        String colorName = c.getString("chat.couleur", "gray");
        TextColor color = colorName.startsWith("#") ? TextColor.fromHexString(colorName) : NamedTextColor.NAMES.value(colorName.toLowerCase(Locale.ROOT));
        if (color == null) {
            getLogger().warning("chat.couleur : « " + colorName + " » inconnue (nom de couleur Minecraft en anglais, ou #rrggbb), gris utilisé");
            color = NamedTextColor.GRAY;
        }
        List<Pattern> patterns = new ArrayList<>();
        for (String p : c.getStringList("chat.fenetre-demandes.commandes")) {
            try {
                patterns.add(Pattern.compile(p, Pattern.CASE_INSENSITIVE));
            } catch (PatternSyntaxException e) {
                getLogger().warning("Expression ignorée dans chat.fenetre-demandes.commandes : " + p + " (" + e.getDescription() + ")");
            }
        }
        settings = new Settings(c.getString("bedrock.prefixe", "."), tests,
                c.getBoolean("chat.montrer-commandes", true), c.getBoolean("chat.montrer-liens", true), color,
                c.getBoolean("chat.fenetre-demandes.actif", true),
                message("fenetre-titre"), message("fenetre-fermer"),
                List.copyOf(patterns), c.getLong("chat.fenetre-demandes.anti-doublon-ms", 3000),
                width(c.getInt("chat.fenetre-demandes.largeur-texte", 300)),
                width(c.getInt("chat.fenetre-demandes.largeur-boutons", 150)),
                Math.max(1, c.getInt("chat.fenetre-demandes.colonnes", 2)), text("ajout-chat"),
                c.getBoolean("emojis.actif", true));
        return error;
    }

    // Le message du socle nomme déjà le fichier, avec la ligne et le problème
    private static String problem(String file, Exception e) {
        return e instanceof InvalidConfigurationException ? e.getMessage() : file + " (" + e + ")";
    }

    // Les fenêtres refusent une largeur hors de 1 à 1024
    private static int width(int value) {
        return Math.max(1, Math.min(1024, value));
    }

    /** Fichier vide dont toutes les options prennent la valeur du jar. */
    private YamlConfiguration jarDefaults(String name) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(getResource(name), StandardCharsets.UTF_8)));
        return yaml;
    }

    private String text(String key) {
        String text = messages.getString(key);
        return text == null ? "" : text;
    }

    private Component message(String key) {
        return LEGACY.deserialize(text(key));
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, String @NotNull [] args) {
        if (args.length == 1 && args[0].equalsIgnoreCase("reload") && sender.hasPermission("shbedrock.admin.reload")) {
            String error = load();
            sender.sendMessage(error == null ? message("reload") : LEGACY.deserialize(text("reload-erreur").replace("%fichier%", error)));
            return true;
        }
        sender.sendMessage(message("usage"));
        return true;
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, String @NotNull [] args) {
        if (args.length == 1 && sender.hasPermission("shbedrock.admin.reload") && "reload".startsWith(args[0].toLowerCase(Locale.ROOT))) {
            return List.of("reload");
        }
        return List.of();
    }
}
