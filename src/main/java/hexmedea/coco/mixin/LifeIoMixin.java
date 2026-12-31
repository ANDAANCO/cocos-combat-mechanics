package hexmedea.coco.mixin;

import net.minecraft.server.players.PlayerList;
import net.minecraft.world.level.storage.PlayerDataStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value=PlayerList.class,remap=false)
public interface LifeIoMixin {
    @Accessor("f_11204_") PlayerDataStorage coco$storage();
}
