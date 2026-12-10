# Blockbench / Animated Java 模型 API

[English](../../en/rendering/blockbench-models.md) | [中文文档目录](../README.md)

标准 Minecraft 方块、物品 JSON 使用 `JsonBlockModelManager`；`.bbmodel` 和 Animated Java Blueprint 使用独立模型运行时，共用资源重载、材质与现代显示变换能力。

标准 JSON 的资源路径与注册示例见 [JSON 模型接入](json-models.md)。

护甲、武器、背包和身体挂件使用 [Java 装备模型与身体挂件](equipment-models.md)；宿主姿态与装备槽由该接口接入，不依靠模型名称自动推断物品用途。

向量、四元数与矩阵使用独立的 [通用数学类型](../core/math.md)（`api.math.Vector3`、`Quaternion`、`Matrix4`）；它们不负责格式解析或坐标转换，Blockbench 运行时在自身边界处理这些规则。

## 调用约定

* `BlockbenchModelLoader`、`AnimatedJavaBlueprint.read` 和姿态计算不要求 OpenGL；客户端资源管理器 `BlockbenchModels` 和绘制接口只能在客户端渲染线程调用。
* 模型定义可以缓存共享，player、controller、rig 和 Molang 变量按宿主分别持有，不能让多只实体共用一个动画时钟。
* 时间参数使用秒：每 tick 推进 `1.0 / 20.0`，画面插值传 `partialTick / 20.0`。推进只在 tick 执行；渲染只采样，避免重复触发声音、粒子和函数。
* 服务端负责交互实体、命令和节点生命周期；宿主自行同步动画选择、起始时间等状态，创建 player/rig 不会自动完成这些同步。

## 加载与绘制

以下示例分别保存为同名 Java 文件。宿主加载时创建自己的 `AnimatedDevice`，每 tick 调用 `tick`，绘制时调用 `render`，卸载或资源重载前调用 `close`：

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

资源 ID 包含扩展名。`BlockbenchModelLoader.read(Reader)` 可独立解析；静态模型使用 `model.bindPose()`。模型、节点和 Blueprint 的 `data()` 返回独立副本。

外观适配可用 `texture.withResource(new Identifier("example:optifine/random/entity/device2.png"))` 替换完整 PNG 资源路径；`texture.resource()` 返回当前外部资源 ID，内嵌图片返回 null。替换保留原纹理槽的 UV 和动画定义，不修改共享模型。纹理解析器的 `isVisible(texture)` 可按当前绘制层筛选面，例如仅提交有发光贴图的面；该方法必须是渲染线程上的只读查询。不同资源绑定分别缓存并随模型重载/释放清理。

实体宿主可使用带 `BlockbenchAppearance`、`BlockbenchRenderContext` 和末尾 `int color` 的绘制重载；`color` 沿用现代 `Model.renderToBuffer` 的 ARGB 颜色乘数，默认 `0xFFFFFFFF`，用于保留原生受伤叠色和透明度。

姿态保留 Blockbench 像素坐标，最终几何换算为 1/16 方块。`BlockbenchAnimationContext` 保存世界、可选实体执行者，以及宿主实际使用的模型到世界矩阵供给器；定位器、声音、粒子与函数位置都使用这一矩阵。`BlockbenchAnimationContext.of(entity)` 提供实体位置及旋转的默认矩阵，宿主有额外变换时应传入实际矩阵。

宿主负责场景矩阵和基础光照。在 `builtin/entity` 物品回调中绘制时，沿用 RIC 已应用的 `display`。普通 JSON 物品和方块物品按实际几何绘制现代附魔闪光，GUI 会跳过重复的旧闪光。

绘制前原生 `Tessellator` 必须处于空闲状态。`packedLight` 使用原生天空光/方块光打包值，`0xF000F0` 为满亮；`tintIndex` 回调返回 RGB，末尾的 `color` 参数为 ARGB。需要半透明实体外观时还应选择 `TRANSLUCENT` 材质。该接口不自动注册实体渲染器，也不修改实体的 AI、碰撞或掉落。

相同 `BlockbenchPose` 会缓存 cube/mesh 的不可变顶点、UV 和法线；姿态改变时生成新缓存，旧姿态随宿主释放后可被回收。多个实例共享同一静态姿态，或明确采用相同动画时间时，可复用姿态以避免重复烘焙，不能共享本来应该独立的动画状态。相机相关的 billboard 几何仍按当前视角计算。

Cube 的几何、面材质和 UV 在模型层保存，姿态采样只应用节点矩阵，不重新解析面 JSON 或生成不变 UV。这个划分对应 Blockbench 的 `CubePreviewController.setup/updateGeometry/updateFaces/updateUV` 与独立的 `updateTransform`；MITE 后端通过 Tessellator 提交转换后的顶点。

骨骼层级顺序、子节点索引和静止变换随模型定义共享。动画更新只使发生变化的节点及其后代矩阵失效，保留无关分支的结果；IK、蒙皮与多动画层仍按原顺序计算，不合并不同宿主的动画状态。

绘制会按原顺序合并连续的相同纹理、拓扑与 shade 状态，颜色、法线、亮度及自发光保留逐顶点数据，不跨越自定义节点、billboard、描边或附魔闪光的绘制边界。纹理解析器的 `bind` 在每个批次开始调用；不要依赖每个面单独调用一次来推进时间或改变宿主状态。

固定 cube/mesh 的同状态面还会按姿态预打包顶点，复用 UV 和法线，沿用官方 `BufferBuilder.addVertex` 的完整顶点写入方式。MITE 普通后端直接写入原生 32 字节布局，容量不足时仅在完整三角形/四边形边界提交。自定义 Tessellator、RenderingScheme 102 和自定义非线性 UV 仍走其原生回调。

## 方块实体批量绘制

原生 `TileEntitySpecialRenderer` 可实现 `BatchedBlockEntityRenderer`，在回调中调用 `BlockbenchModelRenderer.renderBlock`，让连续的兼容方块实体共用 Tessellator 缓冲和 GL 状态。仍通过原生/RIC 事件注册渲染器，无需额外注册批次。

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

    // model 由宿主加载；资源重载后应重新加载并重建此处缓存。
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

仅在客户端渲染线程调用。`x/y/z` 直接使用原生回调的相机相对坐标，不再自行 push/translate GL 矩阵；标记渲染器不能执行原始 GL/Tessellator 操作或直接调用其他渲染器。模型姿态的旋转、缩放仍在姿态中完成。模型和纹理解析器应复用；几何、逐实例光照和染色在调用时写入，返回后可以更新姿态。

固定朝向的 cube/mesh 和不透明/cutout 材质可批量提交。纹理/解析器、材质、拓扑或 shade 变化时结束当前批次；遇到其他原生渲染器时先提交已有几何，保持方块实体原顺序，世界光照关闭前提交最后一批。特殊节点、billboard、附魔闪光、描边及半透明材质沿用即时绘制。在物品、Carry On 等不属于原生世界方块实体循环的调用中，同一接口按传入坐标即时绘制并保留调用者已有矩阵，不会将几何留到世界批次。

这是现代 `MultiBufferSource` 在 MITE 单一 Tessellator 上的适配：逐实例位置、法线、UV、颜色和亮度进入顶点数据，兼容实例共用提交；不改变动画采样频率或模型面数。

## 静态纹理图集

若一个 cube/mesh 模型有多个静态内嵌纹理槽，可缓存 `BlockbenchModels.INSTANCE.staticAtlasTextures(model)` 的返回值代替 `textures(model)`。姿态动画仍正常采样，切换阶数/外观纹理时可以共享图集中的同一批次；无需合并或重排不同方块实体。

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

    // 客户端资源初始化之后，在有当前 GL 上下文的渲染线程创建；重载后重建。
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

纹理必须是模型内嵌的静态图片，模型只能包含 cube/mesh 及不绘制的层级节点，UV 必须位于 `[0,1]`。动画图片、外部资源、平铺 UV 和特殊节点继续使用原来的 `textures` 解析器；不满足图集契约会明确抛出 `IllegalArgumentException`。图集尺寸超过显卡限制时原生 stitcher 报错。每张图片独立生成 mipmap 并在各级保留重复边界，避免串色。图集首次 bind 才上传，资源重载或 `release(model)` 会删除 GPU 纹理；重载后重新取得解析器。

自定义 `BlockbenchTextureResolver` 默认行为保持不变。可选 `textureKey(texture)` 标识一次绘制中相同的纹理对象及采样状态；相同 key 仅在同一个解析器中合批，且在批次结束前不能改写已引用的纹理像素。`uvTransform(texture)` 在 bind 后提供与 `mapUv` 等价的 `BlockbenchUvTransform`，供批量路径使用；默认返回 null，保留逐顶点 `mapUv` 回调。UV 映射为 `u*uScale+uOffset`、`v*vScale+vOffset`，不可用于不满足线性缩放/平移的自定义映射。

## 几何、姿态与表达式

读取 `.bbmodel` 4.x 内嵌骨骼和旧关键帧轴方向，以及 5.x 的独立 `groups` / `outliner`。内置 cube、真实三角形/四边形 mesh、group、locator、null object、armature 和 armature bone。支持 Box UV、镜像、UV 旋转、膨胀、拉伸、重缩放、逐面 shade/emission、平滑法线、IK 与四权重蒙皮；位置和法线都参与骨骼变形。`BlockbenchGeometry.bake` 返回 `BlockbenchPrimitive` 集合。

动画包含位置/旋转/缩放、局部/全局旋转、四元数插值、Step/Linear/Catmull-Rom/Bezier、AJ 缓动、循环/保持/一次播放、开始及循环延迟、权重、覆盖和多动画混合。IK 沿用 Blockbench 的 FABRIK、pole 和目标旋转锁定。item/block/text display 分别遵循上游 animator 的缩放规则。

`BlockbenchAnimationPlayer` 提供 `play`、`pause`、`resume`、`stop`、`seek` 和速度控制。`advance` 派发经过的效果，`pose(partialSeconds)` 只采样画面。暂停/恢复会控制本实例的声音；停止、关闭及跳转会清理旧声音与发射器。跳转不补执行跳过的命令。`BlockbenchPose.evaluate(model, layers, expressions)` 接收有序动画层；`BlockbenchAnimationController` 执行状态脚本、条件转换、状态时钟和渐变混合。

默认运行时执行实际 MolangJS 1.7.1，保留变量、查询函数、循环、数学函数和动画时间。实体上下文提供实际运动、生命、姿态与客户端相机查询。可显式传入自定义 `BlockbenchExpressionEvaluator`；`NUMBERS` 仅用于明确不含表达式的调用。

## 纹理、粒子和声音

UV 尺寸按模型格式能力选择项目尺寸或独立贴图尺寸。支持内嵌 PNG、资源包 PNG、外部 `.png.mcmeta`、网格帧、逐帧时长、倒序/往返/自定义顺序及 MCMeta 插值。Blockbench 分数帧高保留原图和实际 UV 范围，Minecraft 帧验证整数尺寸；各级 mipmap 独立生成和插值。

默认效果处理器执行 timeline Molang，通过实际 Wintersky 1.4.0 运行 Bedrock 粒子的组件、曲线、事件、生命周期、局部/世界空间和相机朝向，绘制其输出的三角形、UV、颜色和材质。声音使用原生资源音效及独立播放句柄，参与游戏的全局暂停/停止。

使用 `BlockbenchEffects.registerSound` / `registerParticle` 将编辑器文件引用绑定到打包资源。未绑定的绝对磁盘路径和缺失资源会报错；`sounds.json` 事件可直接使用命名空间 ID。客户端资源重载和切换世界会释放本 API 的声音、粒子、纹理和 GPU 资源。宿主应关闭旧 player/rig，并在重载后重建实例；自行加载的贴图可用 `BlockbenchModels.INSTANCE.release(model)` 释放。

效果绑定的目标是完整资源路径，例如 `example:particles/spark.json`、`example:sounds/click.ogg`。纹理解析器无时间参数时使用资源重载后的真实时间；带时间参数的重载固定采样该秒数，应随绘制时间重新取得解析器。`release(model)` 会清理共享模型缓存及纹理，不能在另一宿主仍使用它时随意释放；移除单个宿主只需关闭自己的 player/rig。

## Animated Java

`.ajblueprint` 使用 `BlockbenchModels.INSTANCE.loadBlueprint(resource)` 或 `AnimatedJavaBlueprint.read(Reader)`。标记为 `animated-java:format/blueprint` 或 `animated_java:format/blueprint` 的 `.bbmodel` 也会按 Blueprint 读取。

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
        this.rig.advance(1.0 / 20.0); // 动画及 20 Hz 节点生命周期
    }

    // 绘制时将返回值作为 BlockbenchAppearance；世界阴影还需要带上下文的 BlockbenchRenderContext。
    public AnimatedJavaRig appearance() {
        return this.rig;
    }

    @Override
    public void close() {
        this.rig.close();
    }
}
```

Rig 独立保存变体、纹理槽和节点 configs，支持名称/UUID、排除节点和默认变体恢复。未指定的非默认槽/config 保留当前状态。节点配置函数先于变体函数执行；同帧效果按变体、纹理槽、函数排序。重复函数遵守 20 tick/s 的频率、持续时间、后续关键帧和循环边界。

内置 AJ item/block/text display，包含方块状态、物品显示上下文、文字换行/对齐/背景/透视/阴影、billboard、显隐、亮度覆盖、现代描边、附魔闪光和地面阴影。含方块显示的模型应在 JSON 模型注册阶段调用 `BlockbenchModels.INSTANCE.register(resource)`，让引用的方块状态提前参与贴图拼接。

`rig.start()` 或首次 `rig.advance()` 启动生命周期，时间线停止不会重新生成定位器。服务端创建实际定位器实体、按姿态移动和同步乘客旋转，执行 summon/pre-tick/locator-tick/post-tick/remove 函数；关闭 rig 会移除其创建的实体。原生类型使用 `EntityList` 构造器，模组实体通过 `AnimatedJavaEntityTypes.register(id, factory)` 注册。

函数只在服务端执行，使用实际宿主/定位器实体、节点位置和权限等级 2。`execute_condition` 支持实体选择器、计分板、方块、区域、加载状态、维度、谓词和 NBT 条件；失败后停止后续求值。函数内容交给 MITE/RIC 的实际命令系统。这个模型 API 不会自动移植资源中任意新版命令，也不包含 AJ 数据包生成器、编辑器 UI 和高版本整套实体注册表；宿主负责自己的实例存储与网络同步。

内置 Blockbench `billboard` 的 lookat/lookat_y/rotate/rotate_y 朝向，以及 `texture_mesh` / `generated_item_mesh` 的原始贴图挤出。挤出按所有动画帧的透明轮廓签名确定边界，沿用上游 alpha > 140 阈值、侧面 UV 内缩、厚度、缩放和局部枢轴。原始图片和静态几何会缓存，动画只变换缓存几何。

`spline`（兼容 `spline_mesh` 名称）沿用上游三次 Bézier 曲线和管面生成算法，包含断段、闭环、逐控制柄大小/倾斜、接缝法线、平滑/平面着色，以及 length_accurate/uniform/per_segment 三种 UV 模式。`render_mode=path` 保留路径数据；可通过 `BlockbenchSpline.samplePath(node)` 取得路径，编辑器的辅助线不会变成实体面。

`bounding_box` 通过 `BlockbenchGeometry.boundingBoxes(model, pose, function)` 提供 `collision` / `hitbox` 数据。边界保留父级姿态和旋转，支持精确线段相交、包含测试与包围 AABB。宿主使用这些数据接入自身碰撞/命中逻辑；绘制模型不会自动改变无关方块或实体的碰撞规则。

AJ `interaction` 使用真实的不可见交互实体：支持静态宽高、随骨骼移动、客户端选中、服务端攻击/右键记录和回调，以及 summon/tick/remove 生命周期。玩家 UUID 与游戏时间按原版 NBT 结构保存；`response` 控制客户端反馈，投射物穿透且活塞不推动它。回调执行者是交互实体，触发玩家在执行期间带有上游 `aj.interacting_player` 标签；已执行的回调会消费相应动作记录。尺寸和响应通过原生元数据同步，位置和移除沿用实体追踪包。

宿主保存时调用 `rig.writeToNBT(compound)`，恢复后调用 `rig.readFromNBT(compound)` 再启动；保存内容包含播放状态、Molang 变量、节点配置、纹理槽及节点实体 UUID，恢复不会重复执行 summon。宿主卸载时调用 `rig.detach()`；主动移除时调用 `rig.close()`，未加载区块中的节点会在重载时清理。`rig.nodeEntity(nodeUuid)` 可取得当前已加载的实际定位器或交互实体。

其他插件自定义节点仍可通过 `BlockbenchModelRenderer.registerNodeRenderer(type, renderer)` 扩展；未注册的可见自定义类型会明确报错。

## 地形和 Fabulous

普通 JSON 地形按 Minecraft 1.21.1 的 `solid`、`cutout_mipped`、`cutout`、`translucent`、`tripwire` 五层绘制。半透明区块和四边形远到近排序，tripwire 使用独立阶段，mipmap 与 alpha 阈值按层设置。

`FabulousTransparency` 配置默认关闭。开启后使用真实颜色/深度附件、深度复制、原生透明合成 shader 和最终 blit，分别处理半透明地形、实体、粒子、天气和云；Wintersky 加法粒子使用独立扩展目标。模组可调用 `FabulousTransparency.renderTo(target, draw)`。Fabulous、现代描边、现代闪光及 Wintersky 材质需要 OpenGL 3.2。尺寸变化会重建目标，关闭功能/切换世界/重载会释放资源。

模型加载和普通骨骼动画不要求开启 Fabulous。`isEnabled()` 只查询配置，不代表显卡能力检测通过；不支持 OpenGL 3.2 时强行开启会在帧开始报错，当前没有自动回退。`setEnabled` 只改内存值，不保存配置文件；未进入合成帧时，`renderTo` 直接执行绘制回调。

## 构建与来源

`gradlew build` 直接使用仓库内的源码和运行时资源，不依赖被忽略的 `src/test`、`.codex-scratch` 或 Node.js。

本地存在测试源码时，可手动运行 `gradlew testJsonModels testBlockbenchModels testBootstrapEventBus`；`testBlockbenchModels -PblockbenchModelCorpus=<zip>` 可加载模型样本，`testModelRendering -PmodelRenderNatives=<natives>` 使用无窗口 LWJGL Pbuffer。测试任务不挂接正式 `build/check`，这些检查也不能代替游戏内整合包画面验证。

JS 版本和许可证见 `assets/ric/runtime/THIRD-PARTY.md`。在 `scripts/model-runtime/` 执行 `npm ci`、`npm run build` 可重建运行时；游戏运行不需要 Node.js。

- [Blockbench 官方格式](https://www.blockbench.net/wiki/docs/bbmodel/)
- [Blockbench 官方源码](https://github.com/JannisX11/blockbench)
- [Animated Java 官方源码](https://github.com/Animated-Java/animated-java)
- 地形、透明合成、显示实体、描边和闪光依据官方映射 Minecraft 1.21.1 源码及原始 shader。

本轮渲染结构核对固定到 [Blockbench `a9603c8`](https://github.com/JannisX11/blockbench/tree/a9603c8f144de07ef2fad03102fe0ef648ff014e) 的 `js/outliner/types/cube.js` 与 `js/animations/animation_mode.js`，以及 [Animated Java `a04c17b`](https://github.com/Animated-Java/animated-java/tree/a04c17ba85b339b31c3313df42e64eae12eed07f) 的 `src/systems/animationRenderer.ts`。前者维护几何/UV缓冲、按节点叠加动画后统一更新世界矩阵；后者区分静态与动态节点并保留采样矩阵。RIC 的缓存与分支矩阵更新适配这些职责；资源加载、原生光照、双图集和 Tessellator 提交属于 MITE 适配层，不宣称与编辑器 THREE 后端逐行相同。

方块实体跨实例提交核对官方映射 Minecraft 1.21.1 的 `MultiBufferSource.BufferSource.getBuffer/endLastBatch/endBatch` 及 `BlockEntityRenderer.render` 的共享顶点消费者调用约定。MITE 只有一个原生 Tessellator，因此使用连续共享缓冲，在不兼容渲染器前提交，不照搬现代版多组固定缓冲。官方客户端 SHA-1 为 `30c73b1c5da787909b2f73340419fdf13b9def88`，官方映射为 `2244b6f072256667bcd9a73df124d6c58de77992`。

完整顶点打包与图集映射分别核对同版本的 `BufferBuilder.addVertex(float,float,float,int,float,float,int,int,float,float,float)` 和 `SpriteCoordinateExpander.setUv/addVertex`。图集复用 MITE 原生 `Stitcher`，逐 sprite mipmap 复用 RIC 的 `SpriteMipmaps`/原生上传路径；固定功能管线布局、边界填充和兼容分支属于旧版后端适配。
