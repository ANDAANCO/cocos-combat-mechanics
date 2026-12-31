package hexmedea.coco.forge;

import net.minecraft.world.entity.ai.attributes.AttributeInstance;

/** A target reads one axis on demand. No derived value is serialized or reused as a multiplier base. */
public interface StatLink {
    // Vanilla sends transient modifiers along with the axis, but does not put them in player saves.
    java.util.UUID ENABLED=java.util.UUID.fromString("64c93fd4-37b1-461a-8b1d-ef5244da421d");
    static double live(AttributeInstance axis) {
        if (axis==null) return 0;
        double n=axis.m_22135_();
        return n>0 && Double.isFinite(n) && axis.m_22111_(ENABLED)!=null ? n : 0;
    }
    void coco$link(AttributeInstance source, double scale);
    double coco$bonus();
}
