package org.flowengine.arch;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * M3 分层门禁：按 Maven 模块边界判定「接口层 {@code *-api} 不得依赖 infrastructure 模块」。
 *
 * <p><b>为什么需要本类</b>：M1 的源模块是 {@code *-application}、M2 的源模块是
 * {@code *-application} 与 {@code flowengine-admin-api}，接口层 {@code *-api} 此前
 * 不在任何模块维度门禁的守护范围内。而本仓库确实存在「基础设施实现类物理住在 api 模块里」
 * 的形态（典型是 {@code flowengine-im-api} 下的 {@code org.flowengine.infrastructure.im..} 包），
 * M1 看不见这类跨模块打穿，只有按 api 模块归属判定才数得准。
 *
 * <p><b>判据与纪律</b>：与 M1/M2 完全一致——按类的来源 Maven 模块归属判定（不靠包名），
 * 棘轮只减不增、降了必须同步改小、涨一条即红。差别只在源模块换成 {@code flowengine-<domain>-api}。
 *
 * <p><b>为什么拆两张表</b>：同域与别域的整改路径不同。前者是本域分层没做干净
 * （该走领域端口），后者是接口层打穿到别人的持久层（该走共享端口或跨域契约），混在一张表里
 * 会让「降了」与「涨了」互相掩盖。
 *
 * <p><b>刻意不纳入 {@code flowengine-admin-api}</b>：它是上帝模块、没有同域 infrastructure，
 * 其对别域 infrastructure 的打穿已由 M2 以 {@code flowengine-admin-api=26} 单独守护，
 * 重复登记只会产生两份需要同步的基线。覆盖自检以「磁盘上必须同时存在同名 -infrastructure」
 * 为条件，天然把它排除在外。
 */
class ApiModuleBoundaryRulesTests {

    /**
     * 全量扫描面。
     * 刻意不加 {@code DO_NOT_INCLUDE_JARS}：业务模块在 m2 以 jar 存在，
     * 加了会让归属谓词命中 0 类，M3 全线假绿。
     */
    private static final JavaClasses ALL = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("org.flowengine..");

    /**
     * 各域「api 模块 → 同域 infrastructure 模块」的依赖边数基线（棘轮：只许改小）。
     * 未列出的域视为基线 0（严格守护）。改大必须附债务编号并在 arch-debt.md 的 M3 一节说明。
     *
     * <p>数值由本测试在 2026-12-09 实测回填（跑 {@code -Dm3.measure=true}），口径是 ArchUnit 字节码依赖边，
     * 与源码 import 行数不可换算（登记时 im-api 的类本身就住在 {@code org.flowengine.infrastructure.im..} 包下，
     * 源码里「import infrastructure」有相当一部分指向同模块内的类，只有按模块归属判定才数得准）。
     *
     * <p>2026-12-09 im 归位后 im-api 只剩 DTO/常量/领域接口（基础设施实现类全部迁往 im-infrastructure），
     * 实测 53 → 0，按只减不增移除登记项，转为「基线 0」严格守护：新增一条反向边即红。
     */
    private static final Map<String, Integer> BASELINE_SAME_DOMAIN = Map.ofEntries(
            // 2026-12-12 community 幂等端口化（588ba80a9）：4 控制器直注 CommunityIdempotentService
            // 改绑 CommunityIdempotentPort + api 死 PO 删除，实测 10 → 0，移除登记项转严格守护。
            // 2026-12-12 filemanager 控制器脱 infra（022530888）：3 控制器直连 Mapper 下沉
            // FeFileQueryService + FileManagerRepository 端口、2 死 import 删除，api/application
            // 移除 infra 依赖（server 显式装配，dependency:list 545 项不变），实测 22 → 0，
            // 移除登记项转严格守护。
            // 2026-12-12 FormTablePermissionController 瘦身（9ab1b4a62）：6 个方法的数据访问
            // 下沉应用层 + FormTablePermissionRepository 端口，form-api 移除 infra 依赖，
            // 实测 8 → 0，按只减不增移除登记项，转为「基线 0」严格守护。
            // 2026-12-12 oaproject 任务配置/自动化控制器脱 PO（7bf7743c9）：@RequestBody 改绑
            // api DTO（JSON 字段集/注解/双 Jackson 语义等价锁定），api→infra 降 test scope，
            // 实测 7 → 0，移除登记项转严格守护。
            // 2026-12-12 AD-002 第七批（3d87460bc）WorkflowReportQuery 迁 domain，
            // WorkflowReportController 换 import，实测 122 → 120（-2）。
            // 2026-12-12 wfapi1 api 层瘦身（16afe7fae）：8 控制器改绑 domain 端口/等价 DTO、
            // Sys*FacadeAdapter 归位 infra、死注入/死方法闭包核验清除、api→infra 降 test scope，
            // 实测 120 → 0，移除登记项转严格守护。M3 全 26 域归零。
    );

    /**
     * 各域「api 模块 → 别域 infrastructure 模块」的依赖边数基线（棘轮：只许改小）。
     * 未列出的域视为基线 0（严格守护）。接口层打穿到别域持久层从第一天起就应严格禁止。
     *
     * <p>2026-12-09 实测 26 个域全部为 0，故本表为空：新增一条即红。
     */
    private static final Map<String, Integer> BASELINE_CROSS_DOMAIN = Map.ofEntries();

    /** 仓库里全部四件套业务域（与 M1/M2 的清单保持一致） */
    private static final List<String> DOMAINS = List.of(
            "answer", "asset", "audit", "avue", "carousel", "community", "configuration", "crm", "dataquery",
            "exam", "filemanager", "form", "home", "hr", "im",
            "indicator", "note", "notice", "oaproject", "okr", "partner", "pm",
            "meeting", "monitor", "reservation", "studio", "super-form", "workai", "workflow");

    private static final String API_PREFIX = "flowengine-";
    private static final String API_SUFFIX = "-api";

    private static String apiModule(String domain) {
        // 四件套域的 api 模块命名统一为 flowengine-<domain>-api；
        // monitor 的历史命名只影响 application 模块（见 ModuleBoundaryRulesTests），api 侧无需特判。
        return API_PREFIX + domain + API_SUFFIX;
    }

    private static String infraModule(String domain) {
        return "flowengine-" + domain + "-infrastructure";
    }

    @Test
    @Tag("dev")
    @Tag("ci")
    @DisplayName("M3 归属自检：已登记域的 api 模块必须真的命中类")
    void api_module_attribution_must_resolve() {
        List<String> empty = new ArrayList<>();
        for (String domain : DOMAINS) {
            long api = countInModule(apiModule(domain));
            if (api == 0) {
                empty.add(apiModule(domain) + " 命中 0 类");
            }
        }
        assertTrue(empty.isEmpty(),
                () -> "以下 api 模块归属命中 0 个类，M3 会把它们当成「0 条反向依赖」放行（假绿）。\n"
                        + "两种可能都要排掉：(1) flowengine-archtest/pom.xml 漏声明该 artifact —— 补依赖后重跑；"
                        + "(2) 模块已改名或删除 —— 从 DOMAINS 中同步移除。\n不要通过禁用本自检来解决。\n"
                        + String.join("\n", empty));
    }

    @Test
    @Tag("dev")
    @Tag("ci")
    @DisplayName("M3 覆盖自检：每个四件套域的 api 模块都必须登记，且登记项必须真实存在")
    void api_module_registration_must_match_disk() {
        Set<String> onDisk = listApiModuleDomains();
        List<String> missing = onDisk.stream()
                .filter(d -> !DOMAINS.contains(d))
                .sorted().collect(Collectors.toList());
        List<String> stale = DOMAINS.stream()
                .filter(d -> !onDisk.contains(d))
                .sorted().collect(Collectors.toList());

        assertTrue(missing.isEmpty() && stale.isEmpty(),
                () -> "M3 域清单与仓库目录不一致：\n"
                        + (missing.isEmpty() ? "" : "  新增域的 api 模块未接入 M3（反向依赖不受守护）： " + missing
                        + " —— 加进 DOMAINS，有存量则同时登记基线并在 arch-debt.md 挂账\n")
                        + (stale.isEmpty() ? "" : "  清单里的域在磁盘上已无 *-api 模块（死条目）： " + stale
                        + " —— 从 DOMAINS 与两张基线表中删除\n"));
    }

    @Test
    @Tag("dev")
    @Tag("ci")
    @DisplayName("M3：各域 api 模块对 infrastructure 模块的依赖边不得增长（同域 + 别域）")
    void api_edge_ratchet_holds() {
        TreeMap<String, Long> same = new TreeMap<>();
        TreeMap<String, Long> cross = new TreeMap<>();
        List<String> over = new ArrayList<>();
        List<String> under = new ArrayList<>();

        for (String domain : DOMAINS) {
            long sameEdges = countEdges(apiModule(domain), domain, false);
            long crossEdges = countEdges(apiModule(domain), domain, true);
            same.put(domain, sameEdges);
            cross.put(domain, crossEdges);

            check(domain, "同域", sameEdges, BASELINE_SAME_DOMAIN.getOrDefault(domain, 0), over, under);
            check(domain, "别域", crossEdges, BASELINE_CROSS_DOMAIN.getOrDefault(domain, 0), over, under);
        }

        System.out.println("[M3] api→同域 infrastructure 依赖边实测: " + same);
        System.out.println("[M3] api→别域 infrastructure 依赖边实测: " + cross);

        if (Boolean.getBoolean("m3.detail")) {
            printDetail();
        }

        // 实测回填基线时用：只打印不判定（此时两张表通常还是空的）。
        if (Boolean.getBoolean("m3.measure")) {
            System.out.println("[M3] measure 模式：跳过棘轮断言。");
            return;
        }

        assertTrue(under.isEmpty(),
                () -> "以下域的 api 模块反向依赖已少于登记基线，基线未同步收紧（棘轮只许拧紧）：\n"
                        + String.join("\n", under));
        assertTrue(over.isEmpty(),
                () -> "以下域的 api 模块新增了对 infrastructure 模块的依赖：\n"
                        + String.join("\n", over)
                        + "\n正确处置：接口层只暴露 DTO 与领域端口，持久化细节留在 infrastructure 模块内。"
                        + "\n禁止处置：调大基线、@Disabled、把类挪个包名来绕开模块归属判定。");
    }

    // ---------- 内部 ----------

    private static void check(String domain, String label, long measured, int baseline,
                              List<String> over, List<String> under) {
        if (measured > baseline) {
            over.add(String.format("  [%s] %-20s 基线 %d → 实测 %d (+%d)",
                    label, domain, baseline, measured, measured - baseline));
        } else if (measured < baseline) {
            under.add(String.format("  [%s] %-20s 基线 %d → 实测 %d，请把基线改小",
                    label, domain, baseline, measured));
        }
    }

    /** 某 api 模块指向 infrastructure 模块的依赖边总数；cross=true 时只数别域。 */
    private static long countEdges(String apiArtifact, String domain, boolean cross) {
        DescribedPredicate<JavaClass> target = cross
                ? residesInOtherDomainInfrastructure(domain)
                : RulesCatalog.residesInModule(infraModule(domain));
        return StreamSupport.stream(ALL.spliterator(), false)
                .filter(RulesCatalog.residesInModule(apiArtifact))
                .mapToLong(c -> c.getDirectDependenciesFromSelf().stream()
                        .filter(d -> target.test(d.getTargetClass()))
                        .count())
                .sum();
    }

    /** 别域 infrastructure：命中任一非本域的 {@code flowengine-<domain>-infrastructure}。 */
    private static DescribedPredicate<JavaClass> residesInOtherDomainInfrastructure(String domain) {
        List<DescribedPredicate<JavaClass>> others = DOMAINS.stream()
                .filter(d -> !d.equals(domain))
                .map(d -> RulesCatalog.residesInModule(infraModule(d)))
                .collect(Collectors.toList());
        return new DescribedPredicate<JavaClass>("位于别域 infrastructure 模块") {
            @Override
            public boolean test(JavaClass javaClass) {
                for (DescribedPredicate<JavaClass> p : others) {
                    if (p.test(javaClass)) {
                        return true;
                    }
                }
                return false;
            }
        };
    }

    /** 命中某 artifact 的类数。用 {@code JavaClass.getSource()} 判归属，不用 simple name 反查。 */
    private static long countInModule(String artifactId) {
        return StreamSupport.stream(ALL.spliterator(), false)
                .filter(RulesCatalog.residesInModule(artifactId))
                .count();
    }

    /** 打印各域持有反向边最多的前 10 个 api 类，供整改排期用。 */
    private static void printDetail() {
        System.out.println("[M3] 明细：各域持有反向边的前 10 个 api 类");
        for (String domain : DOMAINS) {
            String api = apiModule(domain);
            List<String> rows = StreamSupport.stream(ALL.spliterator(), false)
                    .filter(RulesCatalog.residesInModule(api))
                    .map(c -> new Object[]{c, c.getDirectDependenciesFromSelf().stream()
                            .filter(d -> RulesCatalog.residesInModule(infraModule(domain))
                                    .test(d.getTargetClass()))
                            .count()})
                    .filter(a -> (Long) a[1] > 0)
                    .sorted((a, b) -> Long.compare((Long) b[1], (Long) a[1]))
                    .limit(10)
                    .map(a -> String.format("    %4d  %s", a[1], ((JavaClass) a[0]).getName()))
                    .collect(Collectors.toList());
            if (!rows.isEmpty()) {
                System.out.println("  " + api);
                rows.forEach(System.out::println);
            }
        }
    }

    /**
     * 从仓库目录推出全部四件套域名。
     * 与 M1 同样的 user.dir 回退查找：surefire 通常在模块目录运行，此时父目录才是仓库根。
     * 以「必须同时存在同名 -infrastructure」为条件，天然排除 flowengine-admin-api 这类无同域设施的模块。
     */
    private static Set<String> listApiModuleDomains() {
        Path repoRoot = Path.of(System.getProperty("user.dir"));
        if (!Files.isDirectory(repoRoot.resolve("flowengine-archtest"))) {
            Path parent = repoRoot.getParent();
            if (parent != null) {
                repoRoot = parent;
            }
        }
        try (Stream<Path> dirs = Files.list(repoRoot)) {
            List<String> names = dirs.filter(Files::isDirectory)
                    .map(p -> p.getFileName().toString())
                    .collect(Collectors.toList());
            return names.stream()
                    .filter(name -> name.startsWith(API_PREFIX) && name.endsWith(API_SUFFIX)
                            && name.length() >= API_PREFIX.length() + API_SUFFIX.length())
                    .map(name -> name.substring(API_PREFIX.length(), name.length() - API_SUFFIX.length()))
                    .filter(domain -> names.contains(API_PREFIX + domain + "-infrastructure"))
                    .collect(Collectors.toCollection(LinkedHashSet::new));
        } catch (IOException e) {
            throw new IllegalStateException("无法列出仓库根目录以校验 M3 覆盖面：" + repoRoot, e);
        }
    }
}
