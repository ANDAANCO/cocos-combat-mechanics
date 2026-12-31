package hexmedea.coco.mixin;

import hexmedea.coco.forge.ArmorWear;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=ItemStack.class,remap=false)
abstract class WearGuardMixin {
    // In Forge 47.4.20 this single store writes points minus the Unbreaking saves.
    // Both the durability trigger and the subsequent break decision see the corrected cost.
    @ModifyVariable(method="m_220157_",at=@At("STORE"),argsOnly=true,index=1,require=1,allow=1)
    private int coco$lastPoint(int actual,int requested,RandomSource random,ServerPlayer player) {
        return ArmorWear.protect((ItemStack)(Object)this,actual,player);
    }

    @Inject(method="m_41721_",at=@At("RETURN"),require=1,allow=1)
    private void coco$repair(int damage,CallbackInfo ci) {
        if (damage<=0) ArmorWear.repaired((ItemStack)(Object)this);
    }
}
