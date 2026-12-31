package hexmedea.coco.compat;

import com.cazsius.solcarrot.SOLCarrotConfig;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.registries.ForgeRegistries;

/** One append-only item dictionary per save. Only UUID -> bits grows with the number of maids. */
final class MaidFoodStore extends SavedData {
    private static final String FILE="coco_combat_maid_foods";
    private final List<String> names=new ArrayList<>();
    private final Map<Item,Integer> slots=new IdentityHashMap<>();
    private final Map<UUID,BitSet> diets=new HashMap<>();
    private final BitSet eligible=new BitSet();
    private final Map<Item,Boolean> allowed=new IdentityHashMap<>();
    int[] milestones;
    int hpPerStep;

    static MaidFoodStore get(MinecraftServer server) {
        return server.m_129783_().m_8895_().m_164861_(MaidFoodStore::new,MaidFoodStore::new,FILE);
    }

    private MaidFoodStore() { reload(); }

    private MaidFoodStore(CompoundTag data) {
        ListTag foods=data.m_128437_("foods",8);
        for (int i=0;i<foods.size();i++) {
            String name=foods.m_128778_(i);
            names.add(name);
            var id=ResourceLocation.m_135820_(name);
            var item=id==null ? null : ForgeRegistries.ITEMS.getValue(id);
            // Leave holes for absent mods so reinstalling one restores the original bit positions.
            if (item!=null && id.equals(ForgeRegistries.ITEMS.getKey(item))) slots.put(item,i);
        }
        var records=data.m_128469_("maids");
        for (String key:records.m_128431_()) {
            UUID id;
            try { id=UUID.fromString(key); } catch (IllegalArgumentException malformed) { continue; }
            var bits=BitSet.valueOf(records.m_128467_(key));
            if (bits.length()>names.size()) bits.clear(names.size(),bits.length());
            if (!bits.isEmpty()) diets.put(id,bits);
        }
        reload();
    }

    @Override public CompoundTag m_7176_(CompoundTag data) {
        var foods=new ListTag();
        for (String name:names) foods.add(StringTag.m_129297_(name));
        var records=new CompoundTag();
        diets.forEach((id,bits)->records.m_128388_(id.toString(),bits.toLongArray()));
        data.m_128365_("foods",foods);
        data.m_128365_("maids",records);
        return data;
    }

    void reload() {
        milestones=SOLCarrotConfig.getMilestones().stream().mapToInt(Integer::intValue).sorted().toArray();
        hpPerStep=3*2*SOLCarrotConfig.getHeartsPerMilestone();
        allowed.clear();
        eligible.clear();
        slots.forEach((item,slot)->eligible.set(slot,allowed(item)));
    }

    boolean allowed(Item item) {
        return allowed.computeIfAbsent(item,i->i.m_41472_() && SOLCarrotConfig.shouldCount(i));
    }

    boolean has(UUID id,Item item) {
        Integer slot=slots.get(item);
        var bits=diets.get(id);
        return slot!=null && bits!=null && bits.get(slot);
    }

    // Preserve the same unfiltered history as Carrot Edition. Only eligible first tastes notify the owner.
    boolean add(UUID id,Item item) {
        Integer slot=slots.get(item);
        if (slot==null) {
            slot=names.size();
            names.add(ForgeRegistries.ITEMS.getKey(item).toString());
            slots.put(item,slot);
            eligible.set(slot,allowed(item));
        }
        BitSet bits=diets.computeIfAbsent(id,k->new BitSet());
        if (bits.get(slot)) return false;
        bits.set(slot);
        m_77762_();
        return eligible.get(slot);
    }

    int count(UUID id) {
        var bits=diets.get(id);
        if (bits==null) return 0;
        var counted=(BitSet)bits.clone();
        counted.and(eligible);
        return counted.cardinality();
    }

    Set<UUID> ids() { return diets.keySet(); }

    void revive(UUID oldId,UUID newId) {
        BitSet old=diets.remove(oldId);
        if (old==null) return;
        if (!SOLCarrotConfig.shouldResetOnDeath()) diets.put(newId,old);
        m_77762_();
    }
}
