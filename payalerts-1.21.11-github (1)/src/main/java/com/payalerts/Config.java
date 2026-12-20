package com.payalerts;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class Config {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static Config instance = new Config();

	/** Mod ist nur auf Servern aktiv, deren Adresse das hier enthaelt. Leer = ueberall. */
	public String serverAddressContains = "shopsurvival.net";
	public String currencyLabel = "Crystals";
	/** Ab diesen Betraegen gelten die Stufen 2 bis 5. Darunter Stufe 1. */
	public double tier2Min = 10;
	public double tier3Min = 50;
	public double tier4Min = 200;
	public double tier5Min = 1000;
	public int popupMillis = 4500;
	public boolean sounds = true;
	public boolean shake = true;
	/** Regex mit benannten Gruppen (?<name>...) und (?<amount>...). Wird gegen die Chat-Nachricht ohne Farbcodes geprueft. */
	public List<String> patterns = new ArrayList<>(List.of(
		"(?i)(?<name>\\w{3,16}) (?:has )?(?:paid|sent|gave|transferred) you \\W?(?<amount>[\\d,.]+\\s*[kmbt]?)",
		"(?i)you (?:have )?(?:received|got) \\W?(?<amount>[\\d,.]+\\s*[kmbt]?)(?: crystals?)? from (?<name>\\w{3,16})"
	));
	/** Optional: Nachricht muss eines dieser Woerter enthalten (z. B. "crystal"). Leer = egal. */
	public List<String> mustContain = new ArrayList<>();

	public static Config get() {
		return instance;
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("payalerts.json");
	}

	public static void load() {
		Path p = file();
		try {
			if (Files.exists(p)) {
				try (Reader r = Files.newBufferedReader(p)) {
					Config c = GSON.fromJson(r, Config.class);
					if (c != null) instance = c;
				}
			}
			try (Writer w = Files.newBufferedWriter(p)) {
				GSON.toJson(instance, w);
			}
		} catch (Exception e) {
			System.err.println("[PayAlerts] Config konnte nicht geladen werden: " + e);
		}
	}

	public int tierFor(double amount) {
		if (amount >= tier5Min) return 5;
		if (amount >= tier4Min) return 4;
		if (amount >= tier3Min) return 3;
		if (amount >= tier2Min) return 2;
		return 1;
	}

	public double sampleAmount(int tier) {
		return switch (tier) {
			case 5 -> tier5Min;
			case 4 -> tier4Min;
			case 3 -> tier3Min;
			case 2 -> tier2Min;
			default -> Math.max(1, tier2Min / 2);
		};
	}
}
