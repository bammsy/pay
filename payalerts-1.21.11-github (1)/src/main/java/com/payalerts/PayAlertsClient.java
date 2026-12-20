package com.payalerts;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public class PayAlertsClient implements ClientModInitializer {
	public static final String MOD_ID = "payalerts";
	private static String lastRaw = "";
	private static long lastTime = 0;

	@Override
	public void onInitializeClient() {
		Config.load();
		PaymentParser.reload();

		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (!overlay) handle(message.getString());
		});
		ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, time) -> handle(message.getString()));

		HudElementRegistry.addLast(Identifier.of(MOD_ID, "alerts"), (ctx, tickCounter) -> AlertManager.render(ctx));

		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
			dispatcher.register(ClientCommandManager.literal("payalerts")
				.then(ClientCommandManager.literal("test")
					.then(ClientCommandManager.argument("amount", DoubleArgumentType.doubleArg(0))
						.executes(c -> {
							fire(DoubleArgumentType.getDouble(c, "amount"), null);
							return 1;
						})
						.then(ClientCommandManager.argument("name", StringArgumentType.word())
							.executes(c -> {
								fire(DoubleArgumentType.getDouble(c, "amount"), StringArgumentType.getString(c, "name"));
								return 1;
							}))))
				.then(ClientCommandManager.literal("tier")
					.then(ClientCommandManager.argument("tier", IntegerArgumentType.integer(1, 5))
						.executes(c -> {
							fire(Config.get().sampleAmount(IntegerArgumentType.getInteger(c, "tier")), null);
							return 1;
						})))
				.then(ClientCommandManager.literal("reload")
					.executes(c -> {
						Config.load();
						PaymentParser.reload();
						c.getSource().sendFeedback(Text.literal("[PayAlerts] Config neu geladen."));
						return 1;
					}))));
	}

	private static void fire(double amount, String name) {
		MinecraftClient mc = MinecraftClient.getInstance();
		String n = name;
		if (n == null) n = mc.player != null ? mc.player.getName().getString() : "TestUser";
		AlertManager.trigger(new PaymentParser.Payment(n, amount));
	}

	private static boolean serverMatches() {
		String needle = Config.get().serverAddressContains;
		if (needle == null || needle.isBlank()) return true;
		ServerInfo si = MinecraftClient.getInstance().getCurrentServerEntry();
		return si != null && si.address != null && si.address.toLowerCase().contains(needle.toLowerCase());
	}

	private static void handle(String raw) {
		if (!serverMatches()) return;
		long now = System.currentTimeMillis();
		if (raw.equals(lastRaw) && now - lastTime < 1000) return;
		PaymentParser.Payment p = PaymentParser.parse(raw);
		if (p == null) return;
		lastRaw = raw;
		lastTime = now;
		MinecraftClient.getInstance().execute(() -> AlertManager.trigger(p));
	}
}
