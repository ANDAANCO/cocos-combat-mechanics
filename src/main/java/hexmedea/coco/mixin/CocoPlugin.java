package hexmedea.coco.mixin;

import hexmedea.coco.forge.Compatibility;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** OFF and SHADOW never install an injection into the damage path. */
public final class CocoPlugin implements IMixinConfigPlugin {
    public boolean shouldApplyMixin(String target, String mixin) {
        String name=mixin.substring(mixin.lastIndexOf('.')+1);
        return switch (name) {
            case "CompanionArmorMixin" -> Compatibility.MOB_RESISTANCE && Compatibility.companionArmor();
            case "MaidEatingMixin" -> Compatibility.maidMeals();
            case "MobMagicMixin" -> Compatibility.active() && Compatibility.MOB_RESISTANCE;
            case "ArmorModifiersMixin" -> true; // read-only, also used by player previews
            case "PlayerArmorMixin" -> Compatibility.playerArmor();
            case "PlayerSwiftMixin" -> Compatibility.swiftArmor();
            case "StatValueMixin","StatPlayerMixin" -> true; // client uses the server's enable marker
            case "WearGuardMixin" -> Compatibility.GUARD;
            case "WearRefreshMixin" -> Compatibility.active();
            case "ArmorRulesMixin","ArmorSourceMixin" -> Compatibility.armor();
            case "ArmorNegativeMixin" -> Compatibility.active() && Compatibility.armor();
            case "TempoMixin" -> Compatibility.tempo();
            case "CofferMixin" -> Compatibility.coffer();
            case "OakMixin" -> Compatibility.oak();
            case "SmallHitMixin" -> Compatibility.charms();
            case "SpellApiMixin" -> Compatibility.spells();
            case "SpellCodexMixin" -> Compatibility.codex();
            case "SpellAuraMixin","SpellProducerMixin","SpellClawMixin" -> Compatibility.spells() && producerPresent(target);
            case "SpellSchoolMixin" -> Compatibility.school();
            case "SpellMixedMixin" -> Compatibility.mixed();
            case "DebtStrainMixin" -> Compatibility.strain();
            case "PlayerDefenseMixin" -> Compatibility.active() && !Compatibility.pack();
            case "PackPlayerMixin","WardEventMixin","WardMixin","EquipmentMixin","EquipmentCallMixin",
                 "DebtHeartEventMixin","DebtHeartMixin","DebtPendulumMixin","DebtPromiseMixin","DebtTickMixin",
                 "LifeIoMixin","LifePromiseMixin","LifeSaveMixin" -> Compatibility.pack();
            default -> throw new IllegalArgumentException("Unknown Coco hook "+name);
        };
    }
    private static boolean producerPresent(String target) {
        String id=target.startsWith("hexmedea.lagoon.") ? "lagoon_horrors"
            : target.startsWith("hexmedea.stardragon.") ? "star_dragon" : "aghanim_accessories";
        var file=net.minecraftforge.fml.loading.LoadingModList.get().getModFileById(id);
        return file!=null && java.nio.file.Files.isRegularFile(file.getFile().findResource(target.replace('.','/')+".class"));
    }
    public void onLoad(String pkg) {}
    public String getRefMapperConfig() { return null; }
    public List<String> getMixins() { return null; }
    public void acceptTargets(Set<String> ours, Set<String> others) {}
    public void preApply(String target, ClassNode node, String name, IMixinInfo info) {}
    public void postApply(String target, ClassNode node, String name, IMixinInfo info) {}
}
