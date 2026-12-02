# 构建与测试

## 环境

口渴回血回归：test中的SaturatedHealingRuntimeTest执行实际变换后的FoodData.tick，并用CUISINEJOURNAL_THIRST_JAR指定对应Thirst发布包，执行环境类型替换后的原生回血方法。该宿主JAR内容登记为test输入，切换版本会失效缓存；不是实际口渴能力或整包游戏启动。

本说明适用于本目录的Minecraft 1.21.1 NeoForge分支，不适用于并列1.20.1工程。
JDK 21，JAVA_HOME指向该JDK；Gradle Wrapper 9.2.1，ModDevGradle 2.0.148，NeoForge 21.1.264。
首次联网访问Gradle、NeoForge、Mojang、Maven Central和Modrinth Maven。

```powershell
.\gradlew.bat build
```

Linux/macOS：`bash ./gradlew build`。用户缓存目录遵循 GRADLE_USER_HOME。
源码编译编码保持UTF-8；本机中文路径的Java参数文件编码处理见下文。

项目级 `.gradle-user/` 缓存 Gradle 分发与仓库依赖。旧缓存可能仍保留历史下载的工件，但不会成为当前构建输入。常规 `build` 不读取游戏实例的 `mods` 目录，也不需要外部技能模组。
`verifyNeoHostContracts` 与 `auditPortHostContracts` 仅在显式提供 `-PneoHostMods=<mods目录>` 后读取宿主 JAR，并按 `gradle/neo-hosts.sha256` 校验清单中的文件。默认 `build` 不需要此宿主目录。

## 编译依赖

Modrinth Maven 坐标使用不可变版本 ID：

| 项目 | 版本 | 坐标 | 用途 |
| --- | --- | --- | --- |
| JEI | 19.69.0.457，1.21.1 | maven.modrinth:u6dRKJwZ:rsnYBmN3 | 可选API，compileOnly |
| JEED | 1.21目标发布ID 3dTukOBl | maven.modrinth:EO27GKs1:3dTukOBl | 可选API，compileOnly |

依赖从发布者下载，不提交或嵌套第三方 JAR。JEED 保留所有权利，JEI 为 MIT。编译使用不等于获得任意打包许可。

Youkai适配使用可选类名/反射，不直接引用宿主编译类型；已移除无必要的整份模组编译依赖。
其运行支持仍保留，宿主专项检查仍可通过已有实例目录执行。

技能系统由百味纪内置。`verifyBuiltinSkills` 运行 `SkillEngineTest`，覆盖双模式点数、升级、重置、属性加成与等级被动，不读取外部技能 JAR或宿主缓存。
客户端与服务端仍须使用匹配版本的百味纪。这些自动检查不等于整合包实机已验收。

## 测试边界

build运行`gradle/neoforge-verification.gradle`登记的回归任务与NeoForge JUnit，其中包含内置技能引擎测试及保留的营养钩子回归。独立产物由`gradle/interaction-artifacts.gradle`生成并检查类隔离、元数据和包内容。
普通 `build` 不需要实例目录。验收时不要设置 `-PportTestClasses`，以执行完整回归及产物检查。

真包专项通过 Gradle 属性指定只读 mods 目录（相对路径从工程根解析）：

```powershell
.\gradlew.bat verifyNeoHostContracts '-PneoHostMods=<mods目录>'
.\gradlew.bat auditPortHostContracts '-PneoHostMods=<mods目录>'
```

`verifyNeoHostBaseline` 可单独预检：按 `gradle/neo-hosts.sha256` 核对所选 1.21.1 NeoForge 真包；缺目录、缺文件或哈希不符即失败。清单只定义这组检查的输入，不是整包安装清单。允许额外 JAR，扫描实际目录；旧 Forge 私有快照不参与。专项在本地断言之外运行所选真包的类、方法、资源检查和方块食用途径扫描；不代表客户端、专服或玩法通过。食物专项读 Blockheads、Display Delight、Festive Delight、Undergarden Delight、Abnormals Delight、Vanilla Cookbook 和 Nature’s Delight 的实际类；旧 Forge 独有的水母、史莱姆、泰式研钵和饺子真包不计入这个基线。

`auditPortHostContracts` 是单独的全目录 ABI 审计，报告位于 `build/port-preparation/host-contracts.json`。任何 `absent-target` 或 `requires-port` 都使审计返回失败；已知缺失和保留的未迁移适配照实列出。仅打包可用 `.\gradlew.bat jar standaloneJar`，不能替代回归。

可选宿主注入有契约预检，方法或调用点漂移时会明确警告并跳过对应适配，不意味着该版本完整支持。
另有通用共享目标冲突检查，识别第三方Overwrite与争用指令的Redirect后整组避让；原版/Forge和必需注入不降级。verifyOptionalMixinConflicts核所用Mixin库准备顺序与目标映射契约；CUISINEJOURNAL_CONFLICT_MODS可给实际冲突实例mods目录，读取直接及内嵌JAR作回归，不改实例或启动游戏。
涉及注入/专服隔离的新改动必须再编译及启动验证，不能以源码语法检查代替。

## 干净副本

Python 3.10+ 与 Git 用于核对范围并复制干净源码：

```powershell
python tools/prepare_repository.py --report build/repository-preparation/report.json
python tools/prepare_repository.py --copy-to build/repository-preparation/clean-source
cd build/repository-preparation/clean-source
.\gradlew.bat build
```

工具只复制 Git 忽略规则允许的文件，不初始化原项目仓库、不暂存/提交/推送，不覆盖已存在副本。
这用于核对复制范围，不代表本NeoForge分支已完成无本机路径依赖的干净副本验证。首次下载验证另设全新GRADLE_USER_HOME；
复用已有依赖缓存的结果不能称为首次下载验证。不要默认关闭 TLS 校验，也不要提交代理密码或私钥。

产物在 `build/libs/`，主模组 `cuisinejournal-<mod_version>.jar` 无额外技能模组前置，Lychee 可选。独立 `food-interaction-recipes-<food_interaction_recipes_version>.jar` 需要 Lychee，不依赖百味纪或外部技能模组。两个版本号分别取自 `gradle.properties`。
主模组已带展示时不必再双装；当前两产物同装有限范围证据见迁移表。
源码不含成品JAR；构建不自动部署PCL、移动标签或发布。

## 本机 Windows 编码

本机Java21用GBK读取参数文件；Gradle以UTF-8写入中文路径时可能在JUnit执行前找不到GradleWorkerMain。
以下仅本次进程会话覆盖，不改系统环境或源码UTF-8编码：

```powershell
$env:JAVA_TOOL_OPTIONS = '-Dfile.encoding=GBK'
.\gradlew.bat build '-Dorg.gradle.jvmargs=-Xmx2G -Dfile.encoding=GBK' --continue --offline
```

首次缺依赖时不加--offline；离线仅用于依赖已完整缓存的环境。
定向JUnit可用-PportTestClasses=测试类名，完整构建必须去掉筛选。
后续游戏实机验收由用户执行，AI不主动运行runClient/runServer或Smoke游戏任务。
