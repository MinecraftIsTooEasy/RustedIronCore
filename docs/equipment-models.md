# Java 装备模型与身体挂件

这组客户端 API 将 Minecraft Java 1.21.1 的 `HumanoidArmorLayer`、`HumanoidModel.copyPropertiesTo`、`ModelPart.translateAndRotate` 和物品 `ItemTransform` 规则接入 MITE。`.bbmodel` 由 RIC 已有模型运行时加载；Java 原版并不直接读取该格式。本接口不解析基岩版 `minecraft:attachable`。

## 注册与生命周期

装备物品完成注册后，在客户端初始化中调用 `EquipmentModels.registerArmor` / `registerAttachment`。注册保留到客户端退出，不要在资源重载监听器中重复注册；重复护甲或挂件 ID 会抛出 `IllegalStateException`。模型在首次绘制时加载，资源重载会重建模型、纹理和骨骼绑定，不缓存旧的装备堆叠。框架缓存仅持有模型定义，不持有穿戴实体。

所有注册、选择器、资源加载与绘制都在客户端线程执行。装备来自原生已经同步的槽位，饰品/背包来自所属模组的 `EquipmentStackProvider`；RIC 不新增背包或饰品槽，也不替其他模组保存、联网同步物品。物品 ID 和存档格式保持所属模组的原有规则。本页类型位于 `api.model.equipment`，骨骼适配器位于 `api.model.blockbench.BlockbenchHumanoidModel`。

## 职责与兼容边界

跨模组联动按以下边界维护：

| 层级 | 职责 |
| --- | --- |
| RIC 核心 | 模型加载、坐标、通用姿态扩展契约、材质、分层和渲染状态恢复；公共契约使用 RIC/原生类型。 |
| 第三方模组自身 | 将自己的最终姿态或纹理能力接入 RIC 公共接口；实现与版本差异由各自项目维护。 |
| 使用装备 API 的模组 | 注册自己的模型，提供实际装备来源、同步状态、动画生命周期和玩法规则。 |

RIC 不检测上述模组，不反射调用它们的接口，也不向它们的类注入。专用接入由第三方模组自身维护；使用装备 API 的业务模组无需各自重复这些共享兼容。

装备层在宿主主模型实际绘制时采集关节最终矩阵，包含根变换、幼年缩放和实际应用的额外变换。原生 `ModelRenderer` 路径自动采集；替换了部件绘制的宿主应在自己的最终几何边界调用下文的采集接口。采集按绘制作用域隔离，嵌套绘制结束后恢复外层；没有绘制的关节使用当前原生字段姿态。

本地更新后的 MITE EMF、ETF 已在各自项目中接入：EMF 在最终部件绘制位置记录姿态，ETF 在自己的初始化中注册随机/眨眼贴图及发光扩展。使用这些更新构建与 RIC 1.6.2 即可，无需额外兼容模组；旧构建不会自动获得这些新接入。Punchy 在原生部件调用外追加的矩阵由通用采集路径保留，EMF 路径的外部变换由 EMF 自身接入。具体资源与配置规则由对应模组维护，RIC 不转换 JEM 几何。

### 自定义渲染器的扩展入口

`EquipmentPoseCapture.recordPart(model, joint)` 用于替换了原生部件绘制的渲染器：在根变换、关节变换、缩放和外部动画全部应用后、提交该关节局部几何前调用。当前矩阵必须是实际 model-view 矩阵；不要为采集再次绘制或推进动画。原生部件无需额外调用。采集仅在当前主模型作用域内生效，不修改 GL 状态。

`HumanoidPose` 是不持有实体的不可变快照，七个矩阵以原生模型像素为单位，X 向右、Y 向下，包含全部父级与幼年变换。手动宿主可使用 `BlockbenchHumanoidModel.pose(animation, finalPose, slot)` 接入，不能再次追加相同的父级或动画变换。

外观适配器在客户端初始化中用 `EquipmentModels.registerRenderExtension(id, extension)` 注册一次，重复 ID 报错。它只装饰同一次姿态采样的绘制：修改纹理、材质、亮度或颜色后调用 `next.draw`；附加覆盖层可再次调用，纹理选择器的 `isVisible(texture)` 控制当前层包含哪些面。扩展按注册顺序嵌套，所改 GL/第三方上下文必须在异常时也恢复，不能保存实体、推进动画或修改装备槽。以下是一个仅处理材质和颜色的完整接口示例；第三方类留在对应模组中：

```java
import huix.glacier.util.Identifier;
import moddedmite.rustedironcore.api.model.JsonModelRenderType;
import moddedmite.rustedironcore.api.model.equipment.EquipmentModels;

public final class EquipmentAppearanceSetup {

    public static void register() {
        EquipmentModels.registerRenderExtension(new Identifier("example:appearance"),
                (context, textures, material, light, color, next) ->
                        next.draw(textures, JsonModelRenderType.TRANSLUCENT, light, 0x80FFFFFF));
    }
}
```

## 护甲

以下示例可分别保存为与类名相同的 Java 文件。在物品完成注册后的客户端初始化阶段，调用 `ArmorModels.register` 并传入所属模组的四件护甲。

```java
import huix.glacier.util.Identifier;
import moddedmite.rustedironcore.api.model.equipment.BlockbenchEquipmentModel;
import moddedmite.rustedironcore.api.model.equipment.EquipmentModels;
import moddedmite.rustedironcore.api.model.equipment.HumanoidPart;
import net.minecraft.ItemArmor;

import java.util.Map;

public final class ArmorModels {

    public static void register(ItemArmor helmet, ItemArmor chestplate,
                                ItemArmor leggings, ItemArmor boots) {
        BlockbenchEquipmentModel armor = new BlockbenchEquipmentModel(
                new Identifier("example:models/equipment/armor.bbmodel"),
                Map.of(
                        "head", HumanoidPart.HEAD,
                        "hat", HumanoidPart.HAT,
                        "body", HumanoidPart.BODY,
                        "right_arm", HumanoidPart.RIGHT_ARM,
                        "left_arm", HumanoidPart.LEFT_ARM,
                        "right_leg", HumanoidPart.RIGHT_LEG,
                        "left_leg", HumanoidPart.LEFT_LEG));
        EquipmentModels.registerArmor(helmet, armor);
        EquipmentModels.registerArmor(chestplate, armor);
        EquipmentModels.registerArmor(boots, armor);
        // 1.21.1 的 leggings 使用 innerModel；绑定它自己的内层资源。
        BlockbenchEquipmentModel inner = new BlockbenchEquipmentModel(
                new Identifier("example:models/equipment/armor_inner.bbmodel"), armor.bindings());
        EquipmentModels.registerArmor(leggings, inner);
    }
}
```

绑定键可以是节点 UUID 或唯一名称。相同名称对应多个节点时明确报错，推荐直接使用 UUID。所有实际绘制节点都必须自身绑定或有已绑定的祖先；未绑定的几何、重复绑定和缺失骨骼会报错。父级只用于组织时可以不绑定，子骨骼也可以显式绑定到另一个原生关节。

模型采用 Blockbench Java 导出的默认人体坐标：X 向左、Y 向上，脚底 Y=0、头部枢轴通常为 Y=24。适配器沿用导出的 `[-x, 24-y, z]` 换算，随后继承实际宿主关节的最终变换。不要凭外观重复添加旋转、平移或潜行补偿。行走、转头、挥击、持物、格挡、拉弓、潜行、骑乘及上文适配的第三方姿态来自宿主实际绘制，不另算一套动画。幼年头部/身体沿用宿主实际应用的缩放与位移。

装备必须位于与 `ItemArmor.armorType` 对应的实际槽位，按 chest → legs → feet → head 绘制。可见部件遵守官方规则：

| 槽位 | 可见部件 |
| --- | --- |
| HEAD | head、hat |
| CHEST | body、right_arm、left_arm |
| LEGS | body、right_leg、left_leg |
| FEET | right_leg、left_leg |

绑定到这组 API 的护甲会跳过自己的旧原生护甲绘制，避免重复覆盖；未绑定的护甲继续使用原生或已有 `IArmorModelListener` 路径。自动层目前对应 `ModelBiped` 人形宿主，包括玩家与原生人形怪物；其他解剖结构不能假称为人形，需由其渲染器提供相应骨骼适配。

## 染色、覆盖层与纹饰

`registerArmor(item, selector)` 可按当前物品/NBT 选择有序模型列表。默认颜色读取原生护甲的染色值；普通材质为白色。独立覆盖层可覆盖 `color(context)` 返回白色，动态材质或纹饰可由 `appearance(model, context)` 提供纹理槽选择。默认使用 cutout、不剔除背面和 NO_OVERLAY 语义，不继承皮肤的受伤叠色或透明度。模型声明的 light emission、逐面 shade、节点亮度与透明材质仍按已有模型运行时处理。

以下注册用于需要染色覆盖层的护甲，传入其基础模型；同一物品只选用一种注册方式。

```java
import huix.glacier.util.Identifier;
import moddedmite.rustedironcore.api.model.equipment.BlockbenchEquipmentModel;
import moddedmite.rustedironcore.api.model.equipment.EquipmentModels;
import moddedmite.rustedironcore.api.model.equipment.EquipmentRenderContext;
import net.minecraft.ItemArmor;

import java.util.List;

public final class DyedArmorModels {

    public static void register(ItemArmor chestplate, BlockbenchEquipmentModel base) {
        BlockbenchEquipmentModel overlay = new BlockbenchEquipmentModel(
                new Identifier("example:models/equipment/leather_overlay.bbmodel"), base.bindings()) {
            @Override
            public int color(EquipmentRenderContext context) {
                return 0xFFFFFFFF;
            }
        };
        EquipmentModels.registerArmor(chestplate, context -> List.of(base, overlay));
    }
}
```

列表为空表示当前状态不绘制该装备，选择器必须返回非空列表对象且不能修改游戏状态。模型可以按 NBT/元数据切换，换装后下一次绘制立即读取新堆叠。附魔使用原生 `ItemStack.hasEffect()`；全部基础层完成后，对 `hasFoil(context)` 返回 true 的几何执行 entity glint。相同模型、采样姿态与骨骼绑定会合并闪光提交，避免基础层和覆盖层让同一几何重复累加；自定义局部覆盖层可返回 false，让主体几何负责闪光。

### 自定义附魔闪光

外观扩展可覆盖 `EquipmentRenderExtension.glint(context, glint)`，选择 `EquipmentGlint(texture, color, strength)`：纹理是包含扩展名的完整资源路径，颜色为 ARGB，强度必须有限且位于 `[0, 1]`。颜色的 alpha 进一步缩放强度；强度为零时不提交闪光。默认 `ARMOR` / `ITEM` 保留 Java 的对应纹理和 0.75 强度。纹理与颜色相乘，替换色相时应使用中性灰度纹理，直接给紫色纹理乘黄色不能得到金色。

此方法只在模型启用闪光且存在可绘制几何时调用，每个装备堆叠一次，按注册顺序接收前一个扩展的结果；必须返回非 null，不修改 GL 或游戏状态。它不会让未附魔的模型自动发光，也不会重算动画。基础 `render` 扩展不会在闪光阶段再次执行，纹理/发光适配器可保留默认实现。深度、滚动和混合规则继续由 RIC 管理，资源重载后重新绑定当前纹理。

以下是完整的客户端初始化示例；所属模组可在 `glint` 中查询自己的配置、附魔或同步状态。`slot() != null` 限定为穿戴护甲，挂件和手持/GUI 等物品视图保留之前的选择。

```java
import huix.glacier.util.Identifier;
import moddedmite.rustedironcore.api.model.JsonModelRenderType;
import moddedmite.rustedironcore.api.model.blockbench.BlockbenchTextureResolver;
import moddedmite.rustedironcore.api.model.equipment.EquipmentGlint;
import moddedmite.rustedironcore.api.model.equipment.EquipmentModelDraw;
import moddedmite.rustedironcore.api.model.equipment.EquipmentModels;
import moddedmite.rustedironcore.api.model.equipment.EquipmentRenderContext;
import moddedmite.rustedironcore.api.model.equipment.EquipmentRenderExtension;

public final class ArmorGlintSetup implements EquipmentRenderExtension {

    private static final EquipmentGlint GOLD = new EquipmentGlint(
            new Identifier("minecraft:textures/misc/enchanted_item_glint.png"), 0xFFFFD600, 0.5F);

    public static void register() {
        EquipmentModels.registerRenderExtension(new Identifier("example:armor_glint"), new ArmorGlintSetup());
    }

    @Override
    public void render(EquipmentRenderContext context, BlockbenchTextureResolver textures,
                       JsonModelRenderType material, int light, int color, EquipmentModelDraw next) {
        next.draw(textures, material, light, color);
    }

    @Override
    public EquipmentGlint glint(EquipmentRenderContext context, EquipmentGlint glint) {
        return context.slot() != null ? GOLD : glint;
    }
}
```

MITE 没有 Java 1.21.1 的护甲纹饰组件/锻造玩法。本接口提供纹理和几何叠层入口，纹饰的实际物品状态由所属模组提供，不伪造高版本组件或把缺失的游戏系统声称为已移植。

## 背包与饰品

客户端初始化时调用 `BackpackModels.register`，传入读取所属模组已同步装备槽的 `EquipmentStackProvider`，空槽返回 null。

```java
import huix.glacier.util.Identifier;
import moddedmite.rustedironcore.api.model.equipment.BlockbenchEquipmentModel;
import moddedmite.rustedironcore.api.model.equipment.EquipmentModels;
import moddedmite.rustedironcore.api.model.equipment.EquipmentStackProvider;
import moddedmite.rustedironcore.api.model.equipment.HumanoidPart;

import java.util.List;
import java.util.Map;

public final class BackpackModels {

    public static void register(EquipmentStackProvider stacks) {
        BlockbenchEquipmentModel backpack = new BlockbenchEquipmentModel(
                new Identifier("example:models/equipment/backpack.bbmodel"),
                Map.of("backpack", HumanoidPart.BODY));
        EquipmentModels.registerAttachment(
                new Identifier("example:backpack"), stacks, context -> List.of(backpack));
    }
}
```

`context.slot()` 对挂件为 null，全部绑定部件可见。可以用 head、body、左右手臂和左右腿绑定头饰、背包、手镯或腿部附件，跟随宿主实际姿态。挂件按注册顺序绘制，装备来源为空时不调用其模型选择器。显示条件（例如隐身时隐藏某饰品）由选择器返回空列表控制；默认装备与 Java 装备层一样独立于皮肤可见性。

## 武器与物品显示

在 `IJsonModelListener.onJsonModelRegister` 中注册。客户端初始化时通过 `Handlers.JsonModel.register(new WeaponModels(weapon))` 添加以下监听器，其中 `weapon` 是所属模组已注册的武器物品；已有监听器也可以直接合并回调内容。

```java
import huix.glacier.util.Identifier;
import moddedmite.rustedironcore.api.event.listener.IJsonModelListener;
import moddedmite.rustedironcore.api.model.JsonModelRegistry;
import moddedmite.rustedironcore.api.model.equipment.BlockbenchEquipmentModel;
import moddedmite.rustedironcore.api.model.equipment.EquipmentModels;
import net.minecraft.Item;

public final class WeaponModels implements IJsonModelListener {

    private final Item weapon;

    public WeaponModels(Item weapon) {
        this.weapon = weapon;
    }

    @Override
    public void onJsonModelRegister(JsonModelRegistry registry) {
        EquipmentModels.registerItem(
                registry, this.weapon, new Identifier("example:item/weapon"),
                new BlockbenchEquipmentModel(new Identifier("example:models/equipment/weapon.bbmodel")));
    }
}
```

`assets/example/models/item/weapon.json` 使用原始 Java 物品 display 变换，例如：

```json
{
  "parent": "builtin/entity",
  "display": {
    "thirdperson_righthand": {
      "rotation": [0, -90, 55],
      "translation": [0, 4, 0.5],
      "scale": [0.85, 0.85, 0.85]
    },
    "firstperson_righthand": {
      "rotation": [0, -90, 25],
      "translation": [1.13, 3.2, 1.13],
      "scale": [0.68, 0.68, 0.68]
    }
  }
}
```

JSON 的平移、旋转、缩放与模型中心位移由 RIC 应用一次，BB 几何保持自己的原始坐标。支持 GUI、ground、fixed、head、左右第一/第三人称上下文；左手遵守 `ItemTransform.apply` 的 X 位移与 Y/Z 旋转翻转，缺省左手 display 沿用右手定义。默认 MITE 只有右手主手流程；其他模组已有左手/头部绘制入口可使用 `JsonModernHeldItemRenderer` 传入对应上下文，RIC 不新增左手物品栏或操作系统。物品附魔用 item glint；旧版多 pass 调用不会重复绘制已经由本接口完整绘制的 builtin/entity 模型。

Java 1.21.1 原版不会在第一人称额外绘制整套穿戴护甲、背包或饰品。本 API 遵循该行为，第一人称武器仍沿用实际的挥手、使用、换手物品矩阵。

## 动画与验证

覆写 `pose(model, context)` 可返回独立 player/controller 的插值姿态，或在明确同步时按 `context.ageSeconds()` 纯采样动画。先采样模型自己的动画，再叠加宿主关节。渲染会因物品上下文或附魔再次执行，不能在此推进时钟、派发声音/粒子/命令。带副作用的动画仍由已有 `BlockbenchAnimationPlayer` 在宿主 tick 推进，并由所属模组同步起始时间、在卸载/换装时关闭；注册装备渲染器不代替这些生命周期。

实现核对固定到官方映射 Minecraft 1.21.1：`HumanoidArmorLayer.render/renderArmorPiece/setPartVisibility`、`HumanoidModel.copyPropertiesTo`、`AgeableListModel.renderToBuffer`、`ModelPart.translateAndRotate`、`ItemInHandLayer`、`CustomHeadLayer` 与 `ItemTransform.apply`。官方客户端 SHA-1 为 `30c73b1c5da787909b2f73340419fdf13b9def88`，映射为 `2244b6f072256667bcd9a73df124d6c58de77992`。BB 坐标换算参考 Blockbench `a9603c8f144de07ef2fad03102fe0ef648ff014e` 的 `js/formats/modded_entity.ts`。
