package org.flowengine.arch;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * 领域层纯净度规则（ArchUnit 渐进路线的第一档）。
 *
 * <p>目标：拦截「领域层放置 Mapper / PO / MyBatis 依赖」这种最直接的腐化。
 * 一旦领域层开始携带持久化元数据，DDD 分层就名存实亡，
 * 单元测试也必须启动 MyBatis 上下文，回归测试周期被迫膨胀。
 *
 * <p>规则清单：
 * <ul>
 *   <li>R1：领域层类简单名不得以 {@code Mapper} 结尾（持久化实现应当下沉）</li>
 *   <li>R2：领域层类简单名不得以 {@code PO} 结尾（持久化对象应当下沉）</li>
 *   <li>R3：领域层类不得依赖 {@code com.baomidou..}（MyBatis-Plus 全家桶应远离领域）</li>
 * </ul>
 *
 * <p>范围：当前只扫 {@code org.flowengine.home..}，因为 home 模块已按 DDD 四层彻底重构，
 * 是渐进路线的最低阻力验证目标。其他模块（workflow / community / oaproject 等）
 * 整改完成后再扩展扫描面，避免 CI 长期红灯失去约束力。
 *
 * <p>实现要点：不走 {@code @AnalyzeClasses + @ArchTest 静态字段} 路线，
 * 该路线依赖 JUnit5 extension 自注册，在本项目 surefire 3.5.3 + JUnit6 组合下
 * 会静默不跑测试（没有 NoSuchMethodError，也没有 test report）。
 * 改用最朴素的 {@code @Test + ClassFileImporter + ArchRule.check} 三段式，
 * surefire 把它当普通 JUnit5 测试调用，没有扩展机制的隐患。
 *
 * <p>包名后缀：{@code importPackages("org.flowengine.home..")} 中的 {@code ..}
 * 是 ArchUnit 通配前缀，缺它则只匹配字面精确包，{@code org.flowengine.home.domain..*}
 * 全部漏掉，触发 {@code failed to check any classes} 假阳性失败。
 */
class DomainPurityRulesTests {

    // 仅扫描 home 模块,避免未整改模块污染 CI 信号
    private static final String SCAN_PACKAGE = "org.flowengine.home..";

    // 仅过滤 test classpath,因为 home 模块在 m2 仓库中以 jar 形式存在,
    // 加 DO_NOT_INCLUDE_JARS 会让 ArchUnit 跳过这些 jar,导致 importPackages 返回空集
    private static final ImportOption TESTS_ONLY_FILTER =
        ImportOption.Predefined.DO_NOT_INCLUDE_TESTS;

    // 静态缓存,三个 rule 复用一次扫描结果;ClassFileImporter 扫描是 IO 密集操作,
    // 一次性缓存把测试耗时从百毫秒级压到几十毫秒级
    private static final JavaClasses HOME_CLASSES = new ClassFileImporter()
        .withImportOption(TESTS_ONLY_FILTER)
        .importPackages(SCAN_PACKAGE);

    /**
     * R1：领域层不允许出现以 {@code Mapper} 结尾的类型。
     *
     * <p>命名后缀过滤是 ArchUnit「反向断言」常用手段——它没有「类不存在」
     * 谓词,但可以表达「这个包里的所有类都不该叫 X」,在 CI 上同样能挡住误用。
     */
    @Test
    @Tag("dev")
    @Tag("ci")
    void domain_layers_should_not_contain_Mapper_types() {
        ArchRule rule = classes()
            .that().resideInAPackage("..domain..")
            .should().haveSimpleNameNotEndingWith("Mapper")
            .as("领域层不应存在 Mapper 类型")
            .because("Mapper 是基础设施层持久化实现,应下沉到 infrastructure,领域层保持零数据访问");
        rule.check(HOME_CLASSES);
    }

    /**
     * R2：领域层不允许出现以 {@code PO} 结尾的类型。
     *
     * <p>PO（Persistence Object）承载数据库表映射，是基础设施的形态。
     * 领域层应用的是无框架注解的纯聚合根，与 PO 在语义上正交。
     */
    @Test
    @Tag("dev")
    @Tag("ci")
    void domain_layers_should_not_contain_PO_types() {
        ArchRule rule = classes()
            .that().resideInAPackage("..domain..")
            .should().haveSimpleNameNotEndingWith("PO")
            .as("领域层不应存在 PO 类型")
            .because("PO 是持久化对象,应留在 infrastructure;领域层使用无框架注解的纯领域模型");
        rule.check(HOME_CLASSES);
    }

    /**
     * R3：领域层禁止依赖 {@code com.baomidou..}（MyBatis-Plus）。
     *
     * <p>语义层与实现层混用的最大泄漏点就是 ORM 注解：
     * 一旦领域类出现 {@code @TableName} / {@code @TableField},单元测试就要起 SQL。
     * 共享层 {@code flowengine-domain} 因历史债仍在用 mybatis 的 {@code IPage},
     * 所以扫描前缀限定到 {@code org.flowengine.home..},隔离共享层的污染。
     */
    @Test
    @Tag("dev")
    @Tag("ci")
    void domain_layer_should_not_depend_on_mybatis_plus() {
        ArchRule rule = noClasses()
            .that().resideInAPackage("..domain..")
            .should().dependOnClassesThat().resideInAPackage("com.baomidou..")
            .as("领域层禁止依赖 MyBatis-Plus")
            .because("MyBatis 注解与 BaseMapper 会污染领域模型纯度,领域层应只依赖基础库");
        rule.check(HOME_CLASSES);
    }
}
