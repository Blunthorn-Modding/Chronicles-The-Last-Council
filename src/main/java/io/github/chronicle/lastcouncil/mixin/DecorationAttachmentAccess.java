package io.github.chronicle.lastcouncil.mixin;

import net.minecraft.entity.decoration.AbstractDecorationEntity;
import net.minecraft.util.math.Box;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(AbstractDecorationEntity.class)
public interface DecorationAttachmentAccess {
    @Invoker("getAttachmentBox")
    Box chronicle$attachmentBox();
}
