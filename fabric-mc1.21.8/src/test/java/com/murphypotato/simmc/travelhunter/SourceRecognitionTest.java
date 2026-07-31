package com.murphypotato.simmc.travelhunter;

import com.murphypotato.simmc.travelhunter.client.ContainerSourceRegistry;
import com.murphypotato.simmc.travelhunter.client.ClientAccessoryController;
import com.murphypotato.simmc.travelhunter.client.PresetSourceDetector;
import com.murphypotato.simmc.travelhunter.client.SourceTextSanitizer;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public final class SourceRecognitionTest {
    @Test
    void stripsFormattingControlsPrivateUseAndReplacementCharacters() {
        String raw = "§a\uE001服务器\u0000 饰品栏 � 预设";
        assertEquals("服务器 饰品栏 预设", SourceTextSanitizer.sanitize(raw));
        assertEquals("", SourceTextSanitizer.sanitize("\uE001\uE002§a�"));
    }

    @Test
    void enabledPresetNameWinsWhenTheSignalsAgree() {
        PresetSourceDetector.Result result = PresetSourceDetector.detect(List.of(
            new PresetSourceDetector.Control("minecraft:gray_dye", "预设 1"),
            new PresetSourceDetector.Control("minecraft:gray_dye", "预设 2"),
            new PresetSourceDetector.Control("minecraft:lime_dye", "预设 3（已启用）")
        ));

        assertEquals(3, result.presetNumber().orElseThrow());
        assertEquals(PresetSourceDetector.Evidence.ENABLED_NAME, result.evidence());
    }

    @Test
    void uniqueLimeDyeIsUsedWhenNoEnabledTextExists() {
        PresetSourceDetector.Result result = PresetSourceDetector.detect(List.of(
            new PresetSourceDetector.Control("minecraft:gray_dye", "预设 1"),
            new PresetSourceDetector.Control("minecraft:lime_dye", "预设 2"),
            new PresetSourceDetector.Control("minecraft:gray_dye", "预设 3")
        ));

        assertEquals(2, result.presetNumber().orElseThrow());
        assertEquals(PresetSourceDetector.Evidence.LIME_DYE, result.evidence());
    }

    @Test
    void conflictingPresetSignalsFallBackInsteadOfGuessing() {
        PresetSourceDetector.Result result = PresetSourceDetector.detect(List.of(
            new PresetSourceDetector.Control("minecraft:lime_dye", "预设 1"),
            new PresetSourceDetector.Control("minecraft:gray_dye", "预设 2（已启用）"),
            new PresetSourceDetector.Control("minecraft:gray_dye", "预设 3")
        ));

        assertTrue(result.presetNumber().isEmpty());
        assertEquals(PresetSourceDetector.Evidence.CONFLICT, result.evidence());

        ContainerSourceRegistry registry = new ContainerSourceRegistry();
        assertEquals(
            "本次容器页 1",
            registry.resolve(new Object(), "服务器饰品栏", List.of(
                new PresetSourceDetector.Control("minecraft:lime_dye", "预设 1"),
                new PresetSourceDetector.Control("minecraft:gray_dye", "预设 2（已启用）"),
                new PresetSourceDetector.Control("minecraft:gray_dye", "预设 3")
            )).displayTitle()
        );
    }

    @Test
    void genericSameNameContainersAreNumberedOnlyWithinTheSession() {
        ContainerSourceRegistry registry = new ContainerSourceRegistry();
        Object first = new Object();
        Object second = new Object();

        assertEquals("木桶 1", registry.resolve(first, "木桶", List.of()).displayTitle());
        assertEquals("木桶 1", registry.resolve(first, "木桶", List.of()).displayTitle());
        assertEquals("木桶 2", registry.resolve(second, "木桶", List.of()).displayTitle());
    }

    @Test
    void unreadableContainerTitlesUseCanonicalPageFallbacks() {
        ContainerSourceRegistry registry = new ContainerSourceRegistry();
        assertEquals("本次容器页 1", registry.resolve(new Object(), "\uE001§a�", List.of()).displayTitle());
    }

    @Test
    void scanSummarySeparatesNewExistingAndReviewCounts() {
        assertEquals(
            "识别 8 件：新增 3 件，库内已有 4 件，待复核 1 件",
            new ClientAccessoryController.ScanSummary(8, 3, 4, 1).message()
        );
    }
}
