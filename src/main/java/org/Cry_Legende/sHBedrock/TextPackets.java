package org.Cry_Legende.sHBedrock;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerCommon;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.component.ComponentTypes;
import com.github.retrooper.packetevents.protocol.component.builtin.item.ItemLore;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerActionBar;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerBossBar;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerOpenWindow;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerScoreboardObjective;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetSlot;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetTitleSubtitle;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetTitleText;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerTeams;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerUpdateScore;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerWindowItems;
import net.kyori.adventure.text.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Les émojis des textes autres que le chat (titres, barre d'action, barres de boss, scoreboard, noms flottants et textes
 * des entités, titres et objets des menus), pour un joueur Bedrock seulement. Le chat passe par {@link ChatRewriter}.
 */
final class TextPackets {

    private final SHBedrock plugin;
    private PacketListenerCommon listener;

    TextPackets(SHBedrock plugin) {
        this.plugin = plugin;
    }

    void register() {
        listener = PacketEvents.getAPI().getEventManager().registerListener(new PacketListenerAbstract(PacketListenerPriority.HIGHEST) {
            @Override
            public void onPacketSend(PacketSendEvent event) {
                if (!plugin.settings().emojis()) return;
                if (event.getUser() == null || !plugin.isBedrock(event.getUser().getName(), event.getUser().getUUID())) return;
                try {
                    if (handle(event)) event.markForReEncode(true);
                } catch (RuntimeException e) {
                    plugin.getLogger().warning("Texte non adapté (" + event.getPacketType() + ") pour " + event.getUser().getName() + " : " + e);
                }
            }
        });
    }

    void unregister() {
        if (listener != null) PacketEvents.getAPI().getEventManager().unregisterListener(listener);
        listener = null;
    }

    // Vrai si le paquet a changé
    private boolean handle(PacketSendEvent event) {
        PacketTypeCommon type = event.getPacketType();
        if (type == PacketType.Play.Server.SET_TITLE_TEXT) {
            WrapperPlayServerSetTitleText p = new WrapperPlayServerSetTitleText(event);
            Component c = Emojis.adapt(p.getTitle());
            if (c == p.getTitle()) return false;
            p.setTitle(c);
            return true;
        }
        if (type == PacketType.Play.Server.SET_TITLE_SUBTITLE) {
            WrapperPlayServerSetTitleSubtitle p = new WrapperPlayServerSetTitleSubtitle(event);
            Component c = Emojis.adapt(p.getSubtitle());
            if (c == p.getSubtitle()) return false;
            p.setSubtitle(c);
            return true;
        }
        if (type == PacketType.Play.Server.ACTION_BAR) {
            WrapperPlayServerActionBar p = new WrapperPlayServerActionBar(event);
            Component c = Emojis.adapt(p.getActionBarText());
            if (c == p.getActionBarText()) return false;
            p.setActionBarText(c);
            return true;
        }
        if (type == PacketType.Play.Server.BOSS_BAR) {
            WrapperPlayServerBossBar p = new WrapperPlayServerBossBar(event);
            Component c = Emojis.adapt(p.getTitle());
            if (c == p.getTitle()) return false;
            p.setTitle(c);
            return true;
        }
        if (type == PacketType.Play.Server.SCOREBOARD_OBJECTIVE) {
            WrapperPlayServerScoreboardObjective p = new WrapperPlayServerScoreboardObjective(event);
            Component c = Emojis.adapt(p.getDisplayName());
            if (c == p.getDisplayName()) return false;
            p.setDisplayName(c);
            return true;
        }
        if (type == PacketType.Play.Server.UPDATE_SCORE) {
            WrapperPlayServerUpdateScore p = new WrapperPlayServerUpdateScore(event);
            Component c = Emojis.adapt(p.getEntityDisplayName());
            if (c == p.getEntityDisplayName()) return false;
            p.setEntityDisplayName(c);
            return true;
        }
        if (type == PacketType.Play.Server.TEAMS) {
            WrapperPlayServerTeams p = new WrapperPlayServerTeams(event);
            Optional<WrapperPlayServerTeams.ScoreBoardTeamInfo> info = p.getTeamInfo();
            if (info.isEmpty()) return false;
            WrapperPlayServerTeams.ScoreBoardTeamInfo i = info.get();
            Component prefix = Emojis.adapt(i.getPrefix()), suffix = Emojis.adapt(i.getSuffix()), name = Emojis.adapt(i.getDisplayName());
            if (prefix == i.getPrefix() && suffix == i.getSuffix() && name == i.getDisplayName()) return false;
            i.setPrefix(prefix);
            i.setSuffix(suffix);
            i.setDisplayName(name);
            p.setTeamInfo(i);
            return true;
        }
        if (type == PacketType.Play.Server.OPEN_WINDOW) {
            WrapperPlayServerOpenWindow p = new WrapperPlayServerOpenWindow(event);
            Component c = Emojis.adapt(p.getTitle());
            if (c == p.getTitle()) return false;
            p.setTitle(c);
            return true;
        }
        if (type == PacketType.Play.Server.WINDOW_ITEMS) {
            WrapperPlayServerWindowItems p = new WrapperPlayServerWindowItems(event);
            boolean changed = false;
            for (ItemStack item : p.getItems()) changed |= adapt(item);
            if (p.getCarriedItem().isPresent()) changed |= adapt(p.getCarriedItem().get());
            if (changed) p.setItems(p.getItems());
            return changed;
        }
        if (type == PacketType.Play.Server.SET_SLOT) {
            WrapperPlayServerSetSlot p = new WrapperPlayServerSetSlot(event);
            return adapt(p.getItem());
        }
        if (type == PacketType.Play.Server.ENTITY_METADATA) {
            WrapperPlayServerEntityMetadata p = new WrapperPlayServerEntityMetadata(event);
            boolean changed = false;
            for (EntityData<?> data : p.getEntityMetadata()) changed |= adapt(data);
            return changed;
        }
        return false;
    }

    // Nom et lore d'un objet (menus, inventaire)
    private static boolean adapt(ItemStack item) {
        if (item == null || item.isEmpty()) return false;
        boolean changed = false;
        Optional<Component> custom = item.getComponent(ComponentTypes.CUSTOM_NAME);
        if (custom.isPresent()) {
            Component c = Emojis.adapt(custom.get());
            if (c != custom.get()) {
                item.setComponent(ComponentTypes.CUSTOM_NAME, c);
                changed = true;
            }
        }
        Optional<Component> name = item.getComponent(ComponentTypes.ITEM_NAME);
        if (name.isPresent()) {
            Component c = Emojis.adapt(name.get());
            if (c != name.get()) {
                item.setComponent(ComponentTypes.ITEM_NAME, c);
                changed = true;
            }
        }
        Optional<ItemLore> lore = item.getComponent(ComponentTypes.LORE);
        if (lore.isPresent()) {
            List<Component> lines = new ArrayList<>();
            boolean loreChanged = false;
            for (Component line : lore.get().getLines()) {
                Component c = Emojis.adapt(line);
                loreChanged |= c != line;
                lines.add(c);
            }
            if (loreChanged) {
                item.setComponent(ComponentTypes.LORE, new ItemLore(lines));
                changed = true;
            }
        }
        return changed;
    }

    // Nom flottant (Component facultatif) et texte d'un text_display (Component)
    @SuppressWarnings("unchecked")
    private static boolean adapt(EntityData<?> data) {
        Object value = data.getValue();
        if (value instanceof Component c) {
            Component n = Emojis.adapt(c);
            if (n == c) return false;
            ((EntityData<Component>) data).setValue(n);
            return true;
        }
        if (value instanceof Optional<?> o && o.isPresent() && o.get() instanceof Component c) {
            Component n = Emojis.adapt(c);
            if (n == c) return false;
            ((EntityData<Optional<Component>>) data).setValue(Optional.of(n));
            return true;
        }
        return false;
    }
}
