package org.Cry_Legende.sHBedrock;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextReplacementConfig;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import java.util.regex.Pattern;

/**
 * Bedrock n'a aucun caractère au-delà de U+FFFF : un émoji s'affiche en « ? ». Le pack du serveur (SkyHandBedrock) dessine
 * les émojis U+1F000 à U+1FAFF dans la zone privée U+E200 à U+ECFF, avec les dessins du client Java. Ici, chaque émoji
 * d'un texte envoyé à un joueur Bedrock est remplacé par son caractère privé ; les joints d'émoji (U+200D, U+FE0F),
 * inconnus de Bedrock, sont retirés.
 */
final class Emojis {

    static final int FIRST = 0x1F000;
    static final int END = 0x1FB00;
    static final int PRIVATE = 0xE200;

    private static final Pattern EMOJI = Pattern.compile("[\\x{1F000}-\\x{1FAFF}]|\\x{FE0F}|\\x{200D}");
    private static final TextReplacementConfig REPLACE = TextReplacementConfig.builder()
            .match(EMOJI)
            .replacement((match, builder) -> {
                int code = match.group().codePointAt(0);
                return builder.content(code >= FIRST && code < END ? String.valueOf((char) (PRIVATE + code - FIRST)) : "");
            })
            .build();

    private Emojis() {
    }

    /** Le texte pour Bedrock, ou le même objet s'il n'y a rien à remplacer. */
    static Component adapt(Component text) {
        if (text == null || !contains(text)) return text;
        return text.replaceText(REPLACE);
    }

    private static boolean contains(Component text) {
        String plain = PlainTextComponentSerializer.plainText().serialize(text);
        for (int i = 0; i < plain.length(); i++) {
            char c = plain.charAt(i);
            if (Character.isSurrogate(c) || c == '‍' || c == '️') return true;
        }
        return false;
    }
}
