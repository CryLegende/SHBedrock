package org.Cry_Legende.sHBedrock;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChatRewriterTest {

    /** La même demande n'ouvre qu'une fenêtre dans le délai, et la mémoire ne garde personne au-delà. */
    @Test
    void uneDemandeNOuvreQuUneFenetreEtEstOublieeApres() {
        Map<UUID, ChatRewriter.Seen> vues = new HashMap<>();
        UUID alice = UUID.randomUUID(), bob = UUID.randomUUID();
        assertFalse(ChatRewriter.alreadyShown(vues, alice, "tpa de Carl", 1000, 3000));
        assertTrue(ChatRewriter.alreadyShown(vues, alice, "tpa de Carl", 2000, 3000));
        assertFalse(ChatRewriter.alreadyShown(vues, alice, "tpa de Zoé", 2100, 3000));
        assertFalse(ChatRewriter.alreadyShown(vues, bob, "tpa de Zoé", 2200, 3000));
        assertEquals(2, vues.size());
        assertFalse(ChatRewriter.alreadyShown(vues, bob, "tpa de Zoé", 5300, 3000));
        assertEquals(1, vues.size());
    }
}
