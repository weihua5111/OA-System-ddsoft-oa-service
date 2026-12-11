package org.flowengine.arch;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.syntax.elements.ClassesThat;
import com.tngtech.archunit.lang.syntax.elements.GivenClassesConjunction;

import java.util.regex.Pattern;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * ArchUnit 规则目录（R1-R5 参数化）。
 *
 * <p>门禁从「只扫 home」扩展到「全项目白名单」之后,各业务模块的物理包名并不统一
 * (实测存在三套模式,见 {@code docs/,因此规则本身
 * 刻意与包名解耦:依赖方向一律用子串谓词({@code ..application..} / {@code ..infrastructure..} /
 * {@code ..domain..})表达,扫描面则由调用方用 {@code importPackages} 的前缀控制。
 * 这样新增一个干净模块只需在测试类里补一组 importPackages 前缀,规则无需改动。
 *
 * <p>子串谓词举例:{@code ..application..} 会命中 {@code org.flowengine.home.application}、
 * {@code org.flowengine.application.carousel}、{@code org.flowengine.oaproject.meeting.application}
 * 三种写法 —— 正是这种与布局无关的特性,让一套规则能覆盖全部命名模式。
 */
public final class RulesCatalog {

    private RulesCatalog() {
    }

    /**
     * R1:领域层不得存在以 {@code Mapper} 结尾的类型。
     * 命名后缀过滤是 ArchUnit「反向断言」常用手段,在 CI 上能挡住持久化实现误入领域层。
     */
    public static ArchRule domainShallNotContainMapper() {
        return classes()
                .that().resideInAPackage("..domain..")
                .should().haveSimpleNameNotEndingWith("Mapper")
                .as("领域层不应存在 Mapper 类型")
                .because("Mapper 是基础设施层持久化实现,应下沉到 infrastructure,领域层保持零数据访问");
    }

    /**
     * R2:领域层不得存在以 {@code PO} 结尾的类型。
     * PO(Persistence Object)承载数据库表映射,是基础设施的形态,领域层应用纯聚合根。
     */
    public static ArchRule domainShallNotContainPO() {
        return classes()
                .that().resideInAPackage("..domain..")
                .should().haveSimpleNameNotEndingWith("PO")
                .as("领域层不应存在 PO 类型")
                .because("PO 是持久化对象,应留在 infrastructure;领域层使用无框架注解的纯领域模型");
    }

    /**
     * R3:领域层禁止依赖 {@code com.baomidou..}(MyBatis-Plus)。
     * 一旦领域类出现 {@code @TableName} / {@code BaseMapper},单元测试就要起 SQL 上下文。
     */
    public static ArchRule domainShallNotDependOnMybatisPlus() {
        return noClasses()
                .that().resideInAPackage("..domain..")
                .should().dependOnClassesThat().resideInAPackage("com.baomidou..")
                .as("领域层禁止依赖 MyBatis-Plus")
                .because("MyBatis 注解与 BaseMapper 会污染领域模型纯度,领域层应只依赖基础库");
    }

    /**
     * R4:application 层不得依赖 infrastructure 层(本仓库头号反向依赖红线)。
     * 应用层应面向 domain 的 Repository 端口,而非直接持有持久化实现类的 import。
     */
    public static ArchRule applicationShallNotDependOnInfrastructure() {
        return noClasses()
                .that().resideInAPackage("..application..")
                .should().dependOnClassesThat().resideInAPackage("..infrastructure..")
                .as("Application 依赖端口而非实现")
                .because("应用层应面向 domain 的 Repository 端口,基础设施负责适配实现");
    }

    /**
     * R4 分批开灯版(A0-2 策略「甲」)：按子包逐批点亮 application→infrastructure 红线。
     * <p>
     * 2026-10-13 新增。{@code applicationShallNotDependOnInfrastructure()} 一开就是
     * 7667 条依赖边 / 1599 个类(见整改清单 A0-1 实测),一次改完不现实,故按子包分批。
     * <p>
     * <b>本方法刻意与上面那条规则保持逐字一致，只把 {@code .that()} 的扫描范围收窄</b>——
     * 谓词、{@code should()}、{@code because()} 都不动。收窄范围是「减少一批要整改的类」，
     * 放宽谓词才是「把监考老师弄瞎」，两者性质完全不同，不可混为一谈。
     * <p>
     * 已知与文档不一致之处（以代码为准）：整改清单称「R4 谓词已带
     * {@code .areNotAnnotatedWith(CQRSQueryService)}，13 个类自动豁免」。实际上那条豁免在
     * {@link #cqrsQueryServiceExempt()} 这个<b>独立规则</b>里，而它当前在测试中是<b>注释掉的</b>；
     * 真正生效的 {@code applicationShallNotDependOnInfrastructure()} <b>不含</b>该豁免。
     * 因此本方法也不含豁免 —— 与实际生效规则对齐。第 1 批所涉三个包内无任何
     * {@code @CQRSQueryService} 类，故该差异对第 1 批的违规数无影响；后续批次若涉及
     * 已打注解的类，必须先确认是「按实际生效规则（无豁免）」还是「按文档意图（有豁免）」。
     *
     * @param applicationSubPackages 要单独开灯的 application 子包，末尾用 {@code ..} 表示含子包
     */
    public static ArchRule applicationShallNotDependOnInfrastructureIn(String... applicationSubPackages) {
        return noClasses()
                .that().resideInAnyPackage(applicationSubPackages)
                .should().dependOnClassesThat().resideInAPackage("..infrastructure..")
                .as("Application 子包依赖端口而非实现")
                .because("应用层应面向 domain 的 Repository 端口,基础设施负责适配实现");
    }

    /**
     * R4 分批开灯版·带类名排除（A0-2 第 6 批专用）：在
     * {@link #applicationShallNotDependOnInfrastructureIn(String...)} 基础上，把个别
     * 「大爆炸类」排除出本批扫描范围，留给后续批次单独处理。
     * <p>
     * 2026-10-14 新增。第 6 批范围是扁平的 {@code workflow.service} 包（131 个类），其中
     * {@code ProcessInfoApplicationService}（138 边）与 {@code TaskForwardService}（116 边）
     * 体量远超其他类；整改清单既定拆分为「第 6 批 = 非这两个类的部分，第 7 批 = 这两个类」。
     * ArchUnit 包谓词无法表达「包减类」，故用简单名前缀排除，排除清单<b>显式写死、逐条可审</b>：
     * 被排除类的违规并未消失，只是换个批次点灯（第 7 批的灯用不带排除的
     * {@link #applicationShallNotDependOnInfrastructureIn(String...)} 全覆盖，含这两个类）。
     * <p>
     * 这与「放宽谓词消灯」性质不同：{@code should()} / {@code because()} 与总规则逐字一致，
     * 排除的是<b>扫描范围</b>（本轮检查哪些类）而非<b>判定条件</b>（什么算违规），
     * 且被排除类在第 7 批必须转绿，不是永久豁免。
     *
     * @param applicationPackage    要开灯的 application 包（末尾 {@code ..} 表示含子包）
     * @param excludedNamePrefixes 本批排除的类简单名前缀（逐条写死，如 {@code "ProcessInfo"}）
     */
    public static ArchRule applicationShallNotDependOnInfrastructureInExcept(
            String applicationPackage, String... excludedNamePrefixes) {
        if (excludedNamePrefixes.length == 0) {
            return applicationShallNotDependOnInfrastructureIn(applicationPackage);
        }
        ClassesThat<GivenClassesConjunction> that =
                noClasses().that().resideInAPackage(applicationPackage).and();
        GivenClassesConjunction conjunction = that.haveSimpleNameNotStartingWith(excludedNamePrefixes[0]);
        for (int i = 1; i < excludedNamePrefixes.length; i++) {
            conjunction = conjunction.and().haveSimpleNameNotStartingWith(excludedNamePrefixes[i]);
        }
        return conjunction.should().dependOnClassesThat().resideInAPackage("..infrastructure..")
                .as("Application 子包依赖端口而非实现")
                .because("应用层应面向 domain 的 Repository 端口,基础设施负责适配实现");
    }

    /**
     * R5:接口层代码包不得依赖 infrastructure 层。
     * {@code apiSubPackages} 为该模块 api 实际暴露的代码路径(各模块不一:
     * home 用 {@code home.config} / {@code home.web},其余多用 {@code <domain>.web} /
     * {@code <domain>.api} / {@code <domain>.controller})。
     */
    public static ArchRule apiShallNotDependOnInfrastructure(String... apiSubPackages) {
        return noClasses()
                .that().resideInAnyPackage(apiSubPackages)
                .should().dependOnClassesThat().resideInAPackage("..infrastructure..")
                .as("api 模块代码包不应直连 infrastructure 实现")
                .because("接口层应只依赖 application 服务,基础设施细节对上层不可见");
    }

    /**
     * R6:CQRS 查询服务豁免规则。
     * 统计类和复杂查询类服务可以依赖 infrastructure 层，
     * 遵循 CQRS（Command Query Responsibility Segregation）架构模式。
     *
     * 开发时间：2026-09-05
     * 作者：chenweihua
     * 说明：查询侧直接用 Mapper 读数据是合理的，不需要强行套用 Repository 端口
     */
    public static ArchRule cqrsQueryServiceExempt() {
        return noClasses()
                .that().resideInAPackage("..application..")
                .and().areNotAnnotatedWith("org.flowengine.workflow.application.workflow.annotation.CQRSQueryService")
                .should().dependOnClassesThat().resideInAPackage("..infrastructure..")
                .as("非 CQRS 查询服务不应依赖 infrastructure 层")
                .because("CQRS 模式下，标记 @CQRSQueryService 的查询服务可以依赖 infrastructure 层");
    }

    /**
     * 模块归属判据:Maven 模块名在类文件来源 URI 中的两种合法形态。
     * <ul>
     *   <li>reactor 内构建: {@code file:/D:/…/flowengine-crm-application/target/classes/…}</li>
     *   <li>本地仓库 jar: {@code jar:file:/D:/repositoryRuoYi/org/flowengine/flowengine-crm-application/6.0.0/…}</li>
     * </ul>
     * 后缀只接受「直接跟分隔符」或「跟 -数字」,避免 {@code flowengine-crm-application} 误匹配
     * 同前缀的其他 artifactId。
     */
    private static String moduleUriPattern(String artifactId) {
        return "/" + Pattern.quote(artifactId) + "(/|-\\d)";
    }

    /**
     * M1 基础谓词:类是否产自指定 Maven 模块。
     *
     * <p>为什么要单独一条模块维度的判据:编码规范 §2.1 写的是「分层靠 Maven 模块边界判定,
     * 不靠包名」,而 R1–R5 全用 {@code ..application..} / {@code ..domain..} 这类包谓词实现,
     * 声明与实现并不一致。实际代价已经出现过一次:crm 域的
     * {@code org.flowengine.crm.attendance.service.impl.AttendanceGroupApplicationServiceImpl}
     * 直连 Mapper 与 PO,但包名里没有 {@code .application.} 段,已启用的 crm R4 规则看不见它,
     * 门禁报绿而违规仍然活着。包名是书写习惯,模块边界是 pom 里写死的事实,后者才是可靠判据。
     *
     * <p>本谓词不替代 R1–R5,而是与它们并行点灯:包谓词负责「已按规范命名的类」,
     * 模块谓词负责「命名跑偏但归属明确的类」,两者交集之外的部分才是真实盲区。
     *
     * @param artifactId Maven 模块的 artifactId,如 {@code flowengine-crm-application}
     */
    public static DescribedPredicate<JavaClass> residesInModule(String artifactId) {
        String regex = moduleUriPattern(artifactId);
        return new DescribedPredicate<JavaClass>("位于 Maven 模块 " + artifactId) {
            @Override
            public boolean test(JavaClass javaClass) {
                return javaClass.getSource()
                        .map(source -> source.getUri().toString())
                        .map(uri -> uri.contains(artifactId) && uri.matches("(?s).*" + regex + ".*"))
                        .orElse(false);
            }
        };
    }

    /**
     * M1:应用层模块不得依赖同域基础设施模块(按 artifactId 判定,与包名写法无关)。
     *
     * <p>与 R4 的差别只在 {@code that()} 的依据:R4 问「包名像不像应用层」,
     * M1 问「这个 class 是不是产自 *-application 模块」。后者不会因包名漂移而漏扫。
     *
     * <p>扫描面仍需调用方把两个模块的类都导入,否则目标侧看不到 infrastructure 类会假绿
     * ——和 R4 的注意事项同源,由 {@code ArchScanTargetIntegrityTests} 与
     * {@code ModuleBoundaryRulesTests.module_attribution_must_resolve()} 共同拦截。
     */
    public static ArchRule applicationModuleShallNotDependOnInfrastructureModule(
            String applicationArtifact, String infrastructureArtifact) {
        return noClasses()
                .that(residesInModule(applicationArtifact))
                .should().dependOnClassesThat(residesInModule(infrastructureArtifact))
                .as(applicationArtifact + " 模块不得依赖 " + infrastructureArtifact + " 模块")
                .because("分层归属应以 Maven 模块边界为判据,包名在本仓库存在三套写法,只用包谓词会漏扫命名跑偏的应用层类");
    }

    /**
     * M5 谓词:类是否是 Spring MVC 的 Controller(标注 {@code @RestController} 或 {@code @Controller})。
     * 用注解而不是 {@code ..controller..} 包谓词或类名后缀:传统三层模块里 Controller 的包名
     * 有 {@code web.controller} / {@code controller.system} / {@code menu.controller} 多种写法,
     * 注解是框架装配时真正认的判据,与包名书写习惯无关。
     */
    public static DescribedPredicate<JavaClass> isSpringController() {
        return new DescribedPredicate<JavaClass>("标注 @RestController 或 @Controller") {
            @Override
            public boolean test(JavaClass javaClass) {
                return javaClass.isAnnotatedWith("org.springframework.web.bind.annotation.RestController")
                        || javaClass.isAnnotatedWith("org.springframework.stereotype.Controller");
            }
        };
    }

    /**
     * M5 谓词:类是否是项目内的持久化 Mapper。
     *
     * <p>判据是「类名以 Mapper 结尾 + 住在 org.flowengine 命名空间 + 非 MapStruct 转换器」,
     * 三个条件缺一不可,都是实测踩出来的:
     * <ul>
     *   <li>只写后缀会命中 Jackson 的 {@code com.fasterxml.jackson.databind.ObjectMapper}
     *       (MenuCompatController 合法持有它),故必须限定项目命名空间;</li>
     *   <li>项目内还有 MapStruct-plus 生成的对象转换器也叫 {@code *Mapper}
     *       (如 system 的 {@code SysWebsocketConfigBoToSysWebsocketConfigMapper},
     *       标注 {@code org.mapstruct.Mapper}、继承 io.github.linpeilie.BaseMapper),
     *       它们是 DTO↔实体映射不是数据访问,故按注解排除。</li>
     * </ul>
     * MyBatis 侧的两种形态都能命中:标注 {@code org.apache.ibatis.annotations.Mapper} 的
     * (SysMenuMapper)与只继承 {@code BaseMapperPlus} 不打注解的(EcBookmarkMapper)。
     */
    public static DescribedPredicate<JavaClass> isPersistenceMapper() {
        return new DescribedPredicate<JavaClass>("项目内持久化 Mapper(类名以 Mapper 结尾,排除 MapStruct 转换器)") {
            @Override
            public boolean test(JavaClass javaClass) {
                return javaClass.getSimpleName().endsWith("Mapper")
                        && javaClass.getPackageName().startsWith("org.flowengine")
                        && !javaClass.isAnnotatedWith("org.mapstruct.Mapper");
            }
        };
    }

    /**
     * M5:传统三层模块的 Controller 不得直连 Mapper(20261207-模块架构形态统一性分析 §六阶段 2)。
     *
     * <p>app-admin / database / system 这类单 jar 三层模块没有 domain/infrastructure 的
     * 模块边界可用,R4/M1 的「应用层→基础设施层」判据对它们无从下手,此前零规则覆盖。
     * 但「Controller 跳过 Service 直接持有 Mapper」仍是可判定的跨层依赖:
     * 源按 {@link #residesInModule} + {@link #isSpringController()} 判定,
     * 目标按 {@link #isPersistenceMapper()} 判定,与包名写法无关。
     *
     * <p>存量以棘轮冻结(见 {@code ControllerMapperRatchetTests.BASELINE_EDGES}),
     * 本方法供基线为 0 的模块做严格 ArchUnit 校验;有存量的模块由棘轮计数守护,只减不增。
     *
     * @param moduleArtifacts 要守护的 Maven 模块 artifactId,如 {@code flowengine-app-admin}
     */
    public static ArchRule controllerShallNotDependOnMapperInModules(String... moduleArtifacts) {
        DescribedPredicate<JavaClass> scope = residesInModule(moduleArtifacts[0]);
        for (int i = 1; i < moduleArtifacts.length; i++) {
            scope = scope.or(residesInModule(moduleArtifacts[i]));
        }
        return noClasses()
                .that(scope)
                .and(isSpringController())
                .should().dependOnClassesThat(isPersistenceMapper())
                .as("Controller 不得直连 Mapper")
                .because("Controller 应经 Service 编排业务,直连 Mapper 是跳过业务层的跨层依赖,"
                        + "事务/校验/领域规则会被绕开;传统三层模块没有模块边界可判,按注解+依赖目标判定");
    }
}
