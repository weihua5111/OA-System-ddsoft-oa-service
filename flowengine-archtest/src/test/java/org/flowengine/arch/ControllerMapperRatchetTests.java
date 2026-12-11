package org.flowengine.arch;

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
 * M5 分层门禁:传统三层模块的 Controller 不得直连 Mapper
 * (20261207-模块架构形态统一性分析 §4.3(3) 门禁结构性缺口 / §六阶段 2)。
 *
 * <p><b>为什么需要本类</b>:app-admin / database / system 是单 jar 的传统三层模块,
 * 没有 domain/infrastructure 的 Maven 模块边界,R4/M1 的「应用层→基础设施层」判据
 * 对它们无从下手;此前这三个模块零规则覆盖(app-admin / database 甚至不在 archtest
 * classpath 上),「Controller 直连 Mapper」正是分析文档点名的 R4 靶子。
 *
 * <p><b>判据</b>:源 = 产自登记模块({@link RulesCatalog#residesInModule})且标注
 * {@code @RestController}/{@code @Controller}({@link RulesCatalog#isSpringController()});
 * 目标 = 项目内持久化 Mapper({@link RulesCatalog#isPersistenceMapper()},
 * 已排除 Jackson ObjectMapper 与 MapStruct 转换器两类同后缀的非持久化类型)。
 * 与 M1 一样按模块归属 + 字节码依赖边判定,不靠包名。
 *
 * <p><b>纪律</b>:与 M1/M2/M3/M4 完全一致——棘轮只减不增,降了必须同步改小基线,
 * 涨一条即红;未列出的模块视为基线 0(严格守护,直接跑 ArchUnit 规则)。
 *
 * <p><b>扫描完整性</b>:本类不用 importPackages 前缀清单(与 M1 同构),
 * 故不在 {@link ArchScanTargetIntegrityTests} 的 importAll 分组校验范围内;
 * 防假绿由 {@link #controller_scan_targets_must_resolve()} 承担——
 * 每个登记模块必须真的命中类、且命中至少一个 Controller,否则先红并指出该补哪个 artifact。
 *
 * <p>复现:{@code mvn -pl flowengine-archtest test -Dtest=ControllerMapperRatchetTests}
 * 打印实测并校验棘轮;加 {@code -Dm5.measure=true} 只打印、跳过断言(用于回填基线)。
 */
class ControllerMapperRatchetTests {

    /**
     * 全量扫描面。刻意不加 {@code DO_NOT_INCLUDE_JARS}:业务模块在 m2 以 jar 存在,
     * 加了会让归属谓词命中 0 类,M5 全线假绿(与 M1 同因)。
     */
    private static final JavaClasses ALL = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("org.flowengine..");

    /** 纳入 M5 守护的传统三层模块(单 jar,无四件套模块边界) */
    private static final List<String> MODULES = List.of(
            "flowengine-app-admin", "flowengine-database", "flowengine-system");

    /**
     * 各模块「Controller → 持久化 Mapper」的字节码依赖边数基线(棘轮:只许改小)。
     * 未列出的模块视为基线 0(严格守护)。改大必须说明理由并在 arch-debt.md 挂账。
     *
     * <p>数值由本测试实测回填(口径是 ArchUnit {@code getDirectDependenciesFromSelf()}
     * 的字节码依赖边,字段/构造器参数/方法调用各算一条,与源码 import 行数不可换算)。
     * 2026-12-12 首批实测(本地仓库当日 jar,与 worktree 源码同 commit):
     * app-admin 0(173 类/24 Controller)、database 0(65 类/6 Controller),
     * 两模块 Controller 均经 Service,基线 0 严格守护;
     * system 35 边(354 类/26 Controller),存量集中在 SysUserController /
     * SysRoleCompatController / MenuCompatController 三个历史兼容层 Controller,
     * 按实测冻结,后续 Service 化批次只能把它改小。
     */
    private static final Map<String, Integer> BASELINE_EDGES = Map.ofEntries(
            Map.entry("flowengine-system", 35));

    /**
     * 归属自检:每个登记模块必须真的命中类,且命中至少一个 Controller。
     * 空集上 noClasses 判定通过,漏声明 jar 会让 M5 把该模块算成 0 条边而静默放行,
     * 让这种情况在这里先红,并直接指出该补哪个 artifact。
     */
    @Test
    @Tag("dev")
    @Tag("ci")
    @DisplayName("M5 归属自检:登记模块必须真的命中类与 Controller(防假绿)")
    void controller_scan_targets_must_resolve() {
        List<String> empty = new ArrayList<>();
        for (String module : MODULES) {
            long classes = countInModule(module);
            long controllers = countControllersInModule(module);
            System.out.println("[M5] " + module + ": 扫描到 " + classes + " 类,其中 Controller " + controllers + " 个");
            if (classes == 0 || controllers == 0) {
                empty.add(String.format("%s: %d 类, %d 个 Controller", module, classes, controllers));
            }
        }
        assertTrue(empty.isEmpty(),
                () -> "以下模块命中 0 类或 0 个 Controller,M5 会把它们当成「0 条直连依赖」放行(假绿)。"
                        + "两种可能都要排掉:\n" + String.join("\n", empty)
                        + "\n  (1) flowengine-archtest/pom.xml 漏声明该 artifact —— 补依赖后重跑;"
                        + "\n  (2) 模块已改名或删除 —— 从 MODULES 中移除该模块。"
                        + "\n不要通过禁用本自检来解决。");
    }

    /**
     * M5 棘轮:任何登记模块「Controller → 持久化 Mapper」的依赖边数不得高于基线。
     * 基线为 0 的模块额外直接跑 ArchUnit 规则(严格守护,新增一条即红);
     * 有存量的模块按实测冻结,只减不增,实测低于基线同样红(必须同步改小)。
     */
    @Test
    @Tag("dev")
    @Tag("ci")
    @DisplayName("M5:传统三层模块 Controller 对 Mapper 的直连依赖边不得增长")
    void controller_mapper_edge_ratchet_holds() {
        List<String> over = new ArrayList<>();
        List<String> under = new ArrayList<>();
        TreeMap<String, Long> measured = new TreeMap<>();

        for (String module : MODULES) {
            long edges = countControllerMapperEdges(module);
            measured.put(module, edges);
            int baseline = BASELINE_EDGES.getOrDefault(module, 0);
            if (edges > baseline) {
                over.add(String.format("  %-25s 基线 %d → 实测 %d (+%d)", module, baseline, edges, edges - baseline));
            } else if (edges < baseline) {
                under.add(String.format("  %-25s 基线 %d → 实测 %d,请把基线改小", module, baseline, edges));
            }
        }

        System.out.println("[M5] Controller→Mapper 模块级依赖边实测: " + measured);

        if (Boolean.getBoolean("m5.measure")) {
            System.out.println("[M5] measure 模式:跳过棘轮断言,请把上表回填进 BASELINE_EDGES(仅登记 >0 的键)");
            return;
        }

        assertTrue(under.isEmpty(),
                () -> "以下模块的 Controller 直连依赖已少于登记基线,基线未同步收紧(棘轮只许拧紧):\n"
                        + String.join("\n", under));
        assertTrue(over.isEmpty(),
                () -> "以下模块的 Controller 新增了对 Mapper 的直连依赖,跳过 Service 层:\n"
                        + String.join("\n", over)
                        + "\n正确处置:Controller 改为调用 Service,数据访问留在 Service/Mapper 层。"
                        + "\n禁止处置:调大基线、@Disabled、把类挪个包名绕开注解判定。");

        // 基线为 0 的模块直接跑 ArchUnit 规则:让 RulesCatalog 里的 M5 规则真实生效,
        // 而不是只靠手工计数(编码规范 §2.2:规则是否生效看测试类里有没有调用)。
        for (String module : MODULES) {
            if (BASELINE_EDGES.getOrDefault(module, 0) == 0) {
                RulesCatalog.controllerShallNotDependOnMapperInModules(module).check(ALL);
            }
        }
    }

    // ---------- 内部 ----------

    /** 一个模块内 Controller 指向持久化 Mapper 的字节码依赖边总数 */
    private static long countControllerMapperEdges(String module) {
        return StreamSupport.stream(ALL.spliterator(), false)
                .filter(RulesCatalog.residesInModule(module))
                .filter(RulesCatalog.isSpringController())
                .mapToLong(c -> c.getDirectDependenciesFromSelf().stream()
                        .filter(d -> RulesCatalog.isPersistenceMapper().test(d.getTargetClass()))
                        .count())
                .sum();
    }

    private static long countInModule(String artifactId) {
        return StreamSupport.stream(ALL.spliterator(), false)
                .filter(RulesCatalog.residesInModule(artifactId))
                .count();
    }

    private static long countControllersInModule(String artifactId) {
        return StreamSupport.stream(ALL.spliterator(), false)
                .filter(RulesCatalog.residesInModule(artifactId))
                .filter(RulesCatalog.isSpringController())
                .count();
    }
}