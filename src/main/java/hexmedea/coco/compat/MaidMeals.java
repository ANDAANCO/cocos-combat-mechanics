package hexmedea.coco.compat;

import com.github.tartaricacid.touhoulittlemaid.api.event.InteractMaidEvent;
import com.github.tartaricacid.touhoulittlemaid.api.event.MaidAndItemTransformEvent;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.item.ItemFilm;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.fml.javafmlmod.FMLModContainer;
import net.minecraftforge.server.ServerLifecycleHooks;

/** Optional TLM x Carrot Edition integration, independent of the player damage mode. */
public final class MaidMeals {
    private static final UUID HEALTH=UUID.fromString("6361c5ea-2ed6-49fe-9bec-180619d46c5a");
    private static final Map<EntityMaid,UUID> REVIVING=new WeakHashMap<>();

    private MaidMeals() {}

    public static void register() {
        var bus=MinecraftForge.EVENT_BUS;
        bus.addListener(EventPriority.LOWEST,MaidMeals::offer);
        bus.addListener(MaidMeals::finished);
        bus.addListener(MaidMeals::restoreFilm);
        bus.addListener(EventPriority.LOWEST,MaidMeals::joined);
        bus.addListener((ServerStoppedEvent e)->REVIVING.clear());
        // Forge sends config events to the owning mod's bus.
        ModList.get().getModContainerById("solcarrot").ifPresent(mod -> {
            if (mod instanceof FMLModContainer fml) fml.getEventBus().addListener(MaidMeals::reload);
        });
    }

    private static void reload(ModConfigEvent.Reloading event) {
        if (event.getConfig().getType()!=ModConfig.Type.SERVER) return;
        var server=ServerLifecycleHooks.getCurrentServer();
        if (server!=null) server.execute(()-> {
            var store=MaidFoodStore.get(server);
            store.reload();
            for (var level:server.m_129785_()) for (UUID id:store.ids())
                if (level.m_8791_(id) instanceof EntityMaid maid) apply(maid,store,store.count(id),true);
        });
    }

    // A film creates a new entity without loading the old UUID. Transfer only on successful admission.
    private static void restoreFilm(MaidAndItemTransformEvent.ToMaid event) {
        if (event.getItem().m_41720_() instanceof ItemFilm && !event.getMaid().m_9236_().f_46443_
                && event.getData().m_128403_("UUID"))
            REVIVING.put(event.getMaid(),event.getData().m_128342_("UUID"));
    }

    private static void joined(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof EntityMaid maid) || event.getLevel().f_46443_) return;
        UUID oldId=REVIVING.remove(maid);
        if (oldId!=null) MaidFoodStore.get(maid.m_20194_()).revive(oldId,maid.m_20148_());
        restore(maid,true);
    }

    // Restore the transient modifier before vanilla clamps the saved Health to its maximum.
    public static void restore(EntityMaid maid,boolean scale) {
        var server=maid.m_20194_();
        if (server==null || !server.m_18695_() || server.m_129783_()==null) return;
        var store=MaidFoodStore.get(server);
        apply(maid,store,store.count(maid.m_20148_()),scale);
    }

    /** Number of qualifying foods eaten by this maid. Server thread only. */
    public static int count(EntityMaid maid) {
        return MaidFoodStore.get(maid.m_20194_()).count(maid.m_20148_());
    }

    // Some modded foods finish use without calling LivingEntity.eat. Both paths use the same bit.
    private static void finished(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof EntityMaid maid) || maid.m_9236_().f_46443_) return;
        var original=event.getItem();
        var result=event.getResultStack();
        // Some single-use foods (e.g. jelly beans) shrink the stack only for Player consumers.
        if (original.m_41614_() && result.m_41776_()==0 && result.m_150930_(original.m_41720_())
                && result.m_41613_()==original.m_41613_()) result.m_41774_(1);
        eaten(maid,original.m_41720_());
    }

    public static void eaten(EntityMaid maid,Item item) {
        if (!item.m_41472_() || maid.m_9236_().f_46443_) return;
        var store=MaidFoodStore.get(maid.m_20194_());
        UUID id=maid.m_20148_();
        if (!store.add(id,item)) return;
        int n=store.count(id);
        int stage=apply(maid,store,n,true);
        if (maid.m_269323_() instanceof ServerPlayer owner) {
            var name=maid.m_7755_();
            int hp=stage*store.hpPerStep;
            owner.m_5661_(stage==store.milestones.length
                ? Component.m_237110_("coco_combat.meal.full",name,n,hp)
                : Component.m_237110_("coco_combat.meal.new",name,n,store.milestones[stage],hp),true);
        }
    }

    private static int apply(EntityMaid maid,MaidFoodStore store,int n,boolean scale) {
        int stage=0;
        while (stage<store.milestones.length && store.milestones[stage]<=n) stage++;
        var health=maid.m_21051_(Attributes.f_22276_);
        var old=health.m_22111_(HEALTH);
        double bonus=(double)stage*store.hpPerStep;
        if ((old==null ? 0 : old.m_22218_())==bonus) return stage;
        float previous=maid.m_21233_(), current=maid.m_21223_();
        if (old!=null) health.m_22120_(HEALTH);
        if (bonus>0) health.m_22118_(new AttributeModifier(HEALTH,"coco_combat.maid_food",bonus,
            AttributeModifier.Operation.ADDITION));
        if (scale && previous>0 && current>0) maid.m_21153_(current*maid.m_21233_()/previous);
        return stage;
    }

    private static void offer(InteractMaidEvent event) {
        var owner=event.getPlayer();
        var stack=event.getStack();
        // TLM dispatches this only for the owner's main hand. Native actions (e.g. golden apples) run first.
        if (!owner.m_20163_() || !stack.m_41614_()) return;
        event.setCanceled(true);
        if (event.getWorld().f_46443_) return;
        EntityMaid maid=event.getMaid();
        Item item=stack.m_41720_();
        var store=MaidFoodStore.get(maid.m_20194_());
        if (!store.allowed(item)) {
            owner.m_5661_(Component.m_237115_("coco_combat.meal.excluded"),true);
            return;
        }
        if (store.has(maid.m_20148_(),item)) {
            owner.m_5661_(Component.m_237110_("coco_combat.meal.repeat",maid.m_7755_()),true);
            return;
        }
        // A single serving lets the item itself return a bowl/bottle, without TLM also returning one.
        var result=stack.m_255036_(1).m_41671_(event.getWorld(),maid);
        if (!owner.m_7500_()) {
            stack.m_41774_(1);
            // Multi-serving foods return the same item with one less use. A single-use food costs one.
            if (!result.m_41619_() && (!result.m_150930_(item) || result.m_41776_()>0)) {
                if (stack.m_41619_()) owner.m_21008_(net.minecraft.world.InteractionHand.MAIN_HAND,result);
                else owner.m_150109_().m_150079_(result);
            }
        }
        eaten(maid,item);
    }
}
