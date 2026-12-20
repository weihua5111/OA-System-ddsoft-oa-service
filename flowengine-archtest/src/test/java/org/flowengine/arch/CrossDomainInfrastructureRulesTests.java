package org.flowengine.arch;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * M2 跨域围栏:任一域的 application 模块不得依赖【其他域】的 infrastructure 模块。
 *
 * <p><b>与 M1 的分工</b>:M1 管「同域 application → 同域 infrastructure」反向依赖;
 * M2 管更恶劣的一类——应用层打穿到别的域的持久层(如 im-application → workflow-infrastructure)。
 * 两道围栏共用同一套「按 Maven 模块归属」判据({@link RulesCatalog#residesInModule}),共用同一套棘轮纪律:
 * 基线只减不增,减了必须同 commit 改小基线,涨一条即红。
 *
 * <p><b>登记键</b>为源模块归属:32 个四件套域的 application 模块,外加上帝模块 {@code flowengine-admin-api}
 * (它不是四件套域,但同样向别域 infrastructure 打穿,一并守护)。未列出的键视为基线 0(严格守护)。
 *
 * <p><b>刻意不覆盖</b>:对共享基础设施件(flowengine-infrastructure / business / monitor)的依赖,
 * 以及跨域 application→application 调用。这两类是否算债由 F1 阶段定,不混进 M2 判据。
 *
 * <p><b>基线来源</b>:2026-12-05 全量 {@code clean install} 后由本测试实测。必须是新构建的字节码——
 * 陈旧 jar 会让边数偏低(M1 javadoc 实录:同一份代码旧 jar 下 im 测 263、重建后 264),
 * 拿陈旧构件当基线会让门禁从第一天起就与 CI 对不上。
 */
class CrossDomainInfrastructureRulesTests {

    /**
     * 全量扫描面。刻意不加 {@code DO_NOT_INCLUDE_JARS}:业务模块在 m2 以 jar 存在,
     * 加了会让归属谓词命中 0 类,M2 全线假绿(与 M1 同因)。
     */
    private static final JavaClasses ALL = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("org.flowengine..");

    /**
     * 各源模块「application → 别域 infrastructure」依赖边数基线(棘轮:只许改小)。
     * 未列出的源模块视为基线 0。改大必须附债务编号并在 arch-debt.md 的 M2 一节说明。
     */
    private static final Map<String, Integer> BASELINE_EDGES = Map.ofEntries(
            // 2026-12-05 全量 clean install 后实测回填;仅登记 >0 的键。
            // 2026-12-08 第九批 avue 领域接口化后对 form infrastructure 的边归零,移除该键。
            // 2026-12-08 第十批流程通知桥改走共享用户域端口,im-application 对 workflow infra 的边归零,移除该键。
            Map.entry("flowengine-admin-api", 26)
    );

    private static final List<String> DOMAINS = List.of(
            "answer", "asset", "avue", "carousel", "community", "configuration", "crm", "dataquery",
            "exam", "filemanager", "form", "home", "hr", "im",
            "indicator", "note", "notice", "oaproject", "okr", "partner", "pm",
            "meeting", "monitor", "reservation", "studio", "super-form", "workai", "workflow");

    private static final String ADMIN_SOURCE = "flowengine-admin-api";

    private static String appModule(String domain) {
        // monitor 是历史命名，application 模块为 flowengine-application-monitor。
        if ("monitor".equals(domain)) {
            return "flowengine-application-monitor";
        }
        return "flowengine-" + domain + "-application";
    }

    private static String infraModule(String domain) {
        return "flowengine-" + domain + "-infrastructure";
    }

    @Test
    @Tag("dev")
    @Tag("ci")
    @DisplayName("M2 归属自检:已登记域 application 与 admin-api 必须真的命中类")
    void module_attribution_must_resolve() {
        List<String> empty = new ArrayList<>();
        for (String domain : DOMAINS) {
            long app = countInModule(appModule(domain));
            if (app == 0) {
                empty.add(appModule(domain) + " 命中 0 类");
            }
        }
        if (countInModule(ADMIN_SOURCE) == 0) {
            empty.add(ADMIN_SOURCE + " 命中 0 类");
        }
        assertTrue(empty.isEmpty(),
                () -> "以下源模块归属命中 0 个类,M2 会把它们当成「0 条跨域反向依赖」放行(假绿)。\n"
                        + "两种可能都要排掉:(1) flowengine-archtest/pom.xml 漏声明该 artifact —— 补依赖后重跑;"
                        + "(2) 模块已改名或删除 —— 从 DOMAINS 中同步移除。\n不要通过禁用本自检来解决。\n"
                        + String.join("\n", empty));
    }

    @Test
    @Tag("dev")
    @Tag("ci")
    @DisplayName("M2:各域 application 模块对别域 infrastructure 模块的依赖边不得增长")
    void cross_domain_edge_ratchet_holds() {
        TreeMap<String, Long> measured = new TreeMap<>();
        List<String> over = new ArrayList<>();
        List<String> under = new ArrayList<>();

        for (String domain : DOMAINS) {
            long edges = countCrossEdges(appModule(domain), domain);
            measured.put(appModule(domain), edges);
            checkRatchet(appModule(domain), edges, over, under);
        }
        long adminEdges = countCrossEdges(ADMIN_SOURCE, null);
        measured.put(ADMIN_SOURCE, adminEdges);
        checkRatchet(ADMIN_SOURCE, adminEdges, over, under);

        System.out.println("[M2] application→别域 infrastructure 依赖边实测: " + measured);

        if (Boolean.getBoolean("m2.measure")) {
            System.out.println("[M2] measure 模式:跳过棘轮断言,请把上表回填进 BASELINE_EDGES(仅登记 >0 的键)");
            return;
        }
        assertTrue(under.isEmpty(),
                () -> "以下源模块的跨域反向依赖已少于登记基线,基线未同步收紧(棘轮只许拧紧):\n"
                        + String.join("\n", under));
        assertTrue(over.isEmpty(),
                () -> "以下源模块新增了对别域 infrastructure 模块的依赖(打穿别域持久层):\n"
                        + String.join("\n", over)
                        + "\n正确处置:改为依赖别域暴露的 api/domain 端口,或经防腐层适配;"
                        + "\n禁止处置:调大基线、@Disabled、把类挪个包名绕开模块归属判定。");
    }

    private static void checkRatchet(String source, long edges, List<String> over, List<String> under) {
        int baseline = BASELINE_EDGES.getOrDefault(source, 0);
        if (edges > baseline) {
            over.add(String.format("  %-45s 基线 %d → 实测 %d (+%d)", source, baseline, edges, edges - baseline));
        } else if (edges < baseline) {
            under.add(String.format("  %-45s 基线 %d → 实测 %d,请把基线改小", source, baseline, edges));
        }
    }

    /** 源模块的类指向【别域】infrastructure 模块的字节码依赖边总数;ownDomain 为 null 表示全部域都是"别域" */
    private static long countCrossEdges(String sourceArtifact, String ownDomain) {
        return StreamSupport.stream(ALL.spliterator(), false)
                .filter(RulesCatalog.residesInModule(sourceArtifact))
                .mapToLong(c -> c.getDirectDependenciesFromSelf().stream()
                        .filter(d -> isForeignInfra(d.getTargetClass(), ownDomain))
                        .count())
                .sum();
    }

    private static boolean isForeignInfra(JavaClass target, String ownDomain) {
        for (String domain : DOMAINS) {
            if (domain.equals(ownDomain)) {
                continue;
            }
            if (RulesCatalog.residesInModule(infraModule(domain)).test(target)) {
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
}
