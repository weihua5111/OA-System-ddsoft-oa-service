package org.flowengine.arch;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 架构门禁自检：确保「被扫描的模块」在 pom 里真的声明了依赖。
 *
 * <p>20261010-chenweihua：起因是一次真实的假红。给 OKR 域加完 archtest 规则后，
 * 规则报的是 {@code failed to check any classes}——看起来像规则写错，
 * 实际原因是 {@code flowengine-archtest/pom.xml} 没声明 {@code flowengine-okr-*} 四个 jar，
 * ArchUnit 的 {@code importPackages("org.flowengine.okr..")} 导入了<b>空集</b>，
 * 规则在空集上无法判定，于是以 failOnEmptyShould 报失败。
 *
 * <p><b>为什么需要本自检</b>：这类假红的诊断成本极高——报错信息指向规则，
 * 而问题在 pom。更糟的是它有两个方向都危险的变体：
 * <ul>
 *   <li>漏声明依赖 → 导入空集 → 规则<b>假红</b>（有人会去改本来正确的规则）</li>
 *   <li>规则里漏列某个子包前缀 → 该子包<b>不受守护</b> → 规则<b>假绿</b>（反向依赖悄悄进来）</li>
 * </ul>
 * 本自检把这两件事都变成一条明确的失败信息：扫面前缀必须能在 classpath 上真的找到类。
 *
 * <p><b>为什么按 importAll 分组断言，而不是逐个前缀断言</b>：
 * 模式 B 的域（carousel / report / topology …）故意把 application 与 infrastructure
 * 拆在两个不同根子树，用一次 {@code importAll(a.., b..)} 同时纳入。此时某个前缀单独导入
 * 0 个类可能完全合法（该子树暂无类，或该类已迁走），只要<b>同组的并集</b>非空，
 * 规则就有东西可判。逐前缀断言会产生误报——所以按 {@code importAll(...)} 调用分组。
 *
 * <p><b>为什么跳过 {@code @Disabled} 的测试</b>：
 * 被禁用的规则不会执行，其对应模块的依赖是否声明与 CI 结果无关（少声明只是导入空集，
 * 而该规则本就不跑）。若把 @Disabled 的组也纳入强断言，将来整改 oaproject/workflow
 * 时调整依赖声明会触发与被禁规则无关的红灯，属于噪音。
 *
 * <p><b>为什么不用 maven-enforcer</b>：enforcer 只能在 pom 层面校验依赖存在性，
 * 无法回答「importPackages 的前缀是否真的能导入到类」——而那才是 ArchUnit 的输入。
 * 一个跑在 test 阶段的断言，比一条 pom 规则更贴近真正出错的地方。
 *
 * <hr>
 *
 * <p><b>20261010-chenweihua 首次启用本自检时的实测结论（重要，不要"修"回去）</b>：
 * 本自检一上线就在 TOPOLOGY / FILEMANAGER / COMMUNITY / MARKET 四个分组失败，
 * 核对后确认<b>不是自检误报，而是仓库里真实存在的「假绿」</b>：
 * <ul>
 *   <li>{@code org.flowengine.application.topology..} 与 {@code org.flowengine.infrastructure.topology..}：
 *       全仓（含 m2）<b>根本不存在 topology 模块</b>——目录、jar、class 全都没有，
 *       只有根 pom 的 dependencyManagement 里残留一条 flowengine-topology-api 声明。
 *       该前缀是 a7845779(2026-09-04) 凭猜测写入的，<b>从未导入过任何类</b>。</li>
 *   <li>FILEMANAGER / COMMUNITY / MARKET：这三个域的规则测试带 {@code @Disabled}，
 *       但 archtest pom <b>压根没声明它们的 jar</b>。一旦将来解除 @Disabled，
 *       规则会因空集报假红，而不是真实反映整改进度。</li>
 * </ul>
 * 也就是说：这两处本来就是「前缀写错」+「缺 jar 依赖」的现成样本，
 * 正是本自检要防的两类问题。故此处<b>不移除任何断言</b>，
 * 只把失败信息打磨成可直接照做的修复指引（见 {@link #buildMissingDependencyHint}），
 * 让红灯自己讲清该改哪里。修完这四个分组红灯自然消失。
 */
class ArchScanTargetIntegrityTests {

    /** 扫描前缀所在的测试类（规则与 importPackages 的唯一事实来源） */
    private static final Path RULES_TEST_FILE = Path.of(
            "src", "test", "java", "org", "flowengine", "arch", "CleanModulesLayeredRulesTests.java");

    private static final String BASE = "org.flowengine.";

    /**
     * 提取 importPackages 中声明的包前缀。
     * 20261010-chenweihua：只抓形如 {@code "org.flowengine.xxx.."} 的字面量——
     * 刻意不解析 Java 语法，因为这里要防的是「人手写前缀时漏了一个」，
     * 正则足以覆盖，且不引 JavaParser 这种重依赖。
     */
    private static final Pattern PACKAGE_LITERAL = Pattern.compile("\"(org\\.flowengine\\.[a-z0-9_.]*\\.\\.)\"");

    /** 匹配一次 {@code importAll( ... )} 调用，group(1) 是括号内的实参串 */
    private static final Pattern IMPORT_ALL_CALL = Pattern.compile("importAll\\s*\\(([^;]*?)\\)", Pattern.DOTALL);

    /**
     * 每个 importAll 分组都必须能在 classpath 上导入到类。
     * 失败即说明该组所有模块的 jar 都没在 flowengine-archtest/pom.xml 里声明。
     */
    @Test
    @Tag("dev")
    @Tag("ci")
    @DisplayName("archtest 每组 importAll 必须都能真的导入到类（防「漏声明依赖」假红）")
    void everyImportAllGroupMustProduceClasses() {
        Map<String, List<String>> groups = collectImportAllGroups();
        assertFalse(groups.isEmpty(),
                "未从 " + RULES_TEST_FILE + " 提取到任何 importAll 分组，正则或文件路径已失效，本自检本身需要修");

        Map<String, List<String>> broken = new LinkedHashMap<>();
        for (Map.Entry<String, List<String>> e : groups.entrySet()) {
            if (e.getValue().isEmpty()) {
                continue;
            }
            JavaClasses imported = new ClassFileImporter()
                    .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                    .importPackages(e.getValue().toArray(new String[0]));
            if (imported.isEmpty()) {
                broken.put(e.getKey(), e.getValue());
            }
        }

        assertTrue(broken.isEmpty(), buildMissingDependencyHint(broken));
    }

    /**
     * 每个扫描前缀都必须能对应到仓库里真实存在的模块目录。
     * 20261010-chenweihua：防的是另一个方向——规则里写了「org.flowengine.foo..」
     * 但仓库根本没有 foo 模块（或改名后没同步），
     * 此时前述 isEmpty 检查也会失败，但原因完全不同（不是缺 jar 依赖，是前缀写错）。
     * 分开断言是为了让失败信息能直接指出该修哪一边。
     *
     * <p>本仓库存在三套包名布局（见规则类注释），模式 B 会把 application 放在
     * {@code org.flowengine.application.carousel}，因此不能把包名段直接当模块名，
     * 必须枚举「段的各种连字符拼法」去匹配目录名。
     */
    @Test
    @Tag("dev")
    @Tag("ci")
    @DisplayName("archtest 扫描前缀必须对应仓库中真实存在的模块（防「前缀写错」）")
    void everyScannedPackageMustMatchAModuleDirectory() {
        Set<String> projectDirs = listProjectDirectories();
        List<String> unknown = new ArrayList<>();

        for (String prefix : collectImportAllGroups().values().stream()
                .flatMap(List::stream).distinct().toList()) {
            if (!matchesAnyModuleDirectory(prefix, projectDirs)) {
                unknown.add(prefix + "  (期望存在形如 " + describeCandidates(prefix) + " 的模块目录)");
            }
        }

        assertTrue(unknown.isEmpty(),
                "以下扫描前缀在仓库中找不到对应模块，可能是前缀写错或模块已改名：\n"
                        + String.join("\n", unknown));
    }

    // ---------- 内部 ----------

    /**
     * 解析规则测试类，产出「importAll 分组名 → 该组的扫面前缀列表」。
     *
     * <p>20261010-chenweihua：刻意采用「先按分号切分语句、再在语句上找 importAll」
     * 的方式，而不是直接用 {@code importAll\(...\)} 去正则抓括号——因为实参串里
     * 本身含有引号与括号字符，用非贪婪括号匹配容易在注释或字符串里错配。
     * 切分语句后每个 importAll 调用必然完整落在一条语句内，解析结果可复现。
     *
     * <p>{@code @Disabled} 修饰的语句会被跳过：被禁用的规则不执行，
     * 其依赖声明与 CI 无关，纳入断言只会产生与被禁规则无关的噪音红灯。
     */
    private Map<String, List<String>> collectImportAllGroups() {
        Map<String, List<String>> result = new LinkedHashMap<>();
        for (String statement : splitStatements(readRulesTestSource())) {
            if (statement.contains("@Disabled")) {
                continue;
            }
            Matcher call = IMPORT_ALL_CALL.matcher(statement);
            if (!call.find()) {
                continue;
            }
            List<String> prefixes = new ArrayList<>();
            Matcher lit = PACKAGE_LITERAL.matcher(call.group(1));
            while (lit.find()) {
                prefixes.add(lit.group(1));
            }
            if (!prefixes.isEmpty()) {
                result.put(pickGroupName(statement), prefixes);
            }
        }
        return result;
    }

    /**
     * 把源码切成语句片段。
     * 20261010-chenweihua：用「按分号切分」而不是逐字符扫描——本类只关心
     * importAll 调用与它前面的注解，字符串里的分号在本文件里不存在，
     * 简单切分足够且更易读。切分时把每段的上文（上一个分号到本段）一并保留，
     * 这样能读到紧邻的 {@code @Disabled} 注解。
     */
    private List<String> splitStatements(String source) {
        List<String> statements = new ArrayList<>();
        String[] raw = source.split(";");
        for (int i = 0; i < raw.length; i++) {
            // 注解在语句之前，按 Java 语法它和字段声明同属一个"声明"，
            // 但切分点选的是分号，所以 @Disabled 会落在上一段末尾。
            // 这里把上一段的尾部与当前段拼接，保证 @Disabled 与它的 importAll 在同一个片段里。
            String segment = i == 0 ? raw[i] : raw[i - 1] + ";" + raw[i];
            statements.add(segment);
        }
        return statements;
    }

    /** 从片段里取出分组名，取不到就用前缀列表兜底命名 */
    private String pickGroupName(String statement) {
        // 形如：private static final JavaClasses OKR = importAll("org.flowengine.okr..");
        Matcher named = Pattern.compile("JavaClasses\\s+([A-Z][A-Z0-9_]*)\\s*=").matcher(statement);
        if (named.find()) {
            return named.group(1);
        }
        return "importAll(?)";
    }

    /**
     * 判断前缀能否对应到某个模块目录。
     * 20261010-chenweihua：本仓库布局有三套，必须逐个枚举候选：
     * <ul>
     *   <li>模式 A/C：{@code org.flowengine.xxx..} → 模块 {@code flowengine-xxx-*}</li>
     *   <li>模式 B：{@code org.flowengine.application.xxx..} →
     *       模块 {@code flowengine-application-xxx-*}</li>
     *   <li>模式 B 变体：{@code org.flowengine.infrastructure.xxx..} → 同上</li>
     * </ul>
     */
    private boolean matchesAnyModuleDirectory(String prefix, Set<String> projectDirs) {
        String path = prefix.substring(BASE.length(), prefix.length() - "..".length());
        for (String candidate : moduleNameCandidates(path)) {
            boolean hit = projectDirs.stream().anyMatch(dir ->
                    dir.equals(candidate) || dir.startsWith(candidate + "-"));
            if (hit) {
                return true;
            }
        }
        return false;
    }

    /**
     * 由包路径生成可能的模块名候选。
     * 例：{@code application.carousel} → [flowengine-application-carousel, flowengine-carousel]
     *     {@code carousel.application} → [flowengine-carousel-application, flowengine-carousel]
     *     {@code okr}                   → [flowengine-okr]
     *     {@code workflow.application}  → [flowengine-workflow-application, flowengine-workflow]
     */
    private List<String> moduleNameCandidates(String packagePath) {
        String[] segments = packagePath.split("\\.");
        Set<String> candidates = new LinkedHashSet<>();
        // 全段拼接：okr → flowengine-okr；application.carousel → flowengine-application-carousel
        candidates.add("flowengine-" + String.join("-", segments));
        // 去掉已知的层名段，剩下的作为模块名：org.flowengine.application.carousel → flowengine-carousel
        List<String> withoutLayer = new ArrayList<>();
        for (String segment : segments) {
            if (!isLayerName(segment)) {
                withoutLayer.add(segment);
            }
        }
        if (!withoutLayer.isEmpty()) {
            candidates.add("flowengine-" + String.join("-", withoutLayer));
        }
        return new ArrayList<>(candidates);
    }

    /** DDD 四层名与已知的公共前缀段：这些不是「模块名」 */
    private boolean isLayerName(String segment) {
        return segment.equals("application")
                || segment.equals("infrastructure")
                || segment.equals("domain")
                || segment.equals("api");
    }

    private String describeCandidates(String prefix) {
        String path = prefix.substring(BASE.length(), prefix.length() - "..".length());
        return String.join(" 或 ", moduleNameCandidates(path));
    }

    /**
     * 读取规则测试类源码。
     * 20261010-chenweihua：测试的工作目录是模块根（flowengine-archtest/），
     * 但为稳妥起见也尝试从上级目录找——避免因 surefire 工作目录配置变化而假失败。
     */
    private String readRulesTestSource() {
        Path candidate = Path.of(System.getProperty("user.dir")).resolve(RULES_TEST_FILE);
        if (!Files.exists(candidate)) {
            Path parent = Path.of(System.getProperty("user.dir")).getParent();
            if (parent != null) {
                candidate = parent.resolve("flowengine-archtest").resolve(RULES_TEST_FILE);
            }
        }
        try {
            return Files.readString(candidate, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("无法读取架构规则源码：" + candidate
                    + "（本自检依赖它作为扫描前缀的事实来源）", e);
        }
    }

    /** 列出仓库根下形如 flowengine-* 的模块目录名 */
    private Set<String> listProjectDirectories() {
        Path repoRoot = Path.of(System.getProperty("user.dir"));
        if (!Files.exists(repoRoot.resolve("flowengine-archtest"))) {
            // user.dir 已是模块目录时退回上一级
            Path parent = repoRoot.getParent();
            if (parent != null) {
                repoRoot = parent;
            }
        }
        try (Stream<Path> dirs = Files.list(repoRoot)) {
            return dirs.filter(Files::isDirectory)
                    .map(p -> p.getFileName().toString())
                    .filter(name -> name.startsWith("flowengine-"))
                    .collect(LinkedHashSet::new, Set::add, Set::addAll);
        } catch (IOException e) {
            throw new IllegalStateException("无法列仓库根目录：" + repoRoot, e);
        }
    }

    /**
     * 生成可操作的中文修复指引，而不是让后来者对着一句断言失败发呆。
     *
     * <p>20261010-chenweihua：指引只写「该补哪个 artifact」是没用的——
     * 本仓库 artifactId 与包名不一一对应（模式 B 的 {@code application.carousel}
     * 对应 artifact {@code flowengine-carousel-application}），照包名猜出来的 id 多半不存在。
     * 所以改成两条可执行的排查动作：先确认模块是否存在，再补依赖。
     */
    private String buildMissingDependencyHint(Map<String, List<String>> brokenGroups) {
        StringBuilder sb = new StringBuilder();
        sb.append("以下 importAll 分组在 classpath 上导入到 0 个类，说明该分组没有任何 jar 被 archtest 声明。\n");
        sb.append("两种可能，都要排掉：\n");
        sb.append("  (1) 模块存在但 flowengine-archtest/pom.xml 漏声明依赖 —— 补依赖即可；\n");
        sb.append("  (2) 该前缀写错 / 模块已改名或删除 —— 修正前缀，否则规则永远看不到类。\n\n");
        for (Map.Entry<String, List<String>> e : brokenGroups.entrySet()) {
            sb.append("分组 ").append(e.getKey()).append("：\n");
            for (String prefix : e.getValue()) {
                String path = prefix.substring(BASE.length(), prefix.length() - "..".length());
                sb.append("  - ").append(prefix).append('\n');
                sb.append("      先确认模块是否存在：ls -d flowengine-/ | grep -i '")
                        .append(path.replace('.', '-')).append("'\n");
                sb.append("      若存在，按 artifactId 补依赖（模式 A/C 形如 flowengine-<domain>-{domain,infrastructure,application,api}；\n");
                sb.append("      模式 B 的 application/infrastructure 分属不同 artifact，请看该模块实际目录名）\n");
            }
        }
        sb.append("\n注意：不要给 ClassFileImporter 加 DO_NOT_INCLUDE_JARS —— ")
                .append("它会让 ArchUnit 跳过 m2 里的业务 jar，导入空集，规则假红。\n");
        return sb.toString();
    }
}
