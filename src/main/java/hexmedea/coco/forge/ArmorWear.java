package hexmedea.coco.forge;

import hexmedea.coco.Wear;
import hexmedea.coco.mixin.WearRefreshMixin;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;

/** The physical stack carries its own fractional debt through inventory, swaps and saves. */
public final class ArmorWear {
    private ArmorWear() {}
    private static final String KEY="coco_combat_wear_v1";
    private static final String USED="coco_combat_guard_used_v1";
    private static final EquipmentSlot[] SLOTS={EquipmentSlot.FEET,EquipmentSlot.LEGS,EquipmentSlot.CHEST,EquipmentSlot.HEAD};
    private static final double RATE=readRate();
    private static final ThreadLocal<Charge> ACTIVE=new ThreadLocal<>();

    // The damage event may have unequipped the original stack. Keep its identity
    // through Forge's item hook and Unbreaking roll, including nested hits.
    private record Charge(Player player,ItemStack stack,EquipmentSlot slot) implements java.util.function.Consumer<Player> {
        void apply(int points) {
            var parent=ACTIVE.get();
            ACTIVE.set(this);
            try {
                stack.m_41622_(points,player,this);
            } finally {
                if (parent==null) ACTIVE.remove(); else ACTIVE.set(parent);
            }
        }
        @Override public void accept(Player owner) {
            if (owner.m_6844_(slot)==stack) owner.m_21166_(slot);
        }
    }

    public static double rate() { return RATE; }
    public static int remainingGuards(ItemStack stack) { return Wear.CHANCES - used(stack); }

    private static double readRate() {
        String value=System.getProperty("coco.wear");
        if (value==null) return Wear.DEFAULT_RATE;
        try {
            double rate=Double.parseDouble(value);
            if (Double.isFinite(rate) && rate>=0) return rate;
        } catch (NumberFormatException ignored) {}
        System.err.println("COCO_WEAR invalid rate, using "+Wear.DEFAULT_RATE);
        return Wear.DEFAULT_RATE;
    }

    private static int used(ItemStack stack) {
        var tag=stack.m_41783_();
        return tag==null ? 0 : Math.max(0,Math.min(Wear.CHANCES,tag.m_128451_(USED)));
    }

    private static boolean eligible(ServerPlayer player,ItemStack stack) {
        var current=ACTIVE.get();
        if (current!=null && current.player==player && current.stack==stack) return true;
        for (var slot:SLOTS) if (player.m_6844_(slot)==stack) return true;
        return false;
    }

    public static int protect(ItemStack stack,int points,ServerPlayer player) {
        if (points<=0 || player==null || !(stack.m_41720_() instanceof ArmorItem)
                || !Compatibility.GUARD)
            return points;
        int remaining=stack.m_41776_()-stack.m_41773_();
        if (remaining<1 || points<remaining-1 || !eligible(player,stack)) return points;
        int before=used(stack);
        var result=Wear.guard(remaining,points,before);
        boolean saved=result.used()!=before;
        if (saved) stack.m_41784_().m_128405_(USED,result.used());
        if (result.warn()) {
            int count=Wear.CHANCES-result.used();
            String key=saved
                ? (count>0 ? "coco_combat.guard.saved.rem" : "coco_combat.guard.saved.last")
                : (count>0 ? "coco_combat.guard.low.rem" : "coco_combat.guard.low.last");
            var msg=count>0
                ? Component.m_237110_(key,stack.m_41786_(),count)
                : Component.m_237110_(key,stack.m_41786_());
            player.m_213846_(msg.m_130940_(count==0 ? ChatFormatting.RED : ChatFormatting.GOLD));
        }
        return result.charged();
    }

    public static void repaired(ItemStack stack) {
        var tag=stack.m_41783_();
        if (tag!=null && tag.m_128441_(USED) && stack.m_41773_()==0) stack.m_41749_(USED);
    }

    public static ItemStack[] snapshot(Player player) {
        ItemStack[] stacks=new ItemStack[SLOTS.length];
        for (int i=0;i<SLOTS.length;i++) stacks[i]=player.m_6844_(SLOTS[i]);
        return stacks;
    }

    public static void charge(Player player,DamageSource source,ItemStack[] stacks,double exposed) {
        if (stacks==null || !(exposed>0) || !Double.isFinite(exposed) || RATE==0
                || player.m_150110_().f_35937_ || !PlayerDefense.wearsArmor(source)) return;
        boolean broken=false;
        boolean fire=source.m_269533_(DamageTypeTags.f_268745_);
        for (int i=0;i<SLOTS.length;i++) {
            ItemStack stack=stacks[i];
            if (!(stack.m_41720_() instanceof ArmorItem item) || !stack.m_41763_() || (fire && item.m_41475_())) continue;
            var tag=stack.m_41783_();
            double carry=tag==null ? 0 : tag.m_128459_(KEY);
            if (!(carry>=0 && carry<1)) carry=0;
            var debit=Wear.quote(exposed,carry,RATE);
            // Store before calling out to an item. Nested hits observe the new balance.
            if (debit.carry()>0) stack.m_41784_().m_128347_(KEY,debit.carry());
            else if (tag!=null && tag.m_128441_(KEY)) stack.m_41749_(KEY);
            if (debit.points()>0) {
                var charge=new Charge(player,stack,SLOTS[i]);
                // Preserve Forge damageItem, Unbreaking, break notification and the item's native maximum.
                int left=debit.points(), start=used(stack);
                while (left>0 && stack.m_41763_()) {
                    int chunk=Math.min(left,Math.max(4096,stack.m_41776_()-stack.m_41773_()));
                    chunk=Math.min(chunk,Integer.MAX_VALUE-stack.m_41773_());
                    if (chunk<=0) break;
                    charge.apply(chunk);
                    if (used(stack)!=start) break; // One rescue consumes all overflow from this hit.
                    left-=chunk;
                }
                broken|=stack.m_41619_();
            }
        }
        if (broken) ((WearRefreshMixin)(Object)player).coco$refreshWornItems();
    }
}
