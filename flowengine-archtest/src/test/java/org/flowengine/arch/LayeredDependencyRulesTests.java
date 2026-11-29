package org.flowengine.arch;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * 分层依赖方向规则（ArchUnit 渐进路线的第二档）。
 *
 * <p>目标：拦截「应用层 / 接口层反向依赖基础设施实现」。
 * 反向依赖意味着业务编排层绕过领域层端口直接耦合持久化实现,
 * 破坏 DDD 分层价值,单元测试被迫必须启动 MyBatis 上下文。
 *
 * <p>规则清单：
 * <ul>
 *   <li>R4：{@code ..application..} 不得依赖 {@code ..infrastructure..}</li>
 *   <li>R5：{@code ..api..}（限定到 home 命名空间内）不得依赖 {@code ..infrastructure..}</li>
 * </ul>
 *
 * <p>范围：与 {@link DomainPurityRulesTests} 一致,仅扫 {@code org.flowengine.home..}。
 * home 模块在 Plan B 整改后,application / api 已全部改用领域层 Repository 端口,
 * 这两条规则在 home 模块应当全绿,可作为其他模块整改后的对照基准。
 *
 * <p>实现要点：本类不复用 DomainPurityRulesTests 的扫描缓存,
 * 因为 JUnit5 测试隔离要求测试类之间不应共享可变状态,
 * 而且扫描结果本身在 JVM 进程内只产生一次,跨类重扫无明显开销。
 */
class LayeredDependencyRulesTests {

    // 同 DomainPurityRulesTests 的扫描策略:.. 后缀确保子包被全量导入
    private static final String SCAN_PACKAGE = "org.flowengine.home..";

    // 关键约束:不能加 DO_NOT_INCLUDE_JARS。home 模块以 jar 形式存在于 m2 仓库,
    // 一旦加该选项,ArchUnit 会跳过这些 jar,导入规模为 0,所有 rule 触发
    // "failed to check any classes" 假阳性
    private static final ImportOption TESTS_ONLY_FILTER =
        ImportOption.Predefined.DO_NOT_INCLUDE_TESTS;

    private static final JavaClasses HOME_CLASSES = new ClassFileImporter()
        .withImportOption(TESTS_ONLY_FILTER)
        .importPackages(SCAN_PACKAGE);

    /**
     * R4:application 层不得依赖 infrastructure 层。
     *
     * <p>应用层编排业务流程,应当只面向领域层的 Repository 端口;
     * 具体实现由 Spring 容器按 {@code @Autowired} 接口注入,
     * 业务编排代码不持有具体实现类的 import。
     */
    @Test
    @Tag("dev")
    @Tag("ci")
    void application_layer_should_not_depend_on_infrastructure() {
        ArchRule rule = noClasses()
            .that().resideInAPackage("..application..")
            .should().dependOnClassesThat().resideInAPackage("..infrastructure..")
            .as("Application 依赖端口而非实现")
            .because("应用层应面向 domain 的 Repository 端口,基础设施负责适配实现");
        rule.check(HOME_CLASSES);
    }

    /**
     * R5:api 层不得依赖 infrastructure 层。
     *
     * <p>接口层是面向外部的契约边界,基础设施细节(PO / Mapper / MapperXml)对上层
     * 不应可见,否则接口层失去「契约」价值。
     *
     * <p>注意一点约束特异性:本项目 home-api 模块的代码物理上属于
     * {@code org.flowengine.home} 命名空间,但它没有用 {@code org.flowengine.home.api.*} 路径,
     * 而是分散在 {@code home.config.*}(自动装配入口)与 {@code home.web.*}(HTTP 入口)两个子包。
     * 因此这里用 {@code or()} 复合谓词精确锁定 home-api 模块实际暴露的代码路径,
     * 比 {@code resideInAPackage("..api..")} 更紧贴代码组织,避免空匹配假阳性。
     *
     * <p>Spring 容器为拾取 Mapper 与 Repository 实现,api 模块的 pom
     * 声明了 {@code flowengine-home-infrastructure} 的运行时依赖——这是允许的;
     * 本规则检查的是 Java 源码 import,不约束 pom 运行时依赖。
     */
    @Test
    @Tag("dev")
    @Tag("ci")
    void api_layer_should_not_depend_on_infrastructure() {
        ArchRule rule = noClasses()
            .that().resideInAPackage("org.flowengine.home.config..")
            .or().resideInAPackage("org.flowengine.home.web..")
            .should().dependOnClassesThat().resideInAPackage("..home.infrastructure..")
            .as("home-api 模块代码包不应直连 home-infrastructure 实现")
            .because("接口层应只依赖 application 服务,基础设施细节对上层不可见");
        rule.check(HOME_CLASSES);
    }
}
