package com.payalerts;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PaymentParser {
	public record Payment(String name, double amount) {}

	private static List<Pattern> compiled = new ArrayList<>();

	public static void reload() {
		List<Pattern> list = new ArrayList<>();
		for (String s : Config.get().patterns) {
			try {
				list.add(Pattern.compile(s));
			} catch (Exception e) {
				System.err.println("[PayAlerts] Ungueltiges Regex: " + s);
			}
		}
		compiled = list;
	}

	public static Payment parse(String raw) {
		if (raw == null || raw.isEmpty()) return null;
		List<String> must = Config.get().mustContain;
		if (must != null && !must.isEmpty()) {
			String low = raw.toLowerCase();
			boolean ok = false;
			for (String m : must) if (low.contains(m.toLowerCase())) ok = true;
			if (!ok) return null;
		}
		for (Pattern p : compiled) {
			Matcher m = p.matcher(raw);
			if (!m.find()) continue;
			String amt = group(m, "amount");
			if (amt == null) continue;
			double v = parseAmount(amt);
			if (v <= 0) continue;
			String name = group(m, "name");
			return new Payment(name == null ? "???" : name, v);
		}
		return null;
	}

	private static String group(Matcher m, String g) {
		try {
			return m.group(g);
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	public static double parseAmount(String s) {
		s = s.trim().toLowerCase().replace(",", "").replace(" ", "");
		double mult = 1;
		if (!s.isEmpty()) {
			char c = s.charAt(s.length() - 1);
			if (c == 'k') mult = 1e3;
			else if (c == 'm') mult = 1e6;
			else if (c == 'b') mult = 1e9;
			else if (c == 't') mult = 1e12;
			if (mult != 1) s = s.substring(0, s.length() - 1);
		}
		try {
			return Double.parseDouble(s) * mult;
		} catch (NumberFormatException e) {
			return -1;
		}
	}

	public static String format(double v) {
		if (v >= 1e9) return String.format("%.2fB", v / 1e9);
		if (v >= 1e6) return String.format("%.2fM", v / 1e6);
		if (v == Math.floor(v)) return String.format("%,d", (long) v);
		return String.format("%,.2f", v);
	}
}
