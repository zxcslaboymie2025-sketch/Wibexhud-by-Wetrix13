package pw.wibexhud.mixin;

import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pw.wibexhud.TabMarks;

@Mixin(PlayerListHud.class)
public class PlayerListHudMixin {
    @Inject(method = "getPlayerName", at = @At("RETURN"), cancellable = true)
    private void wibexhud$mark(PlayerListEntry entry, CallbackInfoReturnable<Text> cir) {
        cir.setReturnValue(TabMarks.mark(entry.getProfile().name(), cir.getReturnValue()));
    }
}
