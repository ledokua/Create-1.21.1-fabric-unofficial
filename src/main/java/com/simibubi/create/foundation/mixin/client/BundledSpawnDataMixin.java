package com.simibubi.create.foundation.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.foundation.entity.ComplexSpawnPayload;

import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.PacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;

/**
 * Applies Create's extra spawn data together with the add-entity packet it is bundled with, as NeoForge does. Fabric's
 * payload handler would queue it behind packets that already wait for the client thread; those then found e.g. a
 * contraption entity without its contraption.
 */
@Mixin(ClientPacketListener.class)
public class BundledSpawnDataMixin {
	@WrapOperation(method = "handleBundlePacket", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/Packet;handle(Lnet/minecraft/network/PacketListener;)V"))
	private void create$applySpawnDataInBundle(Packet<?> packet, PacketListener listener, Operation<Void> original) {
		if (packet instanceof ClientboundCustomPayloadPacket custom && custom.payload() instanceof ComplexSpawnPayload spawnData)
			spawnData.handleInBundle();
		else
			original.call(packet, listener);
	}
}
