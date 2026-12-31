package hexmedea.coco.mixin;

import hexmedea.coco.pack.LedgerStore;
import java.io.File;
import java.io.IOException;
import net.minecraft.Util;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.PlayerDataStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=PlayerDataStorage.class,remap=false)
abstract class LifeSaveMixin {
    @Inject(method="m_78433_",at=@At("HEAD"),cancellable=true)
    private void coco$completeFirst(Player p, CallbackInfo ci) {
        if (LedgerStore.inFlight(p)) ci.cancel();
    }

    @Redirect(method="m_78433_",require=1,allow=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/Util;m_137462_(Ljava/io/File;Ljava/io/File;Ljava/io/File;)V"))
    private void coco$replace(File current,File staged,File previous,Player p) throws IOException {
        if (LedgerStore.tracked(p)) LedgerStore.replace(p,current.toPath(),staged.toPath(),previous.toPath());
        else Util.m_137462_(current,staged,previous);
    }
}
