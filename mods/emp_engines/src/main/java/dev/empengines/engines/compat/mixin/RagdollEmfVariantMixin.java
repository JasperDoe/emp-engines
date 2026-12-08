package dev.empengines.engines.compat.mixin;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Sable Ragdolls builds a mob's ragdoll from the model it is drawn with. With Entity Model Features (Fresh Animations)
 * it first switches the model to EMF's plain vanilla variant, but it finds that switch by a field
 * (startOfRenderRunnable) that the EMF in the pack (3.3.x) no longer has. The switch is then skipped and the ragdoll is
 * built from the vanilla and the Fresh Animations geometry together: two overlapping bodies, with placeholder glass
 * where a part has no texture.
 *
 * EMF 3.3.x doesn't need that field: switching every EMF part, and the model's EMF root, to variant 0 (vanilla) also
 * swaps out the root's animation, so the render that builds the ragdoll is plain vanilla. When Sable Ragdolls' own
 * switch is unavailable but the rest of EMF's API is there, do the switch here and hand back the same kind of session,
 * which puts every variant back when the ragdoll is built.
 */
@Pseudo
@Mixin(targets = "dev.leo.sableplayerragdoll.mob.client.EmfVanillaModelCompat", remap = false)
public abstract class RagdollEmfVariantMixin {
    @Shadow @Final private static Class<?> STATEFUL_PART;
    @Shadow @Final private static Field CURRENT_VARIANT;
    @Shadow @Final private static Method SET_VARIANT;
    @Shadow @Final private static boolean AVAILABLE;

    @Shadow private static List<ModelPart> fieldParts(EntityModel<?> model) { throw new AssertionError(); }

    private static Constructor<?> emp_engines$session;
    private static Method emp_engines$getRoot;

    @Inject(method = "enter", at = @At("HEAD"), cancellable = true)
    private static void emp_engines$enterWithoutStartRender(EntityModel<?> model, CallbackInfoReturnable<Object> cir) {
        if (AVAILABLE || STATEFUL_PART == null || CURRENT_VARIANT == null || SET_VARIANT == null) return;
        try {
            if (emp_engines$session == null) {
                Class<?> session = Class.forName("dev.leo.sableplayerragdoll.mob.client.EmfVanillaModelCompat$Session");
                Constructor<?> c = session.getDeclaredConstructor(Map.class, Map.class);
                c.setAccessible(true);
                emp_engines$getRoot = STATEFUL_PART.getMethod("getRoot");
                emp_engines$session = c;
            }
            Map<ModelPart, Integer> variants = new IdentityHashMap<>();
            for (ModelPart part : fieldParts(model)) {
                if (!STATEFUL_PART.isInstance(part)) continue;
                variants.putIfAbsent(part, CURRENT_VARIANT.getInt(part));
                Object root = emp_engines$getRoot.invoke(part);   // the root carries the animation that would re-pose it
                if (root instanceof ModelPart r && STATEFUL_PART.isInstance(r)) variants.putIfAbsent(r, CURRENT_VARIANT.getInt(r));
            }
            if (variants.isEmpty()) return;   // not an EMF model: Sable Ragdolls' own path handles it
            for (ModelPart part : variants.keySet()) SET_VARIANT.invoke(part, 0);
            cir.setReturnValue(emp_engines$session.newInstance(variants, new IdentityHashMap<ModelPart, Object>()));
        } catch (Throwable t) {
            // leave it to Sable Ragdolls' own fallback
        }
    }
}
