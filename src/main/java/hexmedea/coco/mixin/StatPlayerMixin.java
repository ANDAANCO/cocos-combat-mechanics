package hexmedea.coco.mixin;

import hexmedea.coco.forge.PlayerStats;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=Player.class,remap=false)
abstract class StatPlayerMixin implements PlayerStats.ArmorInputs {
    @org.spongepowered.asm.mixin.Unique private double coco$personalArmor;
    @org.spongepowered.asm.mixin.Unique private int coco$swift;
    @Override public double coco$accessoryArmor() { return coco$personalArmor; }
    @Override public void coco$accessoryArmor(double value) { coco$personalArmor=value; }
    @Override public int coco$temporaryAgility() { return coco$swift; }
    @Override public void coco$temporaryAgility(int value) { coco$swift=value; }

    // Bind before load restores Health. A late login event would truncate saved health to the old cap.
    @Inject(method="<init>",at=@At("RETURN"),require=1)
    private void coco$stats(CallbackInfo ci) {
        PlayerStats.bind((Player)(Object)this);
    }
}
