package hexmedea.coco.pack;

import static hexmedea.coco.Mitigation.*;
import hexmedea.coco.forge.PlayerDefense;
import hexmedea.coco.forge.PlayerStats;
import hexmedea.coco.forge.Compatibility;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.registries.ForgeRegistries;

/** All segments come from the same hit. A bypass flag applies to one layer only. */
public record Incoming(double physical, double magic, double common, double wearingShare) {
    private static final TagKey<DamageType> PHYS = tag("barrier_physical");
    private static final TagKey<DamageType> MAGIC_TAG = tag("barrier_magic");
    private static final ResourceLocation OAK = ResourceLocation.fromNamespaceAndPath("irons_spellbooks","oakskin");
    private static TagKey<DamageType> tag(String name) {
        return TagKey.m_203882_(Registries.f_268580_,ResourceLocation.fromNamespaceAndPath("aghanim_accessories",name));
    }
    float total() {
        double sum=physical+magic+common;
        // A positive quote at the Forge float boundary must remain distinct from a veto.
        return sum>0 ? Math.max(Float.MIN_VALUE,(float)sum) : 0;
    }

    /** Each producer supplies data, never a damage or shield algorithm. */
    private record Split(double magicShare,double armoredFraction) {
        private static final Split SPELL=new Split(1,0);
        private static final Split ARMOR=new Split(0,1);
        private static final Split BYPASS=new Split(0,0);
        private static final Map<ResourceLocation,Split> HYBRIDS=Map.of(
            ResourceLocation.fromNamespaceAndPath("guyuan_haunts","moon_wave"),new Split(0,.7),
            ResourceLocation.fromNamespaceAndPath("lagoon_horrors","claw"),new Split(.5,1));
        static Split read(DamageSource s,boolean wears) {
            if(Compatibility.spells() ? Spells.isSpell(s) : PlayerDefense.magic(s))return SPELL;
            var key=s.m_269150_().m_203543_();
            Split fallback=wears?ARMOR:BYPASS;
            if (key.isEmpty()) return fallback;
            var id=key.get().m_135782_();
            if (!Compatibility.mixed() && id.m_135827_().equals("lagoon_horrors")) return fallback;
            return HYBRIDS.getOrDefault(id,fallback);
        }
    }
    public static float damage(Player p,DamageSource s,float amount) {
        return amount>0 ? quoteHit(p,s,amount).total() : 0;
    }
    private static Defense physical(Player player,DamageSource source,double epf,double effect) {
        if (Compatibility.armor()) return Armor.read(player,source,epf,effect);
        var base=Panel.read(player);
        return Defense.of(base.armor(),base.toughness(),epf,effect);
    }
    static Incoming quoteHit(Player p, DamageSource s, float raw) {
        boolean noEffects=s.m_269533_(DamageTypeTags.f_268437_);
        boolean noRes=noEffects || s.m_269533_(DamageTypeTags.f_268630_);
        double epf=noEffects || s.m_269533_(DamageTypeTags.f_268413_) ? 0 :
            Math.max(0,EnchantmentHelper.m_44856_(p.m_6168_(),s));
        var resist=p.m_21124_(MobEffects.f_19606_);
        var bark=Compatibility.oak() ? ForgeRegistries.MOB_EFFECTS.getValue(OAK) : null;
        var oak=bark instanceof PlayerDefense.OakFallback ? p.m_21124_(bark) : null;
        double r=resist==null || noRes ? 0 : resist.m_19564_()+1.;
        double b=oak==null || noRes ? 0 : oak.m_19564_()+1.;
        double effect=3*r+2*b;
        boolean wear=PlayerDefense.wearsArmor(s);
        Split split=Split.read(s,wear);
        double magicShare=split.magicShare(),fraction=split.armoredFraction();
        double physical=0,magic=0;
        double share=wear ? 1 : 0;
        if(magicShare<1) {
            Defense armor=fraction==0?Defense.of(0,0,epf,effect):physical(p,s,epf,effect);
            double input=raw*(1-magicShare);
            if(fraction>0 && fraction<1) {
                var parts=group(K10,List.of(new Part(input*fraction,PHYSICAL,armor),
                    new Part(input*(1-fraction),PHYSICAL,armor,true,false,false)));
                physical=parts.get(0).damage()+parts.get(1).damage();
                // The unarmored part of a split hit cannot wear equipment. Shared shields scale both parts.
                if (wear && physical>0) share=parts.get(0).damage()/physical;
            } else physical=quote(K10,new Part(input,PHYSICAL,armor,fraction==0,false,false)).damage();
        }
        if(magicShare>0) {
            Defense def=Defense.of(Compatibility.spells() ? Spells.resistance(p,s) : PlayerStats.resistance(p),0,epf,effect);
            double input=raw*magicShare;
            magic=quote(K10,new Part(input,MAGIC,def)).damage();
            double extra=Compatibility.spells() ? Spells.extra(p,s) : 0;
            if(extra!=0)magic+=extra*quote(K10,new Part(input,MAGIC,def,true,false,false)).damage();
        }
        if (!Float.isFinite((float)(physical+magic)) || !(physical+magic>0))
            throw new ArithmeticException("invalid damage");
        return route(s,physical,magic,share,magicShare);
    }
    static Incoming fallback(DamageSource s,float reduced) {
        boolean wear=PlayerDefense.wearsArmor(s);
        var split=Split.read(s,wear);
        double magic=reduced*split.magicShare();
        return route(s,reduced-magic,magic,wear?split.armoredFraction():0,split.magicShare());
    }
    private static Incoming route(DamageSource s,double physical,double magic,double share,double magicShare) {
        // Defense channel and barrier eligibility are independent. Preserve the pack's tags.
        if(magicShare>0 && magicShare<1)return new Incoming(physical,magic,0,share);
        if(Compatibility.spells() && Spells.carrier(s) || s.m_269533_(MAGIC_TAG))
            return new Incoming(0,physical+magic,0,share);
        if(s.m_269533_(PHYS))return new Incoming(physical+magic,0,0,share);
        return new Incoming(0,0,physical+magic,share);
    }
}
