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
 * M1 分层门禁:按 Maven 模块边界判定「应用层不得依赖同域基础设施层」。
 *
 * <p><b>与 CleanModulesLayeredRulesTests 的分工</b>:后者用 {@code ..application..} /
 * {@code ..infrastructure..} 包谓词,只能覆盖「按规范命名包」的类;本类用类的来源模块判定,
 * 覆盖「包名跑偏但归属清楚」的类。两套并行点灯,交集之外才是真实盲区。
 *
 * <p><b>为什么必须有本类</b>:编码规范 §2.1 声明「分层靠 Maven 模块边界判定,不靠包名」,
 * 但 R1–R5 的实现全是包谓词,声明与实现不符,且已产生一处可复现的假绿——
 * {@code org.flowengine.crm.attendance.service.impl.AttendanceGroupApplicationServiceImpl}
 * 直连 {@code AttendanceGroupUserMapper} 与 {@code AttendanceGroupUserPO},
 * 因包名缺 {@code .application.} 段而不匹配 R4 的 {@code that()},
 * CRM 明明在白名单、规则明明启用、CI 明明绿,违规却活着。
 *
 * <p><b>为什么按 URI 里的 artifactId 判定</b>:ArchUnit 不给「类属于哪个 Maven 模块」的直接 API,
 * 但 {@code JavaClass.getSource()} 给出类的来源位置。reactor 内构建是
 * {@code …/flowengine-crm-application/target/classes/…},本地仓库 jar 是
 * {@code …/flowengine-crm-application/6.0.0/…},两种布局里 artifactId 都是独立路径段,
 * 因此一条子串判据即可覆盖。该假设由 {@link #module_attribution_must_resolve()} 钉住:
 * 换成 shaded 胖 jar 之类让归属静默失效的布局时,自检会先红,而不是让整套 M1 退化成假绿。
 *
 * <p><b>为什么只扫一次 {@code org.flowengine..}</b>:R4 每个域都要手写 application 与
 * infrastructure 所在的全部包子树,漏一个前缀规则就因看不到目标类而假绿——
 * 该文件的历史注释记录了 topology / vote / newscollect 三次因此留下的空扫面,
 * {@link ArchScanTargetIntegrityTests} 就是为它建的。本类改为「全命名空间扫一次 + 按模块归属分区」,
 * 前缀枚举这件事从结构上消失,不再有可漏的那个清单。
 *
 * <p><b>为什么用棘轮而不是白名单</b>:32 个域里 5 个有存量违规,若按 R4 的做法给它们挂
 * {@code @Disabled},门禁就永远只保护已经干净的部分,存量还能继续涨(oaproject 注释写 1542 条,
 * 模块维度实测 3000+,已无人对账)。棘轮把存量数冻结进 {@link #BASELINE_EDGES}:
 * 涨一条即红,降了必须同步改小基线,新域则从 0 起。于是「挡增量」不依赖有人记得解禁。
 */
class ModuleBoundaryRulesTests {

    /**
     * 全量扫描面。
     * 刻意不加 {@code DO_NOT_INCLUDE_JARS}:业务模块在 m2 以 jar 存在,
     * 加了会让 ArchUnit 跳过这些 jar、归属谓词命中 0 类,M1 全线假绿。
     */
    private static final JavaClasses ALL = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("org.flowengine..");

    /**
     * 各域「application 模块 → 同域 infrastructure 模块」的依赖边数基线。
     *
     * <p>未列出的域视为基线 0(严格守护)。新域接入时无需改动本表,只要它没有反向依赖就自然通过;
     * 一旦有反向依赖,必须在此登记存量,并在 {@code arch-debt.md} 的 M1 一节说明
     * 成因与解除条件——登记行为本身就是一次「我知道自己在欠债」的确认,
     * 这正是白名单缺失的那层约束。
     *
     * <p>数值由本测试在全量 {@code clean install} 后实测(见 {@link #edge_count_ratchet_holds()})；
     * 2026-12-07 复测后按只减不增原则收紧 oaproject 基线；2026-12-08 第八批 form 端口化后收紧至 269，
     * 同日第九批 formdata 领域接口化后 form 归零；同日第十三批 oaproject A2 端口化第 3~6 批完成后
     * oaproject 归零（2662 → 0），登记项已移除、转为严格守护。
     * 必须是新构建的字节码:同一份代码,旧 jar 下 im 测得 263、重建后 264,
     * 拿陈旧构件当基线会让门禁从第一天起就与 CI 对不上。
     *
     * <p>基线只能改小;要改大需附债务编号并说明理由。
     */
    private static final Map<String, Integer> BASELINE_EDGES = Map.ofEntries(
            // AD-007：2026-12-08 第十二批把 15 个 infrastructure 类型换成领域行接口与仓储端口，
            // 实测 270 → 0，登记项移除，转为「基线 0」严格守护。
            // oaproject 已于 2026-12-08 第十三批（A2 端口化第 3~6 批）实测归零，
            // 按只减不增移除登记项，转为「基线 0」严格守护：新增一条反向边即红。
            // workflow 基线按实测收紧：4415 → 4403。增量来自并行工作线重建构件后
            // 门禁读到新字节码，原值是旧 jar 快照；业务代码未动，只按只减不增同步数字。
            // 2026-12-12 加签/回退/委托纯规则归位 domain（072fd09b8）后实测 4403 → 4392（-11），
            // 应用层不再为纯规则保留部分基础设施引用；按只减不增同步收紧。
            // 2026-12-12 AD-002 第一批 TaskSignService 注入端口化（8945f363f）后实测 4392 → 4303（-89）：
            // FlowableEngineService/StepSignUserMapper/SysUserMapper/InstStepMapper 直连换 domain 端口。
            // 2026-12-12 AD-002 第二批（4cb3c5a2c）执行/转交/委托/回退四服务端口化后实测 4303 → 3960（-343）：
            // Gateway +13 方法、InstInfo/InstStepQuery/ProcessOperateLog/ForwardRecord/InstBack/InstCc 等端口。
            // 2026-12-12 AD-002 第三批（a4b63fe0d）TaskSupport/ProcessInstanceManagement/Urgency 三服务
            // 端口化后实测 3960 → 3748（-212）：Gateway historic 投影、WfUrgencyChangeLog 域模型/端口等。
            // 2026-12-12 AD-002 第四批（fe300e8b8）Operation/StepSettingDocLocator/BpmnStepNameResolver
            // 三服务端口化后实测 3748 → 3713（-35）。
            // 2026-12-12 AD-002 第五批（4e91bb66a）Purge/TaskQuery/ProcessDefinition
            // 三服务端口化后实测 3713 → 3376（-337）。
            // 2026-12-12 AD-002 第六批（109593bff）SubmitPostProcess/StartStep/ProcessInfo
            // 三服务端口化后实测 3376 → 2685（-691）。
            // 2026-12-12 AD-002 第七批（3d87460bc）TimingSubmit/Urge/WorkflowReport
            // 三服务端口化后实测 2685 → 2485（-200）。
            // 2026-12-12 AD-002 第八批（10fc78d2f）TaskNextStep/ProcessAdvanced/Model
            // 三服务端口化后实测 2485 → 2119（-366）。
            // 2026-12-12 wfapi1 M3 api 层瘦身（16afe7fae + ExternalConfig 保存路径端口化收编）：
            // TempSignUser 门面读侧收敛（-9）、DTO 落库转换收进适配器（-16  setter 边 +
            // saveConfigPo 吸收 -9、端口注入 +0），探针边明细差分定位后实测 2119 → 2101（-18）。
            // 2026-12-12 AD-002 第九批（wf10）ExternalUse/StepConfig/FlowableModelEditor
            // 三服务端口化（ExternalConfig/Model 新端口 + ProcInfo/InstInfo/OaVStep/网关扩展，
            // ProcInfo 补齐 7 界面配置列保整行读改写口径）后实测 2101 → 1861（-240）。
            // 2026-12-12 AD-002 第十批（wf11）Urge/TimingSubmit/ProcessTask 三服务
            // 端口化（f6d8a9358，TimingSubmit/ProcTask 新端口新模型 + TimingSubmitOpinion
            // 写入投影 + InstUrge/Opinion/网关扩展，同源 TimingSubmitTask 一并收口）
            // 后实测 1861 → 1655（-206）。
            // 2026-12-13 AD-002 第十一批（wf12）收藏双服务/自由流审批/两条发布链路/
            // 附加操作执行器六服务端口化（2cd2beb11..669809f51，全部复用既有端口：
            // InstFavorite/InstInfo/ProcessOperateLog 仓储 + FlowableEngineGateway，
            // 收藏 VO 换字段集差分=0 的 Full 版映射，toDomain updateTime 已修复解锁）
            // 后实测 1655 → 1592（-63）。
            // 2026-12-13 AD-002 第十二批（wf13）九服务端口化（步骤域三服务 +
            // 统计与表单五服务 + ProcessApplicationService，三新端口草稿/步骤操作配置/
            // 超时标记 + Category/InstInfo 既有端口扩展；ProcessApplicationService 的
            // TimingSubmitMapper 死注入经闭包核验删除）后实测 1592 → 1299（-293）。
            // 2026-12-13 AD-002 第十三批（wf14）三服务端口化（Lifecycle/Management/
            // ProcessOperation，c82c550d7：网关 EngineTask 投影 + InstInfo/InstBack/
            // InstUrge/InstCc/InstFavorite/WfSubscribe/InstRelatedData/InstTimingSubmit/
            // StepSignUser 九端口扩展）后实测 1299 → 969（-330）。ProcessOperationService
            // 的四段红线保留（意见评分写入、退回历史与抄送三查询走 WorkflowPOConverter
            // 的 PO 重载、会签人 insert 的 UUID 兜底不等价）不在本批收口。
            // 2026-12-13 AD-002 第十四批（wf15）StepDefinitionApplicationService 端口化
            // （WfStepDefinition 行模型 + WfStepDefinitionRepository 新端口，Mapper 注解 SQL
            // 线 10 调用点收口，既有 StepDefinitionRepository 绑另一映射线不可复用）后
            // 实测 969 → 878（-91）。
            // 2026-12-13 AD-002 第十五批（wf16）八服务意见链路改接端口（意见读写端口化 +
            // ProcessOperationService 退回历史/抄送 FromDomain 变体，未单独复测），
            // 同日第十六批（wf17，B 段收官）转换器/DTO 彻底收口：WorkflowPOConverter 全部
            // PO 版方法按引用闭包取证处置（生产零引用者删死代码、等价测试基准 8 组逐字平移
            // 测试作用域 WorkflowPoBaselineConverter）；OpinionFrontendConverter PO 版整体
            // 删除；ModelBusinessFieldConverter PO 写入下移测试基线；InstanceSelectorDTO /
            // ProcessInstanceStatisticsDTO 摘除 @AutoMapper(InstInfoPO)；ProcessInstanceDraftService
            // 全限定名直连 WorkflowModelMapper 改接 WorkflowModelRepository 端口。四模块
            // clean install 后字节码实测 878 → 0，登记项移除、转为「基线 0」严格守护。
            // workflow 已于 2026-12-13 第十六批实测归零，按只减不增移除登记项，转为严格守护。
            // 2026-12-09 im 归位：原本物理住在 flowengine-im-api、包名却是
            // org.flowengine.infrastructure.im.. 的 129 个基础设施实现类迁入
            // flowengine-im-infrastructure（包名不变），im-application 对它们的引用由此从
            // 「M1 看不见」变成「M1 计数」。实测 0 → 791，按棘轮纪律登记存量，
            // 成因与解除条件见 arch-debt.md 的 M1 章节；后续端口化批次只能把它改小。
            // 2026-12-09 R6-1：ImSecurityUtil 抽出 ImSecurityPort 领域端口，
            // im-application 35 个文件由注入基础设施实现改为注入端口，实测 791 → 627
            // （-164，纯类型替换，行为不变）。
            // 2026-12-09 R6-2：ImSseService / ImWebSocketSessionRegistry / ImMultiLevelCacheService /
            // ImTransportService / ImClusterPushBridge 五个 Bean 各抽出领域端口
            // （只含应用层实际调用、签名不含框架类型的方法子集），13 个 application 文件改注入端口，
            // 另删除 ImHotspotCacheService 中从未被调用的 multiLevelCacheService 字段，
            // 实测 627 → 555（-72）。
            // 2026-12-09 R6-4：ImRealtimePushService 抽出 ImRealtimePushPort（4 个方法），
            // 内嵌 record GroupPushResult 原样搬到 domain（ImGroupPushResult），
            // 10 个 application 文件改注入端口、2 个测试改 mock 端口，
            // 另删除 ImMqttService 中从未被调用的 realtimePushService 字段，实测 555 → 508（-47）。
            // 2026-12-09 R6-5：新增 ImGroupMemberCachePort / ImIdempotencyPort / ImDeviceKickPort /
            // ImDynamicConfigMonitorPort / ImMessageMonitorPort 五个端口，8 个 application 文件改注入端口
            // （含 ImMessageApplicationServiceImpl 原本用全限定名内联引用的两个类型），1 个测试改 mock 端口；
            // 另清理三处死引用（ImAutoReplyApplicationService / ImAutoWelcomeService 的 ImCacheService 字段、
            // FlowDataListenerService 的 ImMultiTerminalService 字段与构造器参数、
            // ImCustomListApplicationServiceImpl 未使用的 ImCustomListUserMapper import）。
            // 实测 508 → 446（-62）。
            // 2026-12-12 R6-6 端口化批次（6efa65de6）：ImDevicePresencePort/ImUserStatusPort/
            // ImStreamProducerPort/ImDynamicConfigPort 四端口 + buildSessionId 委托 domain，
            // 实测 446 → 401（-45），按只减不增同步收紧。
            // 2026-12-12 R6-7（fd7dbf92f）：ImAutoReply/ImAutoWelcomeWord/ImUserPublicKey 三端口，
            // 实测 401 → 336（-65），按只减不增同步收紧。
            // 2026-12-12 R6-8（753bbd44e）：核实无新可安全端口化项，删除死代码 ImCustomService
            // 及 2 个仅被其引用的 DTO（全仓零消费方核验），实测 336 → 251（-85）。
            // 2026-12-12 裁决修复批（cb187e3b6）：用户裁决 #8 全仓 FQN 闭包核验零消费方后
            // 删除 ImReplyEvaluationService 及其独占闭包（application 版 MessageRatingRequestDTO、
            // ImReplyContentMapper/XML/PO），纯删除无新增边，实测 251 → 208（-43）。
            // 2026-12-13 R6-9（41b9dcaac，三轮快照链 squash 收编）：端口底座
            // （ImWebTransportRuntimePort/ImWebTransportSessionPort/ImMonitoringOperationPort
            // 等新端口与 ImSyncRecordRepositoryImpl）+ 批次2 部分改接（含 infra config
            // 搬家类包一致修正）后实测 208 → 135（-73）。余 135 为批次3 未改接文件与
            // 运行时装配红线保留类，ImGroupQuickApp 半成品留分支续做。
            // 2026-12-13 R6-10 批次3 收口（e5f8c4d43）：ImGroupQuickApp 半成品收编补齐
            // 验证 + ImHotspotCacheService 端口化（死骨架端口按实际调用重写、适配器逐字
            // 委托），实测 135 → 48（-87）。余 48 边全部来自 5 个运行时装配/响应契约红线
            // 文件（ImWebSocketHandler/ImTransportController/ImMessageQueueService/
            // ImCloudSyncService/ImCloudSyncController，逐文件注释留证，arch-debt M1 im
            // 章节已登记解除条件）；非红线文件 infra import 已清零（12 文件命中均为
            // R6-3 搬家类，物理在 im-domain，M1 0 边）。
            Map.entry("im", 48));

    /** 仓库里全部 {@code flowengine-<domain>-application} 形态的四件套业务域 */
    private static final List<String> DOMAINS = List.of(
            "answer", "asset", "audit", "avue", "carousel", "community", "configuration", "crm", "dataquery",
            "exam", "filemanager", "form", "home", "hr", "im",
            "indicator", "note", "notice", "oaproject", "okr", "partner", "pm",
            "meeting", "monitor", "reservation", "studio", "super-form", "workai", "workflow");

    private static final String APP_PREFIX = "flowengine-";
    private static final String APP_SUFFIX = "-application";

    private static String appModule(String domain) {
        // monitor 是历史命名，application 模块为 flowengine-application-monitor（前后缀顺序与其他域相反）。
        // 特殊映射只为兼容既有模块名，不放松任何判定。
        if ("monitor".equals(domain)) {
            return "flowengine-application-monitor";
        }
        return APP_PREFIX + domain + APP_SUFFIX;
    }

    private static String infraModule(String domain) {
        return "flowengine-" + domain + "-infrastructure";
    }

    /**
     * 归属自检:模块维度谓词必须对每个域都命中类。
     *
     * <p>这条断言不检查架构,它检查「检查器有没有在工作」。空集上
     * {@code noClasses().that(...)} 判定通过,所以一旦 archtest/pom.xml 漏声明某域的 jar
     * 或某模块改名,{@link #edge_count_ratchet_holds()} 会把该域算成 0 条边而静默放行。
     * 让这种情况在这里先红,并直接指出该补哪个 artifact。
     */
    @Test
    @Tag("dev")
    @Tag("ci")
    @DisplayName("M1 归属自检:已登记域的 application/infrastructure 模块都必须真的命中类")
    void module_attribution_must_resolve() {
        List<String> empty = new ArrayList<>();
        for (String domain : DOMAINS) {
            long app = countInModule(appModule(domain));
            long infra = countInModule(infraModule(domain));
            if (app == 0 || infra == 0) {
                empty.add(String.format("%s: %s=%d 类, %s=%d 类",
                        domain, appModule(domain), app, infraModule(domain), infra));
            }
        }
        assertTrue(empty.isEmpty(),
                () -> "以下域的模块归属命中 0 个类,M1 会把它们当成「0 条反向依赖」放行(假绿)。两种可能都要排掉:\n"
                        + String.join("\n", empty)
                        + "\n  (1) flowengine-archtest/pom.xml 漏声明该 artifact —— 补依赖后重跑;"
                        + "\n  (2) 模块已改名或删除 —— 从 DOMAINS 中移除该域。"
                        + "\n不要通过禁用本自检来解决。");
    }

    /**
     * 覆盖自检:磁盘上每个 {@code flowengine-*-application} 模块都必须在 {@link #DOMAINS} 里。
     *
     * <p>防的是接入面的两个方向漏列:新增一个域却忘了加进 M1(反向依赖从诞生起就不受守护),
     * 以及删除/改名后基线表里留下死条目(R4 侧的 topology / vote / newscollect 各留下过一次)。
     * 以磁盘目录而非 pom 为事实来源,因为「模块存在」是「需要被守护」的充分条件,
     * 而 archtest 是否声明它正是本类要保证的结果,不能反过来当输入。
     */
    @Test
    @Tag("dev")
    @Tag("ci")
    @DisplayName("M1 覆盖自检:每个四件套域都必须登记,且登记项必须真实存在")
    void domain_registration_must_match_disk() {
        Set<String> onDisk = listApplicationModuleDomains();
        List<String> missing = onDisk.stream()
                .filter(d -> !DOMAINS.contains(d))
                .sorted().collect(Collectors.toList());
        List<String> stale = DOMAINS.stream()
                .filter(d -> !onDisk.contains(d))
                .sorted().collect(Collectors.toList());

        assertTrue(missing.isEmpty() && stale.isEmpty(),
                () -> "M1 域清单与仓库目录不一致:\n"
                        + (missing.isEmpty() ? "" : "  新增域未接入 M1(反向依赖不受守护): " + missing
                        + " —— 加进 DOMAINS,有存量则同时登记 BASELINE_EDGES 并在 arch-debt.md 挂账\n")
                        + (stale.isEmpty() ? "" : "  清单里的域在磁盘上已无 *-application 模块(死条目): " + stale
                        + " —— 从 DOMAINS 与 BASELINE_EDGES 中删除\n"));
    }

    /**
     * M1 棘轮:任何域「application 模块 → 同域 infrastructure 模块」的依赖边数不得高于基线。
     *
     * <p>计数走 {@code getDirectDependenciesFromSelf()},即字节码里的真实引用,
     * 因此源码没有 import 也能看到(静态通配、同包引用、Lombok/MapStruct 生成的构造器参数都在内)。
     * 汇总后一次性报出全部超标域,避免改一个跑一次。
     */
    @Test
    @Tag("dev")
    @Tag("ci")
    @DisplayName("M1:各域 application 模块对同域 infrastructure 模块的依赖边不得增长")
    void edge_count_ratchet_holds() {
        List<String> over = new ArrayList<>();
        List<String> under = new ArrayList<>();
        TreeMap<String, Long> measured = new TreeMap<>();

        for (String domain : DOMAINS) {
            long edges = countBackEdges(domain);
            measured.put(domain, edges);
            int baseline = BASELINE_EDGES.getOrDefault(domain, 0);
            if (edges > baseline) {
                over.add(String.format("  %-20s 基线 %d → 实测 %d (+%d)", domain, baseline, edges, edges - baseline));
            } else if (edges < baseline) {
                under.add(String.format("  %-20s 基线 %d → 实测 %d,请把基线改小", domain, baseline, edges));
            }
        }

        System.out.println("[M1] application→infrastructure 模块级依赖边实测: " + measured);

        assertTrue(under.isEmpty(),
                () -> "以下域的反向依赖已少于登记基线,基线未同步收紧(棘轮只许拧紧):\n"
                        + String.join("\n", under));
        assertTrue(over.isEmpty(),
                () -> "以下域的 application 模块新增了对同域 infrastructure 模块的依赖,违反编码规范 §2.1"
                        + "「分层靠 Maven 模块边界判定」:\n" + String.join("\n", over)
                        + "\n正确处置:应用层改为只依赖 domain 的 Repository/端口接口,"
                        + "持久化细节留在 infrastructure 模块内。"
                        + "\n禁止处置:调大基线、@Disabled、把类挪个包名来绕开模块归属判定。");
    }

    // ---------- 内部 ----------

    /** 一个域内 application 模块指向同域 infrastructure 模块的依赖边总数 */
    private static long countBackEdges(String domain) {
        String app = appModule(domain);
        String infra = infraModule(domain);
        return StreamSupport.stream(ALL.spliterator(), false)
                .filter(RulesCatalog.residesInModule(app))
                .mapToLong(c -> c.getDirectDependenciesFromSelf().stream()
                        .filter(d -> RulesCatalog.residesInModule(infra).test(d.getTargetClass()))
                        .count())
                .sum();
    }

    /**
     * 命中某 artifact 的类数。
     * 用 {@code JavaClass.getSource()} 判归属,不用 simple name 反查。
     */
    private static long countInModule(String artifactId) {
        return StreamSupport.stream(ALL.spliterator(), false)
                .filter(RulesCatalog.residesInModule(artifactId))
                .count();
    }

    /**
     * 从仓库目录推出全部四件套域名。
     * 与 {@link ArchScanTargetIntegrityTests} 同样的 user.dir 回退查找:surefire 通常在模块目录运行,
     * 此时模块的父目录才是仓库根。
     */
    private static Set<String> listApplicationModuleDomains() {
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
            Set<String> domains = names.stream()
                    .filter(name -> name.startsWith(APP_PREFIX) && name.endsWith(APP_SUFFIX)
                            // flowengine-application 这类遗留聚合模块前后缀重叠 1 个字符(11+12>22),
                            // 长度不够就说明中间没有域名,必须在看 endsWith 之后、截取之前挡掉
                            && name.length() >= APP_PREFIX.length() + APP_SUFFIX.length())
                    // 真正的四件套域还必须同时存在同名 -infrastructure,否则 M1 没有可比对的两端
                    .map(name -> name.substring(APP_PREFIX.length(), name.length() - APP_SUFFIX.length()))
                    .filter(domain -> names.contains(APP_PREFIX + domain + "-infrastructure"))
                    .collect(Collectors.toCollection(LinkedHashSet::new));
            // 历史命名：flowengine-application-monitor 对应 domain "monitor"，
            // 其基础设施模块是 flowengine-monitor-infrastructure。纳入后 M1 才能守护 monitor。
            if (names.contains("flowengine-application-monitor")
                    && names.contains("flowengine-monitor-infrastructure")) {
                domains.add("monitor");
            }
            return domains;
        } catch (IOException e) {
            throw new IllegalStateException("无法列仓库根目录:" + repoRoot
                    + "(M1 覆盖自检依赖它判断哪些域必须接入)", e);
        }
    }
}
