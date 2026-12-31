package hexmedea.coco.mixin;

import hexmedea.aghanim.equipment.EquipmentRuntime;
import hexmedea.coco.forge.PlayerStats;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The same provider writes both persistent equipment agility and a temporary Swift bonus. */
@Pseudo
@Mixin(targets="hexmedea.aghanim.equipment.FourPoints",remap=false)
abstract class PlayerSwiftMixin {
    @Shadow @Final private static int SWIFT;

    @Inject(method="update",at=@At("RETURN"),require=1)
    private static void coco$swift(ServerPlayer player,EquipmentRuntime.Loadout gear,boolean swift,CallbackInfo ci) {
        ((PlayerStats.ArmorInputs)player).coco$temporaryAgility(swift ? SWIFT : 0);
    }
}
