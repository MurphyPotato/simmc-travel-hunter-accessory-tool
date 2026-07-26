package com.murphypotato.simmc.travelhunter.client;

import com.murphypotato.simmc.travelhunter.domain.AccessorySource;
import net.minecraft.item.ItemStack;

import java.util.Objects;

public record CapturedStack(ItemStack stack, AccessorySource source, String displayContainerTitle) {
    public CapturedStack {
        stack = stack.copy();
        displayContainerTitle = Objects.requireNonNullElse(displayContainerTitle, source.containerTitle()).strip();
        if (displayContainerTitle.isEmpty()) displayContainerTitle = source.containerTitle();
        if (displayContainerTitle.length() > 200) displayContainerTitle = displayContainerTitle.substring(0, 200);
    }
}
