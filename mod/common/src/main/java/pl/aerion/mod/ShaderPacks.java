package pl.aerion.mod;

import net.fabricmc.loader.api.FabricLoader;

/** Whether Iris draws the world with a shader pack. Asked by name, so Aerion doesn't need Iris. */
public final class ShaderPacks {
	private ShaderPacks() {}

	private static final boolean IRIS = FabricLoader.getInstance().isModLoaded("iris");

	public static boolean inUse() {
		if (!IRIS) return false;
		try {
			Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
			return (boolean) api.getMethod("isShaderPackInUse").invoke(api.getMethod("getInstance").invoke(null));
		} catch (ReflectiveOperationException e) {
			AerionClient.warnOnce("iris", e);
			// Better a small picture than a long stop.
			return true;
		}
	}
}
