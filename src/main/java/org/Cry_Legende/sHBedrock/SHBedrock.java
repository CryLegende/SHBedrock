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
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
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

    private volatile Settings settings;
    private YamlConfiguration messages;
    private ChatRewriter chat;
    private TextPackets texts;

    @Override
    public void onEnable() {
        Socle.demarrer(this);
        String error = load();
        if (error != null) getLogger().severe("Erreur dans " + error + " : valeurs par défaut utilisées");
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

    boolean isBedrock(String name, UUID uuid) {
        Settings s = settings;
        if (uuid != null && uuid.getMostSignificantBits() == 0L) return true;
        if (name == null) return false;
        return (!s.prefix().isEmpty() && name.startsWith(s.prefix())) || s.testNames().contains(name.toLowerCase(Locale.ROOT));
    }

    /**
     * Relit config.yml et messages.yml, en y ajoutant les options nouvelles du jar. Un fichier illisible laisse
     * l'ancienne configuration en place ; rend son nom, ou null si tout est lu. Au démarrage, il n'y a rien à garder :
     * les valeurs du jar s'appliquent et le nom du fichier est rendu.
     */
    private String load() {
        String error = null;
        YamlConfiguration c;
        YamlConfiguration m;
        try {
            c = FichierConfig.charger(this, "config.yml");
        } catch (IOException | InvalidConfigurationException e) {
            if (settings != null) return "config.yml";
            c = jarDefaults("config.yml");
            error = "config.yml";
        }
        try {
            m = FichierConfig.charger(this, "messages.yml");
        } catch (IOException | InvalidConfigurationException e) {
            if (messages != null) return "messages.yml";
            m = jarDefaults("messages.yml");
            error = error == null ? "messages.yml" : error;
        }
        messages = m;

        Set<String> tests = new HashSet<>();
        for (String n : c.getStringList("bedrock.noms-de-test")) tests.add(n.toLowerCase(Locale.ROOT));
        String colorName = c.getString("chat.couleur", "gray");
        TextColor color = colorName.startsWith("#") ? TextColor.fromHexString(colorName) : NamedTextColor.NAMES.value(colorName.toLowerCase(Locale.ROOT));
        if (color == null) color = NamedTextColor.GRAY;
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
