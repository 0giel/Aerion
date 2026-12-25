package pl.aerion.mod.hud;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * One setting of a module or feature: a switch, a choice, a slider or a colour. It can belong to a
 * named part of the settings ({@link #in}) and need another setting to mean something ({@link #when}):
 * the menu then heads the part and leaves the option out until it does.
 */
final class Option {
	final String key, def, unit;
	final String[] choices, labels;
	final int min, max, step;
	final boolean color;
	/** The part of the settings it is in ("aerion.part.<name>" is its heading), null for none. */
	final String part;
	/** The settings it depends on: it is shown when any of them holds (none: always). */
	final List<Need> needs;

	/** Another option of the same module being set to one of `values`, or (`not`) to anything else. */
	record Need(String key, Set<String> values, boolean not) {
		boolean holds(String value) {
			return values.contains(value) != not;
		}
	}

	Option(String key, String def, String[] choices, String[] labels, int min, int max, boolean color, int step, String unit) {
		this(key, def, choices, labels, min, max, color, step, unit, null, List.of());
	}

	private Option(String key, String def, String[] choices, String[] labels, int min, int max, boolean color, int step, String unit, String part, List<Need> needs) {
		this.key = key;
		this.def = def;
		this.choices = choices;
		this.labels = labels;
		this.min = min;
		this.max = max;
		this.color = color;
		this.step = step;
		this.unit = unit;
		this.part = part;
		this.needs = needs;
	}

	/** The same option in a named part of the settings. */
	Option in(String name) {
		return new Option(key, def, choices, labels, min, max, color, step, unit, name, needs);
	}

	/** Shown only with the switch `other` on; a second `when` is another way to be shown. */
	Option when(String other) {
		return when(other, "1");
	}

	/** Shown only with `other` set to one of `values`. */
	Option when(String other, String... values) {
		return needing(new Need(other, Set.of(values), false));
	}

	/** Left out with the switch `other` on. */
	Option unless(String other) {
		return unless(other, "1");
	}

	/** Left out with `other` set to one of `values`. */
	Option unless(String other, String... values) {
		return needing(new Need(other, Set.of(values), true));
	}

	private Option needing(Need need) {
		List<Need> all = new ArrayList<>(needs);
		all.add(need);
		return new Option(key, def, choices, labels, min, max, color, step, unit, part, List.copyOf(all));
	}

	/**
	 * Whether it reads as a detail of the option it stands under (set in a little): that one, or a detail of it
	 * in between, brings it up now. One brought up by an option further away stands level with the others.
	 */
	boolean isDetail(List<Option> all, Function<Option, String> value) {
		for (int i = all.indexOf(this) - 1; i >= 0; i--) {
			Option above = all.get(i);
			for (Need n : needs) if (!n.not() && n.key().equals(above.key) && n.holds(value.apply(above))) return true;
			if (above.needs.stream().allMatch(Need::not)) return false;
		}
		return false;
	}

	/** Whether it means something now; `value` gives what an option of the module is set to. */
	boolean relevant(List<Option> all, Function<Option, String> value) {
		if (needs.isEmpty()) return true;
		for (Need n : needs) {
			Option master = find(all, n.key());
			if (master != null && n.holds(value.apply(master)) && master.relevant(all, value)) return true;
		}
		return false;
	}

	/** The option itself, or while it is left out the one that brings it back. */
	Option reachable(List<Option> all, Function<Option, String> value) {
		if (relevant(all, value)) return this;
		Option master = find(all, needs.get(0).key());
		return master == null ? this : master.reachable(all, value);
	}

	static Option find(List<Option> all, String key) {
		for (Option o : all) if (o.key.equals(key)) return o;
		return null;
	}

	String key() {
		return key;
	}

	String def() {
		return def;
	}

	String[] choices() {
		return choices;
	}

	String[] labels() {
		return labels;
	}

	int min() {
		return min;
	}

	int max() {
		return max;
	}

	boolean color() {
		return color;
	}

	int step() {
		return step;
	}

	String unit() {
		return unit;
	}

	static Option toggle(String key, boolean on) {
		return new Option(key, on ? "1" : "0", null, null, 0, 0, false, 1, "");
	}

	static Option select(String key, String def, String... choices) {
		return new Option(key, def, choices, null, 0, 0, false, 1, "");
	}

	static Option format(String... pairs) {
		String[] values = new String[pairs.length / 2], labels = new String[pairs.length / 2];
		for (int i = 0; i < values.length; i++) {
			values[i] = pairs[2 * i];
			labels[i] = pairs[2 * i + 1];
		}
		return new Option("format", values[0], values, labels, 0, 0, false, 1, "");
	}

	static Option number(String key, int def, int min, int max) {
		return new Option(key, String.valueOf(def), null, null, min, max, false, 1, "");
	}

	/** A percentage slider that moves in `step`s. */
	static Option percent(String key, int def, int min, int max, int step) {
		return new Option(key, String.valueOf(def), null, null, min, max, false, step, "%");
	}

	static Option colour(String key, String def) {
		return new Option(key, def, null, null, 0, 0, true, 1, "");
	}

	boolean isToggle() {
		return choices == null && max == 0 && !color;
	}
}
