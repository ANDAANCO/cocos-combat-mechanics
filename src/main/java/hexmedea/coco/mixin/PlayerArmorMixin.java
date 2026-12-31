package hexmedea.coco.mixin;

import hexmedea.aghanim.catalog.ItemDefinition.Stat;
import hexmedea.coco.forge.PlayerStats;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The input contains equipped armor before the host merges auras and temporary effects. */
@Pseudo
@Mixin(targets="hexmedea.aghanim.equipment.EquipmentRuntime",remap=false)
abstract class PlayerArmorMixin {
    @Inject(method="applyAttributes",at=@At("RETURN"),require=1)
    private void coco$personalArmor(ServerPlayer player,Map<Stat,Double> gear,CallbackInfo ci) {
        ((PlayerStats.ArmorInputs)player).coco$accessoryArmor(gear.getOrDefault(Stat.ARMOR,0d));
    }
}
