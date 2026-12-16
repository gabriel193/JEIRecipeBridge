package com.mrbysco.jeicompat;

import net.minecraft.resources.Identifier;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Recipes hidden from the client (config key {@code hidden-recipes}). Only what is sent to
 * JEI changes; the server's RecipeManager is untouched.
 * <p>
 * Each entry is {@code namespace:path}, or {@code namespace:prefix*} to match every path that
 * starts with the prefix.
 */
public final class RecipeFilter {
	private static volatile List<String> exact = List.of();
	private static volatile List<String> prefixes = List.of();

	private RecipeFilter() {
	}

	public static void load(List<String> patterns) {
		List<String> newExact = new ArrayList<>();
		List<String> newPrefixes = new ArrayList<>();
		for (String raw : patterns) {
			if (raw == null) {
				continue;
			}
			String pattern = raw.trim().toLowerCase(Locale.ROOT);
			if (pattern.isEmpty()) {
				continue;
			}
			if (!pattern.contains(":")) {
				pattern = "minecraft:" + pattern;
			}
			if (pattern.endsWith("*")) {
				newPrefixes.add(pattern.substring(0, pattern.length() - 1));
			} else {
				newExact.add(pattern);
			}
		}
		exact = List.copyOf(newExact);
		prefixes = List.copyOf(newPrefixes);
	}

	public static int size() {
		return exact.size() + prefixes.size();
	}

	public static boolean isHidden(RecipeHolder<?> holder) {
		return isHidden(holder.id().identifier());
	}

	public static boolean isHidden(Identifier id) {
		if (exact.isEmpty() && prefixes.isEmpty()) {
			return false;
		}
		String key = id.toString();
		if (exact.contains(key)) {
			return true;
		}
		for (String prefix : prefixes) {
			if (key.startsWith(prefix)) {
				return true;
			}
		}
		return false;
	}
}
