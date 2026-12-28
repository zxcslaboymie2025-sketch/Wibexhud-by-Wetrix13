package pw.wibexhud.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pw.wibexhud.Friends;

@Mixin(MinecraftClient.class)
public class MinecraftClientMixin {
    // контур только у друга, которого и так видно: сквозь стены не подсвечиваем
    @Inject(method = "hasOutline", at = @At("RETURN"), cancellable = true)
    private void wibexhud$friend(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        var player = ((MinecraftClient) (Object) this).player;
        if (player != null && entity != player && entity instanceof PlayerEntity p
                && Friends.is(p.getGameProfile().name()) && player.canSee(p))
            cir.setReturnValue(true);
    }
}
