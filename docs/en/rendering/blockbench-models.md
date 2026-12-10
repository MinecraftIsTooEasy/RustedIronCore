# Blockbench and Animated Java model API

[Simplified Chinese](../../zh-CN/rendering/blockbench-models.md) | [Documentation index](../README.md)

Standard block/item JSON uses `JsonBlockModelManager`; `.bbmodel` and Animated Java Blueprints use a separate runtime sharing resource reload, materials, and modern display transforms. See [JSON models](json-models.md), [equipment](equipment-models.md), and [shared math](../core/math.md).

## Call contracts

- `BlockbenchModelLoader`, `AnimatedJavaBlueprint.read`, and pose calculations need no OpenGL. `BlockbenchModels` resource management and drawing require the client render thread.
- Share immutable model definitions, but keep players, controllers, rigs, and Molang variables per host. Independent entities must not share an animation clock.
- Time is in seconds: advance by `1.0 / 20.0` per tick and sample with `partialTick / 20.0`. Tick dispatches effects; rendering only samples.
- Servers own interaction entities, commands, and node lifecycle. The host synchronizes animation selection/start state; creating a rig/player does not do this automatically.

## Load and draw

Save each example as a same-named Java file. Create one `AnimatedDevice` per host, call `tick` on ticks, `render` on draws, and `close` on removal/reload:

```java
import huix.glacier.util.Identifier;
import moddedmite.rustedironcore.api.model.JsonModelRenderType;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchAnimationContext;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchAnimationPlayer;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchModel;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchModelRenderer;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchModels;

import java.io.IOException;

public final class AnimatedDevice implements AutoCloseable {

    private final BlockbenchModel model;
    private final BlockbenchAnimationPlayer player;

    public AnimatedDevice(BlockbenchAnimationContext worldContext) throws IOException {
        Identifier resource = new Identifier("example:models/animated/device.bbmodel");
        this.model = BlockbenchModels.INSTANCE.load(resource);
        this.player = new BlockbenchAnimationPlayer(this.model, worldContext);
        this.player.play("animation");
    }

    public void tick() {
        this.player.advance(1.0 / 20.0);
    }

    public void render(float partialTick, int packedLight) {
        BlockbenchModelRenderer.render(
                this.model, this.player.pose(partialTick / 20.0),
                BlockbenchModels.INSTANCE.textures(this.model, this.player.elapsedSeconds()),
                JsonModelRenderType.CUTOUT, packedLight, tintIndex -> 0xFFFFFF);
    }

    @Override
    public void close() {
        this.player.close();
    }
}
```

BB/AJ resource IDs include the extension. `BlockbenchModelLoader.read(Reader)` parses independently; static models use `model.bindPose()`. Model/node/Blueprint `data()` returns an independent copy.

`texture.withResource(new Identifier("example:optifine/random/entity/device2.png"))` selects a complete external PNG path while retaining slot UV/animation definitions and leaving the shared model unchanged. `texture.resource()` is null for embedded images. `isVisible(texture)` is a render-thread read-only face filter for individual layers. Resource bindings are cached separately and cleared on release/reload.

Entity hosts may use the overload with `BlockbenchAppearance`, `BlockbenchRenderContext`, and a final ARGB color multiplier (default `0xFFFFFFFF`) to retain native hurt tint/opacity. Pose coordinates remain in BB pixels; final geometry uses 1/16 block units. `BlockbenchAnimationContext` contains the world, optional entity executor, and a supplier of the host's actual model-to-world matrix used by locators, sounds, particles, and functions. `of(entity)` supplies default entity position/rotation; extra host transforms require an explicit actual matrix.

The host supplies scene matrices and base light. In `builtin/entity` item callbacks, retain RIC's existing `display` transforms. Ordinary JSON item/block-item glint follows actual geometry and skips duplicate legacy GUI glint. Native Tessellator must be idle before drawing. Packed light uses native sky/block values (`0xF000F0` is full bright), tint callbacks return RGB, and the final color is ARGB. Use `TRANSLUCENT` for translucent entities. The API does not register an entity renderer or change AI, collisions, or drops.

## Geometry caching and batches

A pose caches immutable cube/mesh vertices, UVs, and normals. Changed poses get new caches; discarded poses can be collected. Share a static pose or an explicitly synchronized sample to reuse baking, while keeping independently timed hosts separate. Camera-facing billboard geometry is computed for the current view.

Cube geometry/materials/UVs are model-owned. Sampling updates node transforms rather than reparsing faces. Shared hierarchy order, child indices, and rest transforms are cached; animation invalidates changed branches and descendants, retaining other results. IK, skinning, and animation layers keep their original order.

Drawing merges adjacent compatible textures/topologies/shade states without reordering, retaining per-vertex color/light/emission/normals. Special nodes, billboards, outlines, and foil create boundaries. A resolver's `bind` runs per batch, not per face; it must not advance host state.

Compatible cube/mesh faces are also prepacked by pose. Native submission writes complete 32-byte vertices and flushes only on full primitive boundaries. Custom Tessellators, RenderingScheme 102, and nonlinear UV mappings retain their native callbacks.

## Batched block entities

Implement `BatchedBlockEntityRenderer` on a native `TileEntitySpecialRenderer` and call `renderBlock`. Existing renderer registration is sufficient; no separate batch registration is needed:

```java
import moddedmite.rustedironcore.api.model.JsonModelRenderType;
import moddedmite.rustedironcore.api.model.blockbench.BatchedBlockEntityRenderer;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchAppearance;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchModel;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchModelRenderer;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchModels;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchPose;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchTextureResolver;
import net.minecraft.TileEntity;
import net.minecraft.TileEntitySpecialRenderer;
import net.minecraft.World;

public final class DeviceRenderer extends TileEntitySpecialRenderer
        implements BatchedBlockEntityRenderer {

    private final BlockbenchModel model;
    private final BlockbenchPose pose;
    private final BlockbenchTextureResolver textures;

    // The host loads model; reload it and rebuild these caches after resource reload.
    public DeviceRenderer(BlockbenchModel model) {
        this.model = model;
        this.pose = model.bindPose();
        this.textures = BlockbenchModels.INSTANCE.textures(model);
    }

    @Override
    public void renderTileEntityAt(TileEntity tile, double x, double y, double z, float partialTick) {
        World world = tile.getWorldObj();
        if (world == null) return;
        int light = tile.getBlockType().getMixedBrightnessForBlock(
                world, tile.xCoord, tile.yCoord, tile.zCoord);
        BlockbenchModelRenderer.renderBlock(
                model, pose, textures, JsonModelRenderType.CUTOUT_MIPPED_ALL,
                light, index -> 0xFFFFFF, BlockbenchAppearance.DEFAULT, x, y, z);
    }
}
```

Call only on the render thread. Pass native camera-relative `x/y/z` directly without additional GL push/translate. Marked renderers must not issue raw GL/Tessellator calls or invoke other renderers. Rotation/scale stay in the pose. Reuse models/resolvers; instance geometry, light, and tint are copied during the call, so poses may change after return.

Fixed-facing cube/mesh with opaque/cutout materials can batch. Resolver/texture, material, topology, or shade changes flush. Other native renderers flush pending data first, preserving order; the final batch flushes before world lighting is disabled. Special nodes, billboards, foil, outlines, and translucent materials retain immediate drawing. Item/Carry On or other calls outside the native world block-entity loop draw immediately at the supplied coordinates and preserve the caller's matrices.

This adapts `MultiBufferSource` to MITE's single Tessellator: per-instance transforms/light/tint enter vertex data, without changing sample frequency or face count.

## Static texture atlases

Cache `BlockbenchModels.INSTANCE.staticAtlasTextures(model)` instead of `textures(model)` for cube/mesh models with multiple static embedded slots. Pose animation is unchanged; tier/appearance changes can share atlas submission without reordering block entities:

```java
import moddedmite.rustedironcore.api.model.JsonModelRenderType;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchAppearance;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchModel;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchModelRenderer;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchModels;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchPose;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchTextureResolver;

public final class AtlasDevice {

    private final BlockbenchModel model;
    private final BlockbenchTextureResolver textures;

    // Create on the render thread with a GL context after resource setup; rebuild on reload.
    public AtlasDevice(BlockbenchModel model) {
        this.model = model;
        this.textures = BlockbenchModels.INSTANCE.staticAtlasTextures(model);
    }

    public void render(BlockbenchPose pose, BlockbenchAppearance appearance,
                       int light, double x, double y, double z) {
        BlockbenchModelRenderer.renderBlock(
                this.model, pose, this.textures, JsonModelRenderType.CUTOUT_MIPPED_ALL,
                light, index -> 0xFFFFFF, appearance, x, y, z);
    }
}
```

The atlas requires static embedded images, only cube/mesh plus nondrawing hierarchy nodes, and UVs in `[0,1]`. Animated images, external textures, tiled UVs, or special nodes must use the regular resolver. Violations throw `IllegalArgumentException`; oversized atlases fail in the native stitcher. Each image gets independent mipmaps with repeated borders. Upload is lazy on first bind; reload/`release(model)` deletes GPU textures. Reacquire the resolver after reload.

Custom resolvers may supply `textureKey(texture)` to identify equivalent texture objects/sampling within one resolver. Do not modify referenced pixels before the batch ends. `uvTransform(texture)` returns an affine `BlockbenchUvTransform` equivalent to `mapUv` after bind; null preserves per-vertex callbacks. Its mapping is `u*uScale+uOffset`, `v*vScale+vOffset`, not arbitrary nonlinear mapping.

## Geometry, animation, and expressions

The loader supports 4.x embedded bones/legacy keyframe axes and 5.x separate `groups`/`outliner`. Built-in nodes include cubes, real triangle/quad meshes, groups, locators, null objects, armatures, and bones. Box UV, mirroring, rotated UV, inflation, stretch/rescale, per-face shade/emission, smooth normals, IK, and four-weight skinning are supported; normals and positions deform together. `BlockbenchGeometry.bake` returns `BlockbenchPrimitive` values.

Animation supports position/rotation/scale, local/global rotation, quaternion interpolation, Step/Linear/Catmull-Rom/Bezier, AJ easing, loop/hold/once, start/loop delays, weights, overrides, and layered blending. IK follows Blockbench FABRIK, poles, and target rotation locking. Item/block/text display scale follows each upstream animator.

`BlockbenchAnimationPlayer` supplies play/pause/resume/stop/seek/speed. `advance` dispatches crossed effects; `pose(partialSeconds)` only samples. Pause/resume controls instance sounds; stop/close/seek clears previous sounds/emitters. Seek does not execute skipped commands. `BlockbenchPose.evaluate(model, layers, expressions)` consumes ordered layers; `BlockbenchAnimationController` executes state scripts, conditions, clocks, and blend transitions.

The default evaluator runs actual MolangJS 1.7.1, including variables, queries, loops, math, and animation time. Entity contexts expose actual movement/health/pose and client camera queries. Supply a `BlockbenchExpressionEvaluator` to override evaluation; `NUMBERS` is only for explicitly expression-free resources.

## Textures and effects

UV dimensions follow the format's project/per-texture capability. Textures support embedded/resource PNGs, external `.png.mcmeta`, grid frames, frame durations, reverse/ping-pong/custom order, and MCMeta interpolation. Fractional BB frame heights retain original images/UV bounds; Minecraft frame dimensions require integers. Mip levels are generated/interpolated separately.

The default effect runtime executes timeline Molang and actual Wintersky 1.4.0 Bedrock particles: components, curves, events, lifecycle, local/world space, and camera orientation. It draws output triangles, UVs, colors, and materials. Native resource sounds have independent handles and participate in global pause/stop.

Use `BlockbenchEffects.registerSound/registerParticle` to map editor references to packaged resources such as `example:sounds/click.ogg` and `example:particles/spark.json`. Unbound absolute disk paths and missing resources fail explicitly; named `sounds.json` events can be used directly. Reload/world changes release API-owned sounds, particles, textures, and GPU resources. Close old players/rigs and rebuild after reload.

Resolvers without a time parameter sample actual time since reload; timed overloads sample that supplied second and must be reacquired for the draw time. `release(model)` also clears shared definitions/textures: do not release while another host uses them. Removing a single host normally only closes its player/rig.

## Animated Java

Load `.ajblueprint` with `loadBlueprint(resource)` or `AnimatedJavaBlueprint.read(Reader)`. `.bbmodel` marked `animated-java:format/blueprint` or `animated_java:format/blueprint` also loads as Blueprint:

```java
import moddedmite.rustedironcore.api.model.animatedjava.AnimatedJavaBlueprint;
import moddedmite.rustedironcore.api.model.animatedjava.AnimatedJavaRig;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchAnimationContext;

public final class BlueprintAnimation implements AutoCloseable {

    private final AnimatedJavaRig rig;

    public BlueprintAnimation(AnimatedJavaBlueprint blueprint, BlockbenchAnimationContext worldContext) {
        this.rig = new AnimatedJavaRig(blueprint, worldContext);
        this.rig.player().play("animation");
        this.rig.applyVariant("variant_name");
    }

    public void tick() {
        this.rig.advance(1.0 / 20.0); // Animation and the 20 Hz node lifecycle
    }

    // Use as BlockbenchAppearance; world shadows also need a contextual BlockbenchRenderContext.
    public AnimatedJavaRig appearance() {
        return this.rig;
    }

    @Override
    public void close() {
        this.rig.close();
    }
}
```

Rigs separately own variants, texture slots, and node configs, including names/UUIDs, excluded nodes, and default restoration. Unspecified nondefault slots/configs retain current state. Node-config functions precede variant functions; same-frame effects sort by variant, texture slot, then function. Repeated functions follow 20 Hz timing, duration, subsequent keyframes, and loop boundaries.

Built-in AJ item/block/text displays include state/context selection, text wrapping/alignment/background/see-through/shadows, billboards, visibility, light overrides, outlines, foil, and ground shadows. Register models containing block displays with `BlockbenchModels.INSTANCE.register(resource)` during JSON model registration so referenced blockstates participate in stitching.

`rig.start()` or first `advance()` starts node lifecycle. Timeline stop does not recreate locators. The server creates/moves actual locator entities, synchronizes passenger rotation, and executes summon/pre-tick/locator-tick/post-tick/remove functions. `close()` removes owned entities. Native types use `EntityList`; mod types use `AnimatedJavaEntityTypes.register(id, factory)`.

Functions execute only on the server using actual host/locator entities, node positions, and permission level 2. `execute_condition` handles selectors, scoreboards, blocks, regions, loaded state, dimensions, predicates, and NBT, short-circuiting failures. Commands run through MITE/RIC; arbitrary newer commands, the AJ data-pack generator/editor UI, and the entire modern entity registry are outside this API. The host owns instance persistence and network state.

BB billboards support lookat/lookat_y/rotate/rotate_y. Texture/generated-item meshes extrude original texture silhouettes across all frames using upstream alpha > 140, retaining UV order, extrusion scale, and local axes. Original pixels/static geometry are cached. Splines (including the older `spline_mesh` name) retain upstream Bezier sections, closed paths, control size/tilt, additive normals, shading, and length_accurate/uniform/per_segment UV modes. `render_mode=path` is path data exposed by `BlockbenchSpline.samplePath`; editor guides are not visible geometry.

`BlockbenchGeometry.boundingBoxes(model, pose, function)` exposes oriented `collision`/`hitbox` bounds with precise segment intersection. Hosts opt into gameplay use; loading does not change unrelated world/entity collision.

AJ interactions are actual invisible entities with static hitboxes, locator movement, client selection, server attack/right-click records/callbacks, and summon/tick/remove lifecycle. UUID/time records use native NBT layout. `response` controls client feedback and piercing-arrow behavior. Callbacks execute as the interaction entity; the player temporarily receives `aj.interacting_player`, even when the callback fails. Dimensions/response use metadata synchronization; position/removal use native tracking packets.

Persist with `rig.writeToNBT` and restore with `readFromNBT` before starting. State includes animation, Molang variables, node configuration, texture slots, and entity UUIDs; restoration does not repeat summon. Use `detach()` on chunk unload and `close()` on permanent removal. Unloaded node entities are not recreated; `nodeEntity(uuid)` returns currently loaded actual entities.

Add custom nodes with `BlockbenchModelRenderer.registerNodeRenderer(type, renderer)`. Unknown visible custom types fail explicitly.

## Terrain and Fabulous

Terrain layers follow `solid`, `cutout_mipped`, `cutout`, `translucent`, and `tripwire`. Translucency resorts when the camera moves; tripwire uses a separate stage. Mipmaps/alpha thresholds follow materials.

`FabulousTransparency` is optional and disabled by default. It uses real color/depth attachments, depth copies, native composition shaders, and final blit for translucent terrain, entities, particles, weather, and clouds; additive Wintersky particles have a separate target. Mods may use `renderTo(target, draw)`. Fabulous, modern outlines/glint, and Wintersky require OpenGL 3.2. Resize recreates targets; disable/world changes/reload release them.

Loading and ordinary terrain do not require Fabulous. `isEnabled()` reads configuration, not capability support. Forcing unsupported GL 3.2 features fails at frame start; no automatic fallback is supplied. `setEnabled` changes memory state, not configuration files. Outside an active composition frame, `renderTo` directly runs its callback.

## Build and sources

`gradlew build` uses checked-in Java/runtime resources without Node.js or local `src/test` / `.codex-scratch`. If local tests exist, optional tasks include `testJsonModels`, `testBlockbenchModels`, and `testBootstrapEventBus`. The BB corpus option is `-PblockbenchModelCorpus=<zip>`; offscreen `testModelRendering` uses `-PmodelRenderNatives=<natives>`. These are not required by `build/check` and do not replace gameplay/resource-pack checks.

Runtime versions/licenses: `assets/ric/runtime/THIRD-PARTY.md`. Rebuild JS using `npm ci` and `npm run build` in `scripts/model-runtime/`; game runtime does not require Node.js.

- [Blockbench format](https://www.blockbench.net/wiki/docs/bbmodel/), [source](https://github.com/JannisX11/blockbench).
- [Animated Java source](https://github.com/Animated-Java/animated-java).
- Cache/animation references: [Blockbench a9603c8](https://github.com/JannisX11/blockbench/tree/a9603c8f144de07ef2fad03102fe0ef648ff014e), `cube.js` and `animation_mode.js`; [AJ a04c17b](https://github.com/Animated-Java/animated-java/tree/a04c17ba85b339b31c3313df42e64eae12eed07f), `animationRenderer.ts`.
- Rendering references: official-mapped 1.21.1 `MultiBufferSource.BufferSource`, `BlockEntityRenderer.render`, `BufferBuilder.addVertex`, and `SpriteCoordinateExpander`. RIC adapts them to native Tessellator/Stitcher/mip upload; it does not copy the editor's THREE submission layer.
- Official client SHA-1: `30c73b1c5da787909b2f73340419fdf13b9def88`; mappings: `2244b6f072256667bcd9a73df124d6c58de77992`.
