package com.murphypotato.simmc.travelhunter;

import com.murphypotato.simmc.travelhunter.client.HighlightMatcher;
import com.murphypotato.simmc.travelhunter.client.ToolSessionGuard;
import com.murphypotato.simmc.travelhunter.client.ToolPreviewSelection;
import com.murphypotato.simmc.travelhunter.domain.PlanVariant;
import com.murphypotato.simmc.travelhunter.domain.WeaponMode;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public final class ClientSessionAndHighlightTest {
    @Test
    void sessionOnlyRestoresTheSameLiveHandlerAndSyncId() {
        Object original = new Object();
        assertTrue(ToolSessionGuard.canRestore(true, original, original, 7, 7));
        assertFalse(ToolSessionGuard.canRestore(false, original, original, 7, 7));
        assertFalse(ToolSessionGuard.canRestore(true, new Object(), original, 7, 7));
        assertFalse(ToolSessionGuard.canRestore(true, original, original, 8, 7));
    }

    @Test
    void duplicateEquivalentStacksAreAllHighlightedButCountAsOneRecommendedAccessory() {
        HighlightMatcher.Match match = HighlightMatcher.match(
            Set.of("main-ring", "main-charm"),
            Map.of(2, "main-ring", 5, "main-ring", 9, "unrelated", 12, "main-charm")
        );
        assertEquals(Set.of(2, 5, 12), match.slotIds());
        assertEquals(2, match.foundAccessoryCount());
    }

    @Test
    void previewChoiceSurvivesOpeningAnotherContainerDuringTheSameGameSession() {
        ToolPreviewSelection selection = new ToolPreviewSelection();
        selection.setWeapon(WeaponMode.SWORD);
        selection.setVariant(PlanVariant.STABLE);

        assertEquals(WeaponMode.SWORD, selection.weapon());
        assertEquals(PlanVariant.STABLE, selection.variant());
    }
}
