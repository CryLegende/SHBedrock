package org.Cry_Legende.sHBedrock;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class EmojisTest {

    @Test
    void unEmojiPrendSonCaractereDuPackEtLesJointsPartent() {
        Component text = Component.text("Salut ").append(Component.text("\uD83C\uDF81\uFE0F !"));
        // U+1F381 : 0xE200 + 0x381
        assertEquals("Salut \uE581 !", PlainTextComponentSerializer.plainText().serialize(Emojis.adapt(text)));
    }

    @Test
    void unTexteSansEmojiEstRenduTelQuel() {
        Component text = Component.text("Salut \u2764");
        assertSame(text, Emojis.adapt(text));
    }
}
