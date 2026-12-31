package hexmedea.coco.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import hexmedea.coco.compat.MaidMeals;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** TLM's direct feeding skips Forge Finish. Its post-eat event may already hold an empty stack. */
@Mixin(value=EntityMaid.class,remap=false)
abstract class MaidEatingMixin {
    @Unique private Item coco$serving;
    @Unique private int coco$before;

    @Inject(method="m_7378_",at=@At("HEAD"))
    private void coco$loadBonus(CompoundTag data, CallbackInfo ci) {
        MaidMeals.restore((EntityMaid)(Object)this,false);
    }

    @Inject(method="m_5584_",at=@At("HEAD"))
    private void coco$remember(Level level, ItemStack stack, CallbackInfoReturnable<ItemStack> ci) {
        if (level.f_46443_) return;
        coco$serving=stack.m_41720_();
        coco$before=stack.m_41613_();
    }

    @Inject(method="m_5584_",at=@At("RETURN"))
    private void coco$ate(Level level, ItemStack stack, CallbackInfoReturnable<ItemStack> ci) {
        Item food=coco$serving;
        coco$serving=null;
        if (food!=null && stack.m_41613_()<coco$before)
            MaidMeals.eaten((EntityMaid)(Object)this,food);
    }
}
