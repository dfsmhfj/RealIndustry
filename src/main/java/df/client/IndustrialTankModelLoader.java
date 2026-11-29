package df.client;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import df.RealIndustry;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.block.model.BlockElement;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.neoforged.neoforge.client.model.ElementsModel;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import org.joml.Vector3f;

/** 允许储罐模型使用超出普通单方块范围的 Box 元素，仍沿用 NeoForge ElementsModel 烘焙流程。 */
public final class IndustrialTankModelLoader implements IGeometryLoader<ElementsModel> {
    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(RealIndustry.MODID, "industrial_tank_elements");

    @Override
    public ElementsModel read(JsonObject json, JsonDeserializationContext context) throws JsonParseException {
        List<BlockElement> elements = new ArrayList<>();
        for (JsonElement entry : GsonHelper.getAsJsonArray(json, "tank_elements")) {
            JsonObject object = entry.getAsJsonObject();
            Vector3f from = vector(object, "from");
            Vector3f to = vector(object, "to");
            Map<Direction, BlockElementFace> faces = new EnumMap<>(Direction.class);
            for (Map.Entry<String, JsonElement> face : GsonHelper.getAsJsonObject(object, "faces").entrySet()) {
                BlockElementFace elementFace = context.deserialize(face.getValue(), BlockElementFace.class);
                if (elementFace.uv().uvs == null) {
                    elementFace.uv().uvs = new float[]{0.0F, 0.0F, 16.0F, 16.0F};
                }
                if (face.getKey().equals("all")) {
                    for (Direction direction : Direction.values()) {
                        faces.put(direction, elementFace);
                    }
                } else {
                    Direction direction = Direction.byName(face.getKey());
                    if (direction == null) {
                        throw new JsonParseException("Unknown face: " + face.getKey());
                    }
                    faces.put(direction, elementFace);
                }
            }
            elements.add(new BlockElement(from, to, faces, null,
                    GsonHelper.getAsBoolean(object, "shade", true)));
        }
        return new ElementsModel(elements);
    }

    private static Vector3f vector(JsonObject json, String name) {
        var values = GsonHelper.getAsJsonArray(json, name);
        if (values.size() != 3) {
            throw new JsonParseException("Expected 3 coordinates for " + name);
        }
        return new Vector3f(values.get(0).getAsFloat(), values.get(1).getAsFloat(), values.get(2).getAsFloat());
    }
}
