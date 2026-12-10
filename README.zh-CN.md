# RustedIronCore

[English](README.md) | [API 中文文档](docs/zh-CN/README.md)

RustedIronCore（RIC）是面向 **Minecraft 1.6.4-MITE / FishModLoader** 的公共 API 库，提供玩法钩子、注册、网络、资源加载、渲染，以及适配到 MITE 的部分现代 Minecraft 能力。

示例面向 **1.6.2 API / Java 17**，当前使用 FML 3.4.2 构建。兼容 RIC JAR 与依赖模组一同安装，多人公共功能要求两端兼容构建。

**RE 能量仍为 WIP，接口和行为可能调整。**

## API 概览

| 类别 | 文档与能力 |
| --- | --- |
| 事件与玩法 | [Handlers、注册生命周期与完整 API 导航](docs/zh-CN/core/events-and-api-map.md)。 |
| JSON 模型 | [方块状态、物品/方块模型、显示、材质与动态贴图](docs/zh-CN/rendering/json-models.md)。 |
| Blockbench / Animated Java | [骨骼动画、Molang、粒子声音、显示节点与共享渲染](docs/zh-CN/rendering/blockbench-models.md)。 |
| 装备 | [武器、护甲和身体挂件](docs/zh-CN/rendering/equipment-models.md)，原生姿态、外观扩展。 |
| 窗口与药水 | [名称窗口、容器同步、药水 ID 检查](docs/zh-CN/gameplay/windows-and-potions.md)。 |
| HUD 与文本 | [标题、快捷栏提示、Boss 血条、Toast](docs/zh-CN/rendering/hud-api.md)，另见 [资源、声音、文本与命令](docs/zh-CN/core/resources-sound-and-text.md)。 |
| 成就与进度 | [原生成就事件/名称注册、JSON 条件、奖励和进度同步](docs/zh-CN/gameplay/advancements.md)。 |
| 查询与能量 | [能力查询、RE 能量（WIP）](docs/zh-CN/gameplay/lookup-and-energy.md)。 |
| 多方块 | [模板、旋转/镜像、校验与追踪](docs/zh-CN/gameplay/multiblocks.md)。 |
| 其他 | [网络与注册](docs/zh-CN/core/networking-and-registries.md)、[玩法/世界](docs/zh-CN/gameplay/gameplay-and-world.md)、[数学](docs/zh-CN/core/math.md)。 |

详细说明见 [目录](docs/zh-CN/README.md)，版本变化见 [更新日志](changeLog/更新日志.md)，方法契约见源码 Javadoc。

## 接入依赖

在已有 FML Loom 项目的 `build.gradle` 添加仓库和依赖：

```groovy
repositories {
    maven {
        url = uri("https://maven.limingzxc.top/repository/maven-public/")
    }
}

dependencies {
    implementation "org.moddedmite:rusted-iron-core:1.6.2"
}
```

把依赖合并到已有 `fml.mod.json`，不要覆盖其他内容：

```json
{
  "depends": {
    "rusted_iron_core": ">=1.6.2"
  }
}
```

选择包含所需 API 的已发布版本。未发布的本地源码可先在 RIC 执行 `gradlew.bat publishToMavenLocal`，依赖项目远程仓库前添加 `mavenLocal()`。

## 注册药水

保存为 `ExampleMod.java`，在已有 `entrypoints.main` 加入 `example.ExampleMod`。FML 两端执行公共初始化并注册一次：

```java
package example;

import moddedmite.rustedironcore.api.potion.Potions;
import moddedmite.rustedironcore.api.util.PotionExtend;
import net.fabricmc.api.ModInitializer;
import net.minecraft.Potion;
import net.minecraft.ResourceLocation;

public final class ExampleMod implements ModInitializer {

    public static Potion ward;

    @Override
    public void onInitialize() {
        ward = Potions.register(new ResourceLocation("example", "ward"),
                id -> new PotionExtend(id, false, 0x5070C0)
                        .setPotionName("effect.example.ward"));
    }
}
```

语言文件补翻译，具体效果由自己的 Potion 子类实现。自动分配检查占用，但存档/网络仍使用数字，两端与已有存档需保持映射一致。固定 ID 和兼容细节见 [药水文档](docs/zh-CN/gameplay/windows-and-potions.md)。

## 绑定模型

保存为 `ExampleClientModels.java`，物品构造后只在**客户端初始化**调用 `register(yourItem)`，独立服务器入口不引用此类：

```java
package example;

import moddedmite.rustedironcore.api.event.Handlers;
import moddedmite.rustedironcore.api.event.listener.IJsonModelListener;
import moddedmite.rustedironcore.api.model.JsonModelRegistry;
import net.minecraft.Item;

public final class ExampleClientModels {

    public static void register(Item item) {
        Handlers.JsonModel.register(new IJsonModelListener() {
            @Override
            public void onJsonModelRegister(JsonModelRegistry models) {
                models.registerItemModel(item, "example:item/device");
            }
        });
    }
}
```

模型位于 `assets/example/models/item/device.json`，贴图位于 `assets/example/textures/`。标准模型 ID 不含 `models/` 与 `.json`，BB 完整路径约定见其指南。注册只声明绑定，资源加载与重载由 RIC 负责。

## 职责与生命周期

- 内容和网络通道使用自己的命名空间。RIC 的加载 ID 是 `rusted_iron_core`，资源域 `ric` 由 RIC 自行注册。
- 公共定义两端注册，GUI/渲染仅客户端，遵守每个 API 的线程/初始化契约。
- 所属模组负责玩法、装备来源、保存和同步。第三方动画/贴图功能由提供该功能的模组适配。
- 装备 API 不新增饰品槽，JSON/BB 资源不自动补齐缺少的玩法，现代格式范围见各指南。

## 构建与许可

Windows 使用 Java 17 执行 `gradlew.bat build`，产物在 `build/libs/`。`gradlew.bat publishToMavenLocal` 供本地依赖使用。

RIC 采用 [MIT 许可](LICENSE)，模型运行时第三方说明见 [THIRD-PARTY.md](src/main/resources/assets/ric/runtime/THIRD-PARTY.md)，许可正文位于 `META-INF/licenses/`。
