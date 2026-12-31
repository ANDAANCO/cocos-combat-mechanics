package hexmedea.coco.mixin;

import hexmedea.aghanim.combat.Dlc1Combat;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value=Dlc1Combat.class, remap=false)
public interface CofferMixin {
    @org.spongepowered.asm.mixin.gen.Invoker("refreshCofferSpeedCap")
    static void coco$refresh(net.minecraft.server.level.ServerPlayer player) { throw new AssertionError(); }
    @Accessor("COFFER_CAP_MODIFIER") static UUID coco$capId() { throw new AssertionError(); }
}
