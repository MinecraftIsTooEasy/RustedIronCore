# RIC API 文档

RIC 内置资源统一位于 `assets/ric/`，资源标识使用 `ric:路径`；Java 代码可通过 `RustedIronCore.RESOURCE_NAMESPACE` 获取该命名空间。模组加载 ID 仍是 `rusted_iron_core`，`fml.mod.json` 的依赖键保持不变。资源包覆盖内置闪光贴图时，例如使用 `assets/ric/textures/misc/enchanted_glint_item.png`；资源域由 RIC 在客户端初始化时自行注册，接入模组只注册自己的资源域。原常量 `MOD_ID_ABBR` 已更名为 `RESOURCE_NAMESPACE`，源码引用需同步更新。

- [窗口类型与药水注册](windows-and-potions.md)：按名称开窗、旧数字接口、窗口会话编号、容器同步及药水注册。
- [JSON 模型接入](json-models.md)：方块、物品模型与现代资源格式。
- [Blockbench / Animated Java 模型](blockbench-models.md)：模型、骨骼动画与自定义显示节点。
- [Java 装备模型与身体挂件](equipment-models.md)：BB 护甲、武器、背包、饰品及宿主骨骼附着。
- [通用数学类型](math.md)：不可变向量、四元数与矩阵，供姿态和模型等接口共同使用。
- [HUD API](hud-api.md)：消息、标题、快捷栏提示、Boss 血条与通知。
