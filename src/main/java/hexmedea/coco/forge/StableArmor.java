package hexmedea.coco.forge;

import hexmedea.coco.mixin.ArmorModifiersMixin;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraftforge.fml.ModList;
import static net.minecraft.world.entity.ai.attributes.Attributes.f_22284_;

/** Read the current loadout only when a spell or an inspection needs it. Never edit physical armor. */
final class StableArmor {
    private static final EquipmentSlot[] SLOTS=EquipmentSlot.values();
    private static final UUID COMPANION=UUID.fromString("4d459832-2c0d-4fb3-ac9b-39a7ee9c09f9");

    private static boolean fromEffect(LivingEntity entity,UUID id) {
        // Vanilla also saves many *timed* potion modifiers with the permanent set.
        for (var effect:entity.m_21221_().keySet()) {
            var mod=effect.m_19485_().get(f_22284_);
            if (mod!=null && id.equals(mod.m_22209_())) return true;
        }
        return false;
    }

    static double read(LivingEntity entity) {
        AttributeInstance armor=entity.m_21051_(f_22284_);
        if (armor==null) return 0;
        double base=armor.m_22115_();
        var stable=new HashMap<UUID,AttributeModifier>();
        for (var mod:((ArmorModifiersMixin)(Object)armor).coco$permanent()) {
            if (!fromEffect(entity,mod.m_22209_())) stable.put(mod.m_22209_(),mod);
        }
        // Read the actual slots, even between a swap and the next vanilla armor refresh.
        for (var slot:SLOTS) {
            var item=entity.m_6844_(slot);
            if (!item.m_41619_()) for (var mod:item.m_41638_(slot).get(f_22284_))
                stable.put(mod.m_22209_(),mod);
        }
        double flat=0;
        if (entity instanceof PlayerStats.ArmorInputs player) {
            base+=player.coco$accessoryArmor();
            // Coco adds agility after all armor multipliers. Swift's short buff stays physical.
            double agility=StatLink.live(entity.m_21051_(PlayerStats.AGILITY.get()));
            flat=Math.max(0,agility-player.coco$temporaryAgility())*hexmedea.coco.Stats.ARMOR;
        } else if (entity instanceof MobResistance.PersonalGear gear) base+=gear.coco$gearArmor();
        if (ModList.get().isLoaded("curios") && hasModifiers(armor)) Curios.include(entity,armor,stable);
        double add=0,scale=0,total=1;
        for (var mod:stable.values()) {
            double value=mod.m_22218_();
            switch (mod.m_22217_()) {
                case ADDITION -> add+=value;
                case MULTIPLY_BASE -> scale+=value;
                case MULTIPLY_TOTAL -> total*=1+value;
            }
        }
        double value=(base+add)*(1+scale)*total+flat;
        return Double.isFinite(value) ? Math.max(0,value) : 0;
    }

    private static boolean hasModifiers(AttributeInstance armor) {
        for (var op:AttributeModifier.Operation.values()) if (!armor.m_22104_(op).isEmpty()) return true;
        return false;
    }

    private static final class Curios {
        static void include(LivingEntity entity,AttributeInstance armor,Map<UUID,AttributeModifier> stable) {
            top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(entity).ifPresent(inv->
                inv.getCurios().forEach((key,handler)->{
                    var items=handler.getStacks();
                    for (int i=0;i<items.getSlots();i++) {
                        var stack=items.getStackInSlot(i);
                        if (stack.m_41619_()) continue;
                        var ctx=new top.theillusivec4.curios.api.SlotContext(key,entity,i,false,handler.getRenders().get(i));
                        var id=top.theillusivec4.curios.api.CuriosApi.getSlotUuid(ctx);
                        for (var mod:top.theillusivec4.curios.api.CuriosApi.getAttributeModifiers(ctx,id,stack).get(f_22284_)) {
                            var active=armor.m_22111_(mod.m_22209_());
                            if (active!=null && !COMPANION.equals(active.m_22209_())) stable.put(active.m_22209_(),active);
                        }
                    }
                }));
        }
    }
}
