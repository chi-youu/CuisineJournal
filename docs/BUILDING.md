# 构建与测试

## 环境

JDK 17，JAVA_HOME 指向该 JDK；Gradle Wrapper 8.8。首次联网访问 Gradle、Forge、Mojang、
Maven Central 和 Modrinth Maven，不需要系统 Gradle、本地 libs/、相邻 CYS 工程或测试实例。

```powershell
.\gradlew.bat build
```

Linux/macOS：`bash ./gradlew build`。用户缓存目录遵循 GRADLE_USER_HOME。
ForgeGradle 6.0.54 与 MixinGradle 0.7.38 使用固定版本。

本工作区两个版本各自已有项目缓存；在目标工程根目录运行下列命令可复用它。先将 `JAVA_HOME` 指向本版 JDK。

```powershell
$env:GRADLE_USER_HOME = Join-Path $PWD '.gradle-user'
.\gradlew.bat --offline verifyProfileStorage
```

新机器首次构建时移除 `--offline`，以正常 HTTPS 下载 Wrapper 以及该任务的依赖。Wrapper 分发和 Maven 工件是两份缓存：已有依赖但缺少 Wrapper 时，离线启动仍会尝试下载 Gradle。如果报 `PKIX path building failed`，先确认构建实际使用的 JDK（`./gradlew --version`）和代理；若网络要求使用组织的 CA，请从管理员确认指纹后为这次构建配置信任库。下载超时与证书不受信是不同故障，不要关闭证书验证。

## 编译依赖

Modrinth Maven 坐标使用不可变版本 ID：

| 项目 | 版本 | 坐标 | 用途 |
| --- | --- | --- | --- |
| JEI | 15.49.0.188 | maven.modrinth:u6dRKJwZ:hVXQAD0D | 可选 API，compileOnly |
| Pufferfish's Skills | 0.19.2，1.20 Forge | maven.modrinth:hqQqvaa4:zfbPzmtb | 必需技能 API，重映射 |
| Pufferfish's Skills | 0.18.3，1.20 Forge | maven.modrinth:skills:eLDXb816 | 旧版回归专用，不参与正式编译或打包 |
| JEED | 1.20-2.2.6 | maven.modrinth:EO27GKs1:6zbEptBe | 可选 API，compileOnly |
| MixinExtras | 0.5.5 | io.github.llamalad7:mixinextras-forge:0.5.5 / mixinextras-common:0.5.5 | Maven Central，Forge运行库以Jar-in-Jar内嵌，common仅编译/测试 |

依赖从发布者下载，不提交或嵌套第三方 JAR。Skills 为自定义许可，JEED 保留所有权利，
JEI 为 MIT。编译使用不等于获得任意打包许可。

Youkai适配使用可选类名/反射，不直接引用宿主编译类型；已移除无必要的整份模组编译依赖。
其运行支持仍保留，宿主专项检查仍可通过已有实例目录执行。
农夫锅processCooking用MixinExtras方法包装，确保其他模组取消原方法后的扣料也进入记录收尾；需要0.5.5的Coerce支持。主jar任务经jarJar嵌入固定版本再重混淆，最终仍为build/libs/cuisinejournal-0.1.0.jar，保留manifest/refmap/许可；不要求玩家手动安装库，独立展示产物不内嵌此库。verifyPotCookingScope可用CUISINEJOURNAL_POT_MODS读取问题实例的农夫/自动厨师JAR，不启动游戏。

Skills运行范围为`[0.18.3,0.20)`；编译仍使用0.19.2。build会隔离两版classpath，分别运行同一组双树解析、路线互斥、点数/退款与存取测试，并对两版核对全部生产API及lambda方法句柄。
测试检查实际载入的版本，避免旧版回归误用编译版。旧版测试使用发布者slug别名区分ForgeGradle重映射输入，不改版本ID、不引入本地JAR依赖；不保证0.18.3之前或0.20及之后版本。
这些自动检查不等于整合包实机已验收；Skills客户端与服务端还须彼此匹配，整合包技能桥等附属也须满足其自身版本要求。

## 测试边界

verifySaturatedHealing核实际回血回调与可选Thirst发布字节码：CUISINEJOURNAL_THIRST_JAR指向ThirstWasReclaimed对应1.20.1 JAR时，执行其饱和/饥饿回血方法的环境类型替换夹具，不加载真实口渴能力或启动游戏。覆盖缺水阻断、延迟、重算量和耗竭退款；夹具通过不等于整个整合包已共装启动。FoodData.tick作用域依赖已有内嵌MixinExtras0.5.5，最终回血入口仍是必需注入。

build 运行 gradle/verification.gradle 的显式回归入口，并检查重混淆、refmap、正式产物内容与独立产物隔离。
纯 Java/ASM 检查不启动 Minecraft。可选宿主检查可指向已有目录：

```powershell
$env:CUISINEJOURNAL_COMPAT_MODS = 'E:/Minecraft/test-instance/mods'
.\gradlew.bat build
```

不指定时宿主专项明确跳过，不能写成兼容通过。个别测试另有 CUISINEJOURNAL_* JAR 参数，
以测试源码为准。调查工具生成的 build/ 证据不是基础构建前提。

可选宿主注入有契约预检，方法或调用点漂移时会明确警告并跳过对应适配，不意味着该版本完整支持。
另有通用共享目标冲突检查，识别第三方Overwrite与争用指令的Redirect后整组避让；原版/Forge和必需注入不降级。verifyOptionalMixinConflicts核所用Mixin库准备顺序与目标映射契约；CUISINEJOURNAL_CONFLICT_MODS可给实际冲突实例mods目录，读取直接及内嵌JAR作回归，不改实例或启动游戏。
CUISINEJOURNAL_LEGACY_MODS可给旧代宿主目录，核预期降级；新版检查不应因容错而被静默跳过。
CUISINEJOURNAL_CONNECTOR_JAR可指向问题实例的Connector JAR：verifyOptionalMixinConflicts读取内嵌fabric-mixin.jar，核对选中字段/生命周期，并在同目录核对农夫乐事锅与四个共享适配的保留策略。与CUISINEJOURNAL_CONFLICT_MODS分别设置，后者专门需要包含已知日酿重写的农场物语目录。类加载器隔离夹具额外执行真实SelectedTargetMixins读取代码，覆盖没有getMixins方法的实现；这些检查不启动游戏或认证真实出锅。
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
这验证不依赖旧项目输出或相邻文件。若要验证首次下载，再设置全新 GRADLE_USER_HOME；
复用已有依赖缓存的结果不能称为首次下载验证。不要默认关闭 TLS 校验，也不要提交代理密码或私钥。

产物在 build/libs/，源码提交不含成品 JAR；发行时另放 Releases。GitHub Actions 只构建，不发布。
