package pro.pulsevisual.mixin;

import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Arm;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pro.pulsevisual.config.PulseConfig;

/**
 * Ported from NexusPVP MixinHeldItemRenderer to Minecraft 1.21.11 (RotationAxis + safe applySwingOffset hook).
 */
@Mixin(HeldItemRenderer.class)
public class MixinHeldItemRenderer {

    @Inject(method = "applySwingOffset", at = @At("HEAD"), cancellable = true)
    private void pulsevisual$onApplySwingOffset(MatrixStack matrices, Arm arm, float swingProgress, CallbackInfo ci) {
        PulseConfig cfg = PulseConfig.INSTANCE;
        String style = cfg.getSwingStyle();
        if ("Off".equalsIgnoreCase(style)) {
            return;
        }

        // Apply optional ViewModel offset
        if (cfg.viewModelX != 0f || cfg.viewModelY != 0f || cfg.viewModelZ != 0f) {
            matrices.translate(cfg.viewModelX, cfg.viewModelY, cfg.viewModelZ);
        }

        float speed = cfg.swingSpeed;
        float progress = Math.min(1.0f, swingProgress * speed);
        int i = (arm == Arm.RIGHT) ? 1 : -1;

        float f = MathHelper.sin(progress * progress * (float) Math.PI);
        float f1 = MathHelper.sin(MathHelper.sqrt(progress) * (float) Math.PI);

        if ("1.7".equalsIgnoreCase(style)) {
            matrices.translate((float) i * -0.15F * f1, 0.08F * f, 0.05F * f1);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) i * (45.0F + f * -20.0F)));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((float) i * f1 * -20.0F));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(f1 * -80.0F));
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) i * -45.0F));
        } else if ("Smooth".equalsIgnoreCase(style)) {
            matrices.translate((float) i * -0.1F * f1, 0.04F * f, -0.05F * f1);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) i * (45.0F + f * -25.0F)));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((float) i * f1 * -25.0F));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(f1 * -75.0F));
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) i * -45.0F));
        } else if ("Sigma".equalsIgnoreCase(style)) {
            matrices.translate((float) i * -0.15F * f1, -0.05F * f, 0.1F * f1);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) i * (45.0F + f * -30.0F)));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((float) i * f1 * -35.0F));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(f1 * -65.0F));
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) i * -45.0F));
        } else if ("Spin".equalsIgnoreCase(style)) {
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) i * 45.0F));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((float) i * progress * 360.0F));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(f1 * -50.0F));
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) i * -45.0F));
        } else if ("Push".equalsIgnoreCase(style)) {
            matrices.translate((float) i * -0.05F * f, 0.0F, -0.3F * f);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) i * (45.0F + f * -15.0F)));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((float) i * f1 * -10.0F));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(f1 * -50.0F));
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) i * -45.0F));
        } else if ("Down".equalsIgnoreCase(style)) {
            matrices.translate(0.0F, -0.18F * f1, 0.0F);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) i * 45.0F));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(f1 * -90.0F));
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) i * -45.0F));
        }
        ci.cancel();
    }
}
