package net.nexium.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.MapCodec;
import java.util.function.Consumer;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.object.equipment.ShieldModel;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.NoDataSpecialModelRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.util.Unit;
import net.nexium.Nexium;
import org.joml.Vector3fc;

/**
 * Draws the Nexium Shield in the hand and on the arm with its own texture. Vanilla's shield renderer only knows vanilla's
 * texture and banner patterns, so the Nexium Shield (no banners) is drawn by this one: the same model, a different sprite.
 */
public final class NexiumShieldRenderer implements NoDataSpecialModelRenderer {
    /** {@code textures/entity/shield/nexium_shield.png}: vanilla's shield atlas collects every namespace's textures from that folder. */
    private static final SpriteId SPRITE = Sheets.SHIELD_MAPPER.apply(Nexium.id("nexium_shield"));

    private final SpriteGetter sprites;
    private final ShieldModel model;

    public NexiumShieldRenderer(SpriteGetter sprites, ShieldModel model) {
        this.sprites = sprites;
        this.model = model;
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, int overlay, boolean glint, int outline) {
        if (glint) {
            collector.submitModel(model, Unit.INSTANCE, poseStack, RenderTypes.entitySolidGlint(SPRITE.atlasLocation()),
                    light, overlay, -1, sprites.get(SPRITE), outline);
        } else {
            collector.submitModel(model, Unit.INSTANCE, poseStack, light, overlay, -1, SPRITE, sprites, outline);
        }
    }

    @Override
    public void getExtents(Consumer<Vector3fc> output) {
        model.root().getExtentsForGui(new PoseStack(), output);
    }

    /** The item definition's {@code {"type": "nexium:shield"}}. */
    public record Unbaked() implements NoDataSpecialModelRenderer.Unbaked {
        public static final Unbaked INSTANCE = new Unbaked();
        public static final MapCodec<Unbaked> MAP_CODEC = MapCodec.unit(INSTANCE);

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }

        @Override
        public SpecialModelRenderer<Void> bake(SpecialModelRenderer.BakingContext context) {
            return new NexiumShieldRenderer(context.sprites(), new ShieldModel(context.entityModelSet().bakeLayer(ModelLayers.SHIELD)));
        }
    }
}
