package org.Cry_Legende.sHBedrock;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerCommon;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSystemChatMessage;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Bedrock ne peut pas cliquer dans le chat. Pour un joueur Bedrock seulement, juste avant l'envoi d'un message système :
 * la commande ou le lien d'un texte cliquable est ajouté entre parenthèses quand le message ne le montre pas, et une
 * demande (TPA, duel, échange…) ouvre en plus une fenêtre avec un bouton par choix, que Geyser montre en formulaire.
 */
final class ChatRewriter {

    private final SHBedrock plugin;
    private PacketListenerCommon listener;
    // Dernière demande montrée en fenêtre à chaque joueur, pour ne pas l'ouvrir deux fois ; oubliée passé le délai
    private final Map<UUID, Seen> lastRequest = new ConcurrentHashMap<>();

    record Seen(String text, long at) {
    }

    private record Clickable(Component node, ClickEvent.Action action, String value) {
    }

    ChatRewriter(SHBedrock plugin) {
        this.plugin = plugin;
    }

    void register() {
        listener = PacketEvents.getAPI().getEventManager().registerListener(new PacketListenerAbstract(PacketListenerPriority.HIGHEST) {
            @Override
            public void onPacketSend(PacketSendEvent event) {
                if (event.getPacketType() != PacketType.Play.Server.SYSTEM_CHAT_MESSAGE) return;
                if (event.getUser() == null || !plugin.isBedrock(event.getUser().getName(), event.getUser().getUUID())) return;
                try {
                    handle(event);
                } catch (RuntimeException | LinkageError e) {
                    // Le message part tel quel : mieux vaut un texte non adapté qu'un message perdu
                    plugin.failed("Message non adapté pour " + event.getUser().getName(), e);
                }
            }
        });
    }

    void unregister() {
        if (listener != null) PacketEvents.getAPI().getEventManager().unregisterListener(listener);
        listener = null;
    }

    private void handle(PacketSendEvent event) {
        WrapperPlayServerSystemChatMessage packet = new WrapperPlayServerSystemChatMessage(event);
        if (packet.isOverlay()) return;
        Component message = packet.getMessage();
        if (message == null) return;
        Component original = message;
        if (plugin.settings().emojis()) message = Emojis.adapt(message);

        List<Clickable> clickables = new ArrayList<>();
        collect(message, clickables);
        if (clickables.isEmpty()) {
            if (message != original) {
                packet.setMessage(message);
                event.markForReEncode(true);
            }
            return;
        }

        SHBedrock.Settings s = plugin.settings();
        String plain = PlainTextComponentSerializer.plainText().serialize(message);
        String visible = normalise(plain);

        Component rewritten = rewrite(message, visible, new HashSet<>(), s);
        if (rewritten != original) {
            packet.setMessage(rewritten);
            event.markForReEncode(true);
        }

        if (!s.requestDialog()) return;
        List<Clickable> choices = new ArrayList<>();
        for (Clickable c : clickables) {
            if (c.action() == ClickEvent.Action.RUN_COMMAND && isRequest(command(c.value()), s.requestCommands())) choices.add(c);
        }
        if (choices.isEmpty()) return;
        Object handle = event.getPlayer();
        if (!(handle instanceof Player player)) return;
        if (alreadyShown(lastRequest, player.getUniqueId(), plain, System.currentTimeMillis(), s.dedupMillis())) return;
        Component shown = message;
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) player.showDialog(dialog(shown, choices, s));
        });
    }

    // Vrai si ce joueur vient de voir cette demande ; sinon elle est notée, et celles de tout le monde passées de délai sont oubliées
    static boolean alreadyShown(Map<UUID, Seen> shown, UUID player, String text, long now, long delay) {
        shown.values().removeIf(seen -> now - seen.at() >= delay);
        Seen seen = shown.get(player);
        if (seen != null && seen.text().equals(text)) return true;
        shown.put(player, new Seen(text, now));
        return false;
    }

    // Les textes cliquables du message ; un texte cliquable compte en entier, ses enfants avec lui
    private static void collect(Component node, List<Clickable> out) {
        ClickEvent click = node.clickEvent();
        if (click != null) {
            String value = textValue(click);
            if (value != null) {
                out.add(new Clickable(node, click.action(), value));
                return;
            }
        }
        for (Component child : node.children()) collect(child, out);
    }

    private Component rewrite(Component node, String visible, Set<String> added, SHBedrock.Settings s) {
        ClickEvent click = node.clickEvent();
        String value = click == null ? null : textValue(click);
        if (value != null) {
            String hint = hint(click.action(), value, visible, s);
            if (hint == null || !added.add(hint)) return node;
            Component extra = Component.text(s.hintFormat().replace("%ajout%", hint), Style.style(s.color())
                    .decoration(TextDecoration.BOLD, false).decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.UNDERLINED, false));
            return Component.textOfChildren(node, extra);
        }
        List<Component> children = node.children();
        if (children.isEmpty()) return node;
        List<Component> next = new ArrayList<>(children.size());
        boolean changed = false;
        for (Component child : children) {
            Component c = rewrite(child, visible, added, s);
            changed |= c != child;
            next.add(c);
        }
        return changed ? node.children(next) : node;
    }

    // Ce qu'il faut ajouter pour ce texte cliquable, ou null s'il n'y a rien à ajouter (déjà visible, action inconnue)
    private static String hint(ClickEvent.Action action, String value, String visible, SHBedrock.Settings s) {
        if (action == ClickEvent.Action.RUN_COMMAND || action == ClickEvent.Action.SUGGEST_COMMAND) {
            if (!s.showCommands()) return null;
            String cmd = command(value);
            if (cmd.length() <= 1 || visible.contains(normalise(cmd)) || visible.contains(normalise(cmd.substring(1)))) return null;
            return cmd;
        }
        if (action == ClickEvent.Action.OPEN_URL) {
            if (!s.showLinks()) return null;
            String url = value.trim().replaceFirst("(?i)^https?://", "").replaceFirst("/$", "");
            if (url.isEmpty() || visible.contains(normalise(url))) return null;
            return url;
        }
        return null;
    }

    private Dialog dialog(Component message, List<Clickable> choices, SHBedrock.Settings s) {
        DialogBase base = DialogBase.builder(s.dialogTitle())
                .body(List.of(DialogBody.plainMessage(message, s.dialogTextWidth())))
                .canCloseWithEscape(true).pause(false)
                .afterAction(DialogBase.DialogAfterAction.CLOSE)
                .build();
        List<ActionButton> buttons = new ArrayList<>();
        for (Clickable c : choices) {
            Component label = c.node().clickEvent(null).hoverEvent(null);
            if (normalise(PlainTextComponentSerializer.plainText().serialize(label)).isEmpty()) label = Component.text(command(c.value()));
            buttons.add(ActionButton.builder(label).width(s.dialogButtonWidth())
                    .action(DialogAction.staticAction(ClickEvent.runCommand(command(c.value())))).build());
        }
        DialogType type = DialogType.multiAction(buttons).columns(Math.min(s.dialogColumns(), buttons.size()))
                .exitAction(ActionButton.builder(s.closeLabel()).width(s.dialogButtonWidth()).build()).build();
        return Dialog.create(f -> f.empty().base(base).type(type));
    }

    private static boolean isRequest(String command, List<Pattern> patterns) {
        for (Pattern p : patterns) {
            if (p.matcher(command).find()) return true;
        }
        return false;
    }

    private static String textValue(ClickEvent click) {
        return click.payload() instanceof ClickEvent.Payload.Text text ? text.value() : null;
    }

    private static String command(String value) {
        String v = value.trim();
        return v.startsWith("/") ? v : "/" + v;
    }

    private static String normalise(String text) {
        return text.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
    }
}
