package org.flowengine.arch;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * M4：领域层框架无关性棘轮（ADR-0006）。
 *
 * <p><b>为什么要新增这个测试，而不是把 R1–R3 扩面</b>：既有领域纯净度规则有两处结构性漏洞，
 * 实测下来「门禁全绿」与「170 个领域类挂着 {@code @TableName}」同时成立。
 *
 * <ol>
 *   <li><b>判据错位</b>：R1/R2 用简单类名后缀（{@code haveSimpleNameNotEndingWith("PO")}）
 *       当「领域层不该有持久化对象」的代理指标。把 PO 命名为 {@code SystemConfig}
 *       （{@code flowengine-configuration-domain} 的实际情况，带
 *       {@code @TableName("sys_configuration")} 与 {@code import com.baomidou.mybatisplus.annotation.*}）
 *       就绕过了。改个类名即绕过 —— 这不是判据，是命名检查。
 *   <li><b>覆盖错位</b>：真正能拦住上述问题的 R3「领域层禁依赖 {@code com.baomidou..}」
 *       只给了 reservation / crm / partner 三个域，而这三个域的 {@code @TableName} 命中恰好是
 *       <b>0</b>。有违规的 13 个域没有该规则，有该规则的域没有违规。
 *       另外 {@link DomainPurityRulesTests} 的扫描面是
 *       {@code org.flowengine.home..}（13 个文件），占全部领域类的约 1%。
 * </ol>
 *
 * <p><b>本测试的判据</b>：按 ADR-0006 §1 的禁用组件表逐条判「依赖」而非「类名」，
 * 并按<b>来源 Maven 模块</b>确定归属（复用 {@link RulesCatalog#residesInModule}），
 * 与包名写法无关 —— 本仓库领域层包根存在多套写法，包谓词会漏扫。
 *
 * <p><b>计数口径</b>：违规<b>类数</b>，不是依赖边数。一个类挂 5 个 MyBatis-Plus 注解
 * 只算 1 个违规类，这样基线数字与「有多少个类要搬走」直接对应，便于排期。
 * 该值与源码 {@code grep} 的 import 行数不可换算（注解可能内联全限定名、
 * 也可能被 Lombok/MapStruct 生成的代码引用），两者都记在此处以防误读。
 *
 * <p><b>纪律</b>：与 M1/M2/M3 完全一致 —— 只减不增，降了必须同步把基线改小，
 * 新增一条即红；未列出的域视为基线 0（严格守护）。存量随 P5 领域模型深化批次逐域清零。
 *
 * <p>复现：{@code mvn -B -ntp -pl flowengine-archtest test -Dtest=DomainFrameworkPurityRatchetTests}
 * 打印实测并校验棘轮；加 {@code -Dpurity.measure=true} 只打印、跳过断言（用于回填基线）；
 * 加 {@code -Dpurity.detail=true} 打印每域违规类名前 10 个，供整改排期。
 */
class DomainFrameworkPurityRatchetTests {

    /**
     * 全量扫描面。刻意不加 {@code DO_NOT_INCLUDE_JARS}：
     * 业务模块在本地仓库以 jar 存在，加了会让归属谓词命中 0 类、违规数算成 0 而全线假绿。
     */
    private static final JavaClasses ALL = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("org.flowengine..");

    /** ADR-0006 §1 禁用组件表，按可判定的包前缀展开。 */
    private static final String[] FORBIDDEN_PACKAGES = {
            "com.baomidou..",
            "org.springframework.stereotype..",
            "org.springframework.transaction..",
            "org.flowable..",
            "javax.persistence..",
            "jakarta.persistence..",
            "org.flowengine.common.monitor.logging..",
            "lombok.extern.slf4j.."
    };

    /**
     * 各域「*-domain 模块中依赖了 ADR-0006 禁用组件的类数」基线。
     *
     * <p>数值由 {@code -Dpurity.measure=true} 在 2026-12-09 全量 {@code clean install} 之后
     * 字节码实测。建立时合计 281 个类；同日删除 form/formmarket 整条死代码（36 文件，
     * 簇外 FQN 引用为 0）后 form 由 21 降到 15，合计 275；同日删除 notice 死链（NoticeRepository/NoticeDomainService 等 7 文件）后 notice 由 5 降到 4，合计 274，基线同步收紧。
     * 2026-12-10 删除 community 零调用合同/题库栈后 community 9→8；同日 T5.4 去掉 domain 层
     * 全部 8 处 Spring stereotype（活着的三个改由 infrastructure 侧 @Bean 装配）后
     * community 8→7、note 8→7、studio 22→21，合计 270，基线同步收紧。
     * 2026-12-13 hr H1 批（M4 ADR-0006）剥离 10 个非考勤独立实体的 MP 注解
     * （域实体纯 POJO + infra 侧 PO + 全字段转换器，行为锁定测试剥离前后原样复跑全绿），
     * clean install 后字节码实测 hr 51→41，本批 -10，基线同步收紧；
     * 剩余 41 = 考勤 10（H5 冻结，T3.4 双主数据裁决未落）+ 非考勤 31（H2–H4 待后续波）。
     * 2026-12-13 hr H2 批（M4 ADR-0006，第二十波）再剥离 10 个非考勤独立实体的 MP 注解
     * （HrReminder/HrCertificate/HrChangeLog/HrCourse/HrTrainingPlan/HrHeadcount/
     * HrSocialEnrollment/HrTalent/HrRegularization/HrOffboarding，同 H1 三件套：
     * 域实体纯 POJO + infra 侧 PO + 全字段转换器，70 例行为锁定测试剥离前后原样复跑全绿），
     * clean install 后字节码实测 hr 41→31，本批 -10，基线同步收紧；
     * 剩余 31 = 考勤 10（H5 冻结，T3.4 双主数据裁决未落）+ 非考勤 21（H3–H4 待后续波）。
     * 2026-12-12 pm P1 批（M4 ADR-0006）剥离长尾 13 实体（Capacity/DocDir/DocVersion/Leave/
     * Program/ProjectType/Rate/Stage/Stakeholder/Tag/TaskDep/TaskUser/ViewConfig）的 MP 注解
     * （域实体纯 POJO + infra 侧 PO + 全字段转换器 + 13 仓储接口纯化，行为锁定测试原样复跑全绿），
     * clean install 后字节码实测 pm 70→44，本批 -26，基线同步收紧；
     * 剩余 44 = 实体注解 22 + 仓储接口 Wrapper/IPage 泄漏 22。
     * 2026-12-13 studio B1–B3 批（M4 ADR-0006，第二十四波）剥离全部 21 类：
     * B1 长尾 10 实体（03b45c1ad）、B2 协作簇 6 实体（6ccc115b1）、
     * B3 Page/Project/Event/Variable 4 实体 + StudioProjectRepository.selectPage
     * 端口 IPage→PageResult 纯化（e6cd6b652）。三件套口径同 pm P1（域纯 POJO +
     * infra PO 注解逐字承接 + 转换器字段差分=0，100 例往返等价测试锁定），
     * clean install 后字节码实测 studio 21→0，登记项移除转严格守护；
     * domain 侧 CollabEditLock 的 @Slf4j 为 Lombok 源保留注解，字节码仅生成
     * org.slf4j.Logger 字段依赖，不计入本表判据（与建立基线时同口径）。
     * 未列出的域基线为 0，即新增一条依赖即红。
     *
     * <p><b>为什么必须用字节码而不是源码 grep</b>：本表初稿照 {@code grep "@TableName"} 填，
     * 得到 172；实测是 281，差 109。三处偏差各有原因——
     * ① {@code grep} 只数了 {@code @TableName}，漏掉 spring stereotype/transaction、
     * Flowable、{@code @Slf4j} 等其余禁用项，oaproject(40) / community(9) / note(8)
     * 三个域因此完全没进表；② pm 实测 70 是 grep 值 35 的两倍
     * （{@code import com.baomidou} 的 70 个文件里有 Wrapper/IPage 等非注解依赖）；
     * ③ okr 的 1 个 {@code @TableName} 命中实测为 0（注解在编译期被内联或未形成依赖边）。
     * 这与 {@code arch-debt.md} R6-3 记录的是同一个教训：估算批次收益必须实测字节码。
     *
     * <p>这些数字是<b>待清零的存量</b>，不是许可。清零路径见工作清单 P5：
     * 纯 PO 物理迁入 infrastructure（包名沿用所属模块既有包根）、
     * 有行为的拆成领域类 + PO + 转换器。
     */
    private static final Map<String, Integer> BASELINE_FORBIDDEN_CLASSES = Map.ofEntries(
            // 2026-12-13 AD-0006 P2a/P2b 批（bed1f646d/9a65f0214）再剥 13 实体
            // （Comment/Attachment/Rule/Calendar/DailySnapshot + Activity/Baseline/
            // BaselineItem/BudgetItem/Document/Iteration/Notification/Recycle）后
            // measure 实测 44 → 18。
            // 2026-12-13 AD-0006 P3 批（本分支 ae0f4edde/8366b82cf）剥离六实体
            // （Change/CostRecord/Issue/Milestone/Risk/Worklog）MP 注解 + 配套
            // 仓储接口纯化（Wrapper/IPage 下沉适配器），四模块 clean test 566 例
            // 全绿后 measure 实测 18 → 6。余 6 = P4 Project/Member + P5 Task
            // 实体及配套仓储接口泄漏，按批次计划续做。
            Map.entry("pm", 6),
            Map.entry("oaproject", 40),
            // 2026-12-13 form F2/F3 批（796e3957c/a83e1a5cb）：死链簇删除 7 聚合 +
            // 三仓储端口 Wrapper 纯化，实测 15 → 5；F1 批（eab4d93a3）四实体剥离后
            // 实测 5 → 1。余 1 = AppQuickly（另一工作线正在做字段对库重构且其版仍带
            // 注解，单点让位缓收，其提交后立即补收转 0 并移除登记项）。
            Map.entry("hr", 31),
            Map.entry("exam", 15),
            // 2026-12-15 第二十五波 m4a 批：form AppQuickly 死注解剥离（f47b612e6，form 415 例
            // 全绿）与 im 九类聚合/实体剥离 + TopLeftCorner 端口 PageResult 纯化
            // （b83d322a5，im 325 例全绿），全仓 install 后 measure 实测 form=0、im=0，
            // 两登记项移除转严格守护。
            // 2026-12-15 第二十五波 m4b 批：avue(9) 七实体剥离+两分页端口纯化、
            // community(7) 七服务端口去 IPage 化、super-form(9) 七实体剥离+两分页
            // 端口纯化（dd15915b7/575062dc0/9bb9ed079），全仓 install 后 measure
            // 实测三域均为 0，登记项移除转严格守护。公式引擎冻结区零触碰。
            Map.entry("note", 7)
            // 2026-12-13 第二十波四小域批：notice(4)/carousel(2)/configuration(5)/
            // monitor(5) crm 模式剥离后 measure 实测全部为 0，登记项移除转严格守护
            // （ac2c122a1..4ccece852；monitor 余下 4 聚合为死注解纯剥离，WebSocket
            // 装配红线未触碰；四域 15 模块 clean test 416 例全绿）。
    );

    @Test
    @Tag("dev")
    @Tag("ci")
    @DisplayName("M4-precondition：每个登记域的 domain 模块必须真的进入扫描面（防假绿）")
    void domain_module_attribution_must_resolve() {
        List<String> unresolved = new ArrayList<>();
        for (String domain : domains()) {
            String artifact = domainModule(domain);
            if (countInModule(artifact) == 0) {
                unresolved.add(String.format("  %-20s 模块 %s 命中 0 个类", domain, artifact));
            }
        }
        assertTrue(unresolved.isEmpty(),
                () -> "以下域的 *-domain 模块在 classpath 上解析不到任何类，"
                        + "纯净度规则会被静默跳过（先在 flowengine-archtest/pom.xml 补依赖）：\n"
                        + String.join("\n", unresolved));
    }

    @Test
    @Tag("dev")
    @Tag("ci")
    @DisplayName("M4：领域层依赖 MyBatis-Plus / Spring stereotype 等禁用组件的类数不得增长")
    void domain_layer_framework_purity_ratchet_holds() {
        boolean measure = Boolean.getBoolean("purity.measure");
        boolean detail = Boolean.getBoolean("purity.detail");

        List<String> over = new ArrayList<>();
        List<String> under = new ArrayList<>();
        TreeMap<String, Integer> measured = new TreeMap<>();

        for (String domain : domains()) {
            Set<String> violating = violatingClasses(domain);
            measured.put(domain, violating.size());
            int baseline = BASELINE_FORBIDDEN_CLASSES.getOrDefault(domain, 0);
            if (violating.size() > baseline) {
                over.add(String.format("  %-20s 基线 %d → 实测 %d (+%d)",
                        domain, baseline, violating.size(), violating.size() - baseline));
            } else if (violating.size() < baseline) {
                under.add(String.format("  %-20s 基线 %d → 实测 %d，请把基线改小",
                        domain, baseline, violating.size()));
            }
            if (detail && !violating.isEmpty()) {
                System.out.println("[M4] " + domain + " 违规类（前 10）："
                        + violating.stream().limit(10).collect(Collectors.joining(", ")));
            }
        }

        System.out.println("[M4] 各域领域层违规类数实测: " + measured);
        System.out.println("[M4] 合计 " + measured.values().stream().mapToInt(Integer::intValue).sum()
                + " 个领域类依赖了 ADR-0006 禁用组件");

        if (measure) {
            System.out.println("[M4] measure 模式：跳过棘轮断言。以下为可直接回填 BASELINE_FORBIDDEN_CLASSES 的片段"
                    + "（只登记 >0 的键）：");
            measured.forEach((domain, count) -> {
                if (count > 0) {
                    System.out.println("            Map.entry(\"" + domain + "\", " + count + ")");
                }
            });
            return;
        }

        assertTrue(under.isEmpty(),
                () -> "以下域的领域层违规类数已少于登记基线，基线未同步收紧（棘轮只许拧紧）：\n"
                        + String.join("\n", under));
        assertTrue(over.isEmpty(),
                () -> "以下域的领域层新增了对 ADR-0006 禁用组件的依赖：\n"
                        + String.join("\n", over)
                        + "\n正确处置：纯 PO 迁入 *-infrastructure 模块；"
                        + "有领域行为的拆成领域类（留 domain，无框架注解）+ PO（迁 infra）+ 转换器。"
                        + "\n禁止处置：调大基线、@Disabled、把类改个名字来绕开判定、"
                        + "或把包名挪到规则看不到的位置（本规则按来源 Maven 模块判定，挪包名无效）。");
    }

    // ---------- 内部 ----------

    /** 某域 *-domain 模块里依赖了任一禁用组件的类名集合。 */
    private static Set<String> violatingClasses(String domain) {
        String artifact = domainModule(domain);
        return StreamSupport.stream(ALL.spliterator(), false)
                .filter(RulesCatalog.residesInModule(artifact))
                .filter(c -> c.getDirectDependenciesFromSelf().stream()
                        .anyMatch(d -> dependsOnForbidden(d.getTargetClass())))
                .map(c -> c.getName())
                .collect(Collectors.toCollection(TreeSet::new));
    }

    /**
     * 目标类是否落在禁用包内。
     * ArchUnit 的包名是点分全限定名，这里用前缀匹配而非其通配语法，
     * 因为判据是「目标类自身住在哪个包」，不涉及子包通配的歧义。
     */
    private static boolean dependsOnForbidden(com.tngtech.archunit.core.domain.JavaClass target) {
        String pkg = target.getPackageName();
        for (String forbidden : FORBIDDEN_PACKAGES) {
            String prefix = forbidden.replace("..", "");
            if (pkg.equals(prefix) || pkg.startsWith(prefix + ".")) {
                return true;
            }
        }
        return false;
    }

    private static long countInModule(String artifactId) {
        return StreamSupport.stream(ALL.spliterator(), false)
                .filter(RulesCatalog.residesInModule(artifactId))
                .count();
    }

    private static String domainModule(String domain) {
        return "flowengine-" + domain + "-domain";
    }

    /**
     * 从磁盘推出所有业务域的 *-domain 模块名。
     * surefire 通常在模块目录运行，故向上找含 pom.xml 且存在 flowengine-*-domain 目录的那一层。
     *
     * <p>刻意排除共享内核 {@code flowengine-domain}：它不是一个限界上下文，而是被 36 个模块依赖的
     * 公共领域层，其 MyBatis-Plus {@code IPage} 依赖是已知历史债（见 {@link DomainPurityRulesTests}
     * 的 R3 注释），与「某域的领域层混入 PO」是两类问题，清零路径也不同，故不进本表。
     */
    private static Set<String> domains() {
        String prefix = "flowengine-";
        String suffix = "-domain";
        int minLen = prefix.length() + suffix.length() + 1;
        Path root = repoRoot();
        try (Stream<Path> children = Files.list(root)) {
            return children
                    .filter(Files::isDirectory)
                    .map(p -> p.getFileName().toString())
                    .filter(n -> n.startsWith(prefix) && n.endsWith(suffix) && n.length() > minLen)
                    .map(n -> n.substring(prefix.length(), n.length() - suffix.length()))
                    .collect(Collectors.toCollection(TreeSet::new));
        } catch (IOException e) {
            throw new IllegalStateException("无法列出 *-domain 模块目录: " + root, e);
        }
    }

    private static Path repoRoot() {
        Path dir = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        for (Path p = dir; p != null; p = p.getParent()) {
            if (Files.isDirectory(p.resolve("flowengine-archtest")) && Files.exists(p.resolve("pom.xml"))) {
                return p;
            }
        }
        throw new IllegalStateException("从 " + dir + " 向上找不到仓库根目录");
    }
}