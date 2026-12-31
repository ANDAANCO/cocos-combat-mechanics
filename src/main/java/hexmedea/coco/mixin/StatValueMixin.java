package hexmedea.coco.mixin;

import hexmedea.coco.forge.StatLink;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=AttributeInstance.class,remap=false)
abstract class StatValueMixin implements StatLink {
    @Unique private AttributeInstance coco$axis;
    @Unique private double coco$scale;

    @Override public void coco$link(AttributeInstance source,double scale) {
        coco$axis=source;
        coco$scale=scale;
    }
    @Override public double coco$bonus() {
        double bonus=StatLink.live(coco$axis)*coco$scale;
        if (bonus==0) return 0;
        var instance=(AttributeInstance)(Object)this;
        var attr=instance.m_22099_();
        // This single modifier scales the complete live speed to the host's limit.
        // Ordinary percentage modifiers still have no effect on the flat bonus.
        if (attr==Attributes.f_22283_ && hexmedea.coco.forge.Compatibility.coffer()) {
            var cap=instance.m_22111_(CofferMixin.coco$capId());
            if (cap!=null && cap.m_22217_()==net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.MULTIPLY_TOTAL
                    && cap.m_22218_()<0) bonus*=1+cap.m_22218_();
        }
        return bonus;
    }

    // Keep the native cache, modifiers and any accessor's percentage basis independent of the points.
    @Inject(method="m_22135_",at=@At("RETURN"),cancellable=true,require=1,allow=1)
    private void coco$append(CallbackInfoReturnable<Double> ci) {
        if (coco$axis==null) return;
        double bonus=coco$bonus();
        if (bonus==0) return;
        var attr=((AttributeInstance)(Object)this).m_22099_();
        double result=ci.getReturnValueD()+bonus;
        // Vanilla consumers retain the armor range. K10 and the combat sheet read the full rating via raw().
        ci.setReturnValue(attr==Attributes.f_22284_ ? attr.m_6740_(result) : result);
    }
}
