package hexmedea.coco.forge;

import java.io.IOException;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;
import net.minecraftforge.fml.loading.LoadingModList;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;

/** Inspect only known hook points before transformation. No loading of optional game classes.
 * The class trees and failed lookups are discarded after startup. */
record Bridges(boolean hostArmor, boolean armor, boolean coffer, boolean tempo, boolean payment, boolean strain, boolean spells, boolean codex,
               boolean school, boolean afflictions, boolean mixed, boolean oak, boolean charms, boolean mana, boolean meals,
               boolean companionArmor, boolean playerArmor, boolean swiftArmor) {
    private static final String AG="aghanim_accessories", IR="irons_spellbooks", TO="traveloptics", AC="apprenticecodex";
    private static final String A="hexmedea/aghanim/", C=A+"combat/", E=A+"equipment/",
        I="io/redspace/ironsspellbooks/", T="com/gametechbc/traveloptics/";
    private static final String L="Lnet/minecraft/world/entity/LivingEntity;", P="Lnet/minecraft/world/entity/player/Player;",
        S="Lnet/minecraft/server/level/ServerPlayer;", D="Lnet/minecraft/world/damagesource/DamageSource;",
        EV="Lnet/minecraftforge/event/entity/living/Living", H="("+EV+"HurtEvent;)V", V="("+EV+"DamageEvent;)V",
        SCHOOL="L"+I+"api/spells/SchoolType;", DATA="L"+I+"api/magic/MagicData;",
        RESIST="("+L+SCHOOL+")F", SYNC=I+"capabilities/magic/SyncedSpellData", KEY="Lnet/minecraft/resources/ResourceKey;",
        RO="Lnet/minecraftforge/registries/RegistryObject;";

    static Bridges inspect(boolean active,boolean advanced,boolean stats) {
        var p=new Probe();
        boolean host=p.has(AG), iron=p.has(IR);
        boolean armor=host && p.test("armor",p::armor);
        boolean extras=active && iron && p.extras();
        boolean spells=extras && p.test("spells",p::spells);
        boolean payment=advanced && host && extras && p.test("payment",p::payment);
        return new Bridges(host,armor,host && p.test("coffer",p::coffer),
            p.has("rennaicha_megas_arms") && p.test("tempo",p::tempo),payment,
            payment && p.has(TO) && p.test("strain",p::strain),spells,
            spells && p.has(AC) && p.test("codex",p::codex),
            spells && p.test("school",()->p.field(IR,I+"api/spells/SchoolType","resistanceAttribute","Ljava/util/function/Supplier;")),
            spells && host && p.test("afflictions",()->p.method(AG,C+"AttackAfflictions","vulnerable","("+L+")Z")!=null),
            spells && p.has("lagoon_horrors") && p.test("mixed",p::mixed),
            active && iron && p.test("oak",p::oak),
            active && p.has("dcs_climate") && p.test("charms",p::charms),
            stats && iron && p.test("mana",p::mana),
            p.has("touhou_little_maid") && p.has("solcarrot") && p.test("meals",p::meals),
            active && host && p.test("companionArmor",()->{
                String equip=E+"EquipmentAttributes", map="Ljava/util/Map;";
                p.method(AG,equip,"applyCarrier","("+L+map+map+")V");
                p.method(AG,equip,"applyCompanion","("+L+map+")V");
                return p.field(AG,A+"catalog/ItemDefinition$Stat","ARMOR","L"+A+"catalog/ItemDefinition$Stat;");
            }),
            host && p.test("playerArmor",()->{
                p.method(AG,E+"EquipmentRuntime","applyAttributes","("+S+"Ljava/util/Map;)V");
                return p.field(AG,A+"catalog/ItemDefinition$Stat","ARMOR","L"+A+"catalog/ItemDefinition$Stat;");
            }),
            host && stats && p.test("swiftArmor",()->{
                p.method(AG,E+"FourPoints","update","("+S+"L"+E+"EquipmentRuntime$Loadout;Z)V");
                return p.field(AG,E+"FourPoints","SWIFT","I");
            }));
    }

    private static final class Probe {
        final Map<String,ClassNode> classes=new HashMap<>();
        boolean has(String id) { return LoadingModList.get().getModFileById(id)!=null; }
        boolean extras() {
            try {
                Class.forName("com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod",false,Bridges.class.getClassLoader());
                return true;
            } catch (ClassNotFoundException | LinkageError absent) {
                System.out.println("COCO_BRIDGE no WrapMethod, keeping native spell dispatch and payments");
                return false;
            }
        }
        boolean test(String name,BooleanSupplier check) {
            try {
                if (check.getAsBoolean()) return true;
                System.out.println("COCO_BRIDGE "+name+" native (changed hook)");
            } catch (RuntimeException | LinkageError missing) {
                System.out.println("COCO_BRIDGE "+name+" native ("+missing+")");
            }
            return false;
        }
        ClassNode type(String id,String name) {
            return classes.computeIfAbsent(name,key->{
                var path=LoadingModList.get().getModFileById(id).getFile().findResource(key+".class");
                try (var input=Files.newInputStream(path)) {
                    var node=new ClassNode();
                    new ClassReader(input).accept(node,ClassReader.SKIP_FRAMES);
                    return node;
                } catch (IOException ex) { throw new IllegalArgumentException("missing "+key); }
            });
        }
        boolean field(String id,String type,String name,String desc) {
            if (type(id,type).fields.stream().noneMatch(f->f.name.equals(name) && f.desc.equals(desc)))
                throw new IllegalArgumentException(type+"."+name);
            return true;
        }
        MethodNode method(String id,String type,String name,String desc) {
            return type(id,type).methods.stream().filter(m->m.name.equals(name) && m.desc.equals(desc))
                .findFirst().orElseThrow(()->new IllegalArgumentException(type+"."+name+desc));
        }
        int calls(MethodNode method,String owner,String name,String desc) {
            int n=0;
            for (var ins:method.instructions)
                if (ins instanceof MethodInsnNode m && m.owner.equals(owner) && m.name.equals(name) && m.desc.equals(desc)) n++;
            return n;
        }
        boolean armor() {
            String n=C+"NegativeArmor", r=C+"CombatRuntime";
            field(AG,n,"SHRED","Ljava/util/UUID;");
            field(AG,n,"GLOBAL","Lnet/minecraftforge/common/ForgeConfigSpec$BooleanValue;");
            for (var key:new String[]{"PHYSICAL","PURE"}) field(AG,n,key,"Lnet/minecraft/tags/TagKey;");
            method(AG,n,"beforeArmor",H);
            method(AG,n,"damage",V);
            method(AG,r,"current","()L"+r+";");
            method(AG,r,"targetShred","("+L+")D");
            method(AG,r,"effectiveArmor","("+L+D+"F)F");
            method(AG,C+"ProcDamage","magic","("+D+")Z");
            return true;
        }
        boolean tempo() {
            var m=method("rennaicha_megas_arms","rennaicha/arms/MeleeTempo","cooldown","("+P+"F)F");
            String attributes="net/minecraft/world/entity/ai/attributes/";
            return (m.access & Opcodes.ACC_STATIC)!=0
                && calls(m,attributes+"Attribute","m_6740_","(D)D")==1
                && calls(m,attributes+"AttributeInstance","m_22135_","()D")==1;
        }
        boolean coffer() {
            String dlc=C+"Dlc1Combat";
            return (method(AG,dlc,"refreshCofferSpeedCap","("+S+")V").access & Opcodes.ACC_STATIC)!=0
                && type(AG,dlc).fields.stream().anyMatch(f->f.name.equals("COFFER_CAP_MODIFIER")
                    && f.desc.equals("Ljava/util/UUID;") && (f.access & Opcodes.ACC_STATIC)!=0);
        }
        boolean oak() {
            var type=I+"effect/OakskinEffect";
            method(IR,type,"getReductionAmount","(I"+L+")F");
            int stores=0;
            for (var ins:method(IR,type,"reduceDamage",H).instructions)
                if (ins instanceof VarInsnNode v && v.getOpcode()==Opcodes.FSTORE && v.var==4) stores++;
            return stores==1;
        }
        boolean charms() {
            var hit=method("dcs_climate","defeatedcrow/hac/core/event/CharmTriggerEvent","onHurt",H);
            int count=0;
            for (var ins:hit.instructions) if (ins instanceof LdcInsnNode c && Float.valueOf(.5f).equals(c.cst)) {
                var next=ins.getNext();
                while (next!=null && next.getOpcode()<0) next=next.getNext();
                if (next==null || next.getOpcode()!=(count++<2 ? Opcodes.FMUL : Opcodes.FCMPG)) return false;
            }
            return count==4;
        }
        boolean spells() {
            var api=I+"damage/DamageSources";
            method(IR,api,"getResist",RESIST);
            field(IR,I+"api/registry/AttributeRegistry","SPELL_RESIST",RO);
            for (var key:new String[]{"FIRE","LIGHTNING"}) field(IR,I+"api/registry/SchoolRegistry",key,RO);
            method(IR,I+"damage/SpellDamageSource","spell","()L"+I+"api/spells/AbstractSpell;");
            method(IR,I+"api/spells/AbstractSpell","getSchoolType","()"+SCHOOL);
            var apply=method(IR,api,"applyDamage","(Lnet/minecraft/world/entity/Entity;F"+D+")Z");
            var post=method(IR,api,"postHitEffects",H);
            return calls(apply,api,"getResist",RESIST)==1
                && calls(apply,"net/minecraft/world/entity/LivingEntity","m_6469_","("+D+"F)Z")==1
                && calls(post,"net/minecraftforge/event/entity/living/LivingHurtEvent","getAmount","()F")>=1;
        }
        boolean codex() {
            String tools="jp/aquafactory/apprenticecodex/utility/CombatTools";
            String hit="(Lnet/minecraft/world/entity/Entity;"+D+"F)Z";
            if ((method(AC,tools,"hurtCombatTarget",hit).access & Opcodes.ACC_STATIC)==0) return false;
            int sites=0;
            for (var m:type(AC,tools).methods) {
                if (!m.name.equals("applyDamageInternal")) continue;
                boolean dispatch=calls(m,tools,"hurtCombatTarget",hit)>0;
                if (dispatch!=(calls(m,tools,"getResistAttribute",RESIST)>0)) return false;
                for (var ins:m.instructions) if (ins instanceof MethodInsnNode call && call.owner.equals(tools)
                        && call.name.equals("getResistAttribute") && call.desc.equals(RESIST)) {
                    // The spell and non-spell paths share this multiplier. Capture the current source argument.
                    var next=call.getNext();
                    while (next!=null && next.getOpcode()<0) next=next.getNext();
                    if ((m.access & Opcodes.ACC_STATIC)==0 || call.getOpcode()!=Opcodes.INVOKESTATIC
                            || next==null || next.getOpcode()!=Opcodes.FMUL
                            || java.util.Arrays.stream(org.objectweb.asm.Type.getArgumentTypes(m.desc))
                                .filter(t->D.equals(t.getDescriptor())).count()!=1) return false;
                    sites++;
                }
            }
            return sites==1;
        }
        boolean mixed() {
            var m=method("lagoon_horrors","hexmedea/lagoon/AbyssDemon","releaseStrike","(Lnet/minecraft/server/level/ServerLevel;)V");
            if (calls(m,"net/minecraft/world/damagesource/CombatRules","m_19272_","(FFF)F")!=1) return false;
            // Production jars may omit local variable tables. Verify the receiver actually used for armor.
            for (var ins:m.instructions) if (ins instanceof MethodInsnNode call
                    && call.owner.equals("net/minecraft/world/entity/LivingEntity") && call.name.equals("m_21230_")) {
                var prev=call.getPrevious();
                while (prev!=null && prev.getOpcode()<0) prev=prev.getPrevious();
                if (prev instanceof VarInsnNode v && v.getOpcode()==Opcodes.ALOAD && v.var==4) return true;
            }
            return false;
        }
        void magicData() {
            method(IR,I+"api/magic/MagicData","getPlayerMagicData","("+L+")"+DATA);
        }
        boolean mana() {
            magicData();
            method(IR,I+"api/magic/MagicData","getMana","()F");
            method(IR,I+"api/magic/MagicData","setMana","(F)V");
            method(IR,I+"network/SyncManaPacket","<init>","("+DATA+")V");
            method(IR,I+"setup/PacketDistributor","sendToPlayer","("+S+"Ljava/lang/Object;)V");
            field(IR,I+"api/registry/AttributeRegistry","MAX_MANA",RO);
            return true;
        }
        boolean collection(MethodNode tick) {
            return calls(tick,"net/minecraft/server/level/ServerPlayer","m_6469_","("+D+"F)Z")==1;
        }
        boolean payment() {
            String wards=E+"AccessoryBarriers", eq=E+"EquipmentRuntime", promise=C+"Dlc1Combat", tick="("+S+")V";
            method(AG,A+"AghanimAccessories","equipmentInstance","()L"+eq+";");
            method(AG,eq,"barriers","()L"+wards+";");
            method(AG,eq,"settleDamage",V);
            method(AG,wards,"current","("+L+")Ljava/util/LinkedHashMap;");
            method(AG,wards,"absorb",V);
            method(AG,wards,"absorb","("+L+"Ljava/util/Map;L"+wards+"$Kind;DD"+D+")D");
            for (var kind:new String[]{"PHYSICAL","MAGIC","ALL"}) field(AG,wards+"$Kind",kind,"L"+wards+"$Kind;");
            for (var desc:new String[]{"()F","(F)V"}) method(AG,A+"mixin/ProcHurtWindow","aghanim$lastHurt",desc);
            field(AG,promise,"PROMISES","Ljava/util/Map;");
            field(AG,promise,"FALSE_PROMISE_DAMAGE",KEY);
            field(AG,C+"DamageDebt","TYPE",KEY);
            for (var key:new String[]{"storedDamage","storedHeal"}) field(AG,promise+"$PromiseLedger",key,"D");
            method(AG,C+"Countermagic","fallback","("+L+D+"FF)F");
            method(AG,C+"DamageDebt","defer","("+P+D+"FF)F");
            method(AG,promise,"deferFalsePromiseHeal","("+L+"F)Z");
            var debt=method(AG,promise,"suspendFalsePromiseDamage","("+P+D+"FF)F");
            var settle=method(AG,promise,"settleFalsePromise",tick);
            int pos=0,neg=0;
            for (var ins:settle.instructions) if (ins instanceof LdcInsnNode c && c.cst instanceof Double d) {
                if (d==.01) pos++;
                if (d==-.01) neg++;
            }
            magicData();
            method(IR,I+"api/magic/MagicData","getSyncedData","()L"+SYNC+";");
            method(IR,SYNC,"getHeartstopAccumulatedDamage","()F");
            method(IR,SYNC,"setHeartstopAccumulatedDamage","(F)V");
            method(IR,SYNC,"addHeartstopDamage","(F)V");
            field(IR,I+"registries/MobEffectRegistry","HEARTSTOP",RO);
            method(IR,I+"damage/DamageSources","get","(Lnet/minecraft/world/level/Level;"+KEY+")"+D);
            field(IR,I+"damage/ISSDamageTypes","HEARTSTOP",KEY);
            method(IR,I+"effect/HeartstopEffect","onEffectRemoved","("+L+"I)V");
            var event=method(IR,I+"player/ServerPlayerEvents","onBeforeDamageTaken",V);
            return pos==1 && neg==1 && collection(settle) && collection(method(AG,C+"DamageDebt","tick",tick))
                && calls(debt,"java/lang/Math","max","(FF)F")==1
                && calls(settle,promise,"clearInvulnerability","("+L+")V")==1
                && calls(event,"net/minecraft/world/entity/LivingEntity","m_21023_","(Lnet/minecraft/world/effect/MobEffect;)Z")==1;
        }
        boolean strain() {
            String h=T+"effects/lingering_strain/LingeringStrainHandler", api=T+"api/utils/TOCapabilityHelper";
            field(TO,T+"util/TravelopticsDamageTypes","LINGERING_STRAIN",KEY);
            field(TO,T+"init/TravelopticsEffects","LINGERING_STRAIN",RO);
            method(TO,api,"addLingeringStrain","("+S+"F)V");
            method(TO,api,"getLingeringStrainDamage","("+P+")F");
            method(TO,api,"hasLingeringStrain","("+P+")Z");
            method(TO,api,"clearLingeringStrain","("+S+")V");
            method(TO,h,"onLivingDamage",V);
            method(TO,h,"onLivingDeath","("+EV+"DeathEvent;)V");
            return collection(method(TO,h,"tickPendingStrain","("+S+")V"));
        }
        boolean meals() {
            String sol="com/cazsius/solcarrot/SOLCarrotConfig", maid="com/github/tartaricacid/touhoulittlemaid/";
            method("solcarrot",sol,"getMilestones","()Ljava/util/List;");
            method("solcarrot",sol,"getHeartsPerMilestone","()I");
            method("solcarrot",sol,"shouldCount","(Lnet/minecraft/world/item/Item;)Z");
            method("solcarrot",sol,"shouldResetOnDeath","()Z");
            var m=maid+"entity/passive/EntityMaid";
            String id="touhou_little_maid", use=maid+"api/event/InteractMaidEvent", film=maid+"api/event/MaidAndItemTransformEvent";
            type(id,maid+"item/ItemFilm");
            for (var event:new String[]{use,film}) method(id,event,"getMaid","()L"+m+";");
            method(id,use,"getPlayer","()"+P);
            method(id,use,"getStack","()Lnet/minecraft/world/item/ItemStack;");
            method(id,use,"getWorld","()Lnet/minecraft/world/level/Level;");
            method(id,film,"getItem","()Lnet/minecraft/world/item/ItemStack;");
            method(id,film,"getData","()Lnet/minecraft/nbt/CompoundTag;");
            method("touhou_little_maid",m,"m_7378_","(Lnet/minecraft/nbt/CompoundTag;)V");
            method("touhou_little_maid",m,"m_5584_","(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/ItemStack;");
            return true;
        }
    }
}
