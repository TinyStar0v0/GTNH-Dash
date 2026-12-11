package com.gtnhdash.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.gtnhdash.mux.HttpSniffer;

import io.netty.channel.Channel;

/**
 * Hooks the child-channel initializer Minecraft uses for every accepted connection.
 *
 * The pipeline it builds is: timeout, legacy_query, splitter, decoder, prepender, encoder,
 * packet_handler - so adding our handler at the head sees the very first bytes.
 * {@code require = 0}: if a future MC/Forge changes the initializer, the mod must not crash.
 */
@Mixin(targets = "net.minecraft.network.NetworkSystem$1")
public abstract class NetworkSystemInitializerMixin {

    @Inject(method = "initChannel", at = @At("HEAD"), require = 0)
    private void gtnhdash$installSniffer(Channel channel, CallbackInfo ci) {
        HttpSniffer.install(channel);
    }
}
