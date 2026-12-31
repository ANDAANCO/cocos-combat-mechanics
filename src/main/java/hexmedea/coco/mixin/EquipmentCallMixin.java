package hexmedea.coco.mixin;
import hexmedea.aghanim.equipment.EquipmentRuntime;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value=EquipmentRuntime.class,remap=false)
public interface EquipmentCallMixin {
    @Invoker("settleDamage") void coco$apply(LivingDamageEvent event);
}
