package org.flowengine.workflow.application.workflow.config;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 中文字体注册器：把中文字体注册到 JVM 的 GraphicsEnvironment，
 * 让 Flowable 的 DefaultProcessDiagramCanvas 创建 {@code new Font(name, ...)} 时能找到中文字形，
 * 避免 BPMN 流程图里的中文 label 显示成方块。
 *
 * <p><b>2026-12-04 改造（许可合规）</b>：原实现把商业字体 {@code font/simhei.ttf}
 * （中易黑体 SimHei，不可再分发）直接打进 jar。现改为运行时按下面三级顺序解析，
 * <b>仓库内不再包含任何字体二进制文件</b>：</p>
 * <ol>
 *   <li>{@code flowengine.workflow.diagram.font-path}：显式指定的字体文件，支持绝对路径、
 *       {@code file:}、{@code classpath:} 前缀；</li>
 *   <li>classpath 下任意 {@code font/*.ttf|*.otf|*.ttc}：使用方自行放入的开源字体
 *       （推荐思源黑体 Source Han Sans / Noto Sans SC，OFL-1.1，可随产品分发）；</li>
 *   <li>JVM 已注册的系统 CJK 字体族（Linux 装 {@code fonts-noto-cjk}、
 *       Windows 自带微软雅黑 / 黑体、macOS 自带苹方）。</li>
 * </ol>
 *
 * <p>三级都取不到时回退到逻辑字体 {@code SansSerif}（由操作系统 fontconfig 兜底），
 * 并打印 WARN —— 流程图仍能出图，只是中文可能退化为方块。任何情况下都不会因缺字体启动失败。</p>
 */
@Slf4j
@Component
public class ChineseFontRegistrar {

    /** 三级回退全部失败时使用的逻辑字体名（JDK 保证存在）。 */
    private static final String LOGICAL_FALLBACK = "SansSerif";

    /** classpath 字体目录扫描：单次遍历 font/ 目录后按扩展名过滤。
     *  原三个通配模式（ttf/otf/ttc）各走一遍全类路径，百余个 jar 下纯属重复 IO。 */
    private static final String CLASSPATH_PATTERN = "classpath*:font/*";

    private static final Set<String> FONT_EXTENSIONS = Set.of(".ttf", ".otf", ".ttc");

    /** 系统 CJK 字体族候选，按优先级排列（命中第一个即用）。 */
    private static final List<String> SYSTEM_CJK_FAMILIES = List.of(
            "Microsoft YaHei",      // Windows 微软雅黑
            "SimHei",               // Windows 中易黑体（系统版）
            "Noto Sans CJK SC",     // Debian/Ubuntu fonts-noto-cjk
            "Noto Sans SC",         // Google Noto 简体子集
            "Source Han Sans SC",   // 思源黑体（Adobe 发行名）
            "Source Han Sans CN",
            "WenQuanYi Zen Hei",    // 文泉驿
            "WenQuanYi Micro Hei",
            "PingFang SC",          // macOS 苹方
            "Hiragino Sans GB"      // macOS 冬青黑体
    );

    /** 实际生效的字体族名，供 Flowable 画图使用。 */
    private static volatile String resolvedFontName = LOGICAL_FALLBACK;

    /** 生效来源，仅用于日志与问题定位（如 {@code classpath:font/xxx.otf}、{@code system}）。 */
    private static volatile String resolvedSource = "logical-fallback";

    /** 显式配置的字体路径，默认空（走 classpath / 系统字体）。 */
    @Value("${flowengine.workflow.diagram.font-path:}")
    private String configuredFontPath;

    @PostConstruct
    public void registerFonts() {
        GraphicsEnvironment ge = GraphicsEnvironment.getLocalGraphicsEnvironment();

        List<Resource> candidates = new ArrayList<>();
        Resource configured = resolveConfiguredResource();
        if (configured != null) {
            candidates.add(configured);
        }
        candidates.addAll(resolveClasspathFonts());

        for (Resource resource : candidates) {
            String familyName = tryRegister(ge, resource);
            if (familyName != null) {
                resolvedFontName = familyName;
                resolvedSource = resource.getDescription();
                log.info("【ChineseFontRegistrar】中文字体就绪: family={}, source={}", familyName, resolvedSource);
                return;
            }
        }

        String systemFamily = detectSystemCjkFamily(ge);
        if (systemFamily != null) {
            resolvedFontName = systemFamily;
            resolvedSource = "system";
            log.info("【ChineseFontRegistrar】中文字体就绪: family={}, source=系统已注册字体", systemFamily);
            return;
        }

        log.warn("【ChineseFontRegistrar】未找到可用中文字体，回退逻辑字体 {}：流程图中文 label 可能显示为方块。"
                        + "修复方式（三选一）：① 配置 flowengine.workflow.diagram.font-path 指向自备开源字体（推荐思源黑体，OFL-1.1）；"
                        + "② 把 .ttf/.otf/.ttc 放到 classpath:font/ 目录；③ 在宿主机/镜像内安装 fonts-noto-cjk。",
                LOGICAL_FALLBACK);
    }

    /**
     * 当前生效的字体族名。调用方（Flowable 引擎配置、流程图渲染）应始终使用本方法返回值，
     * 不要硬编码具体字体名 —— 字体来源在部署环境之间可能不同。
     */
    public static String fontName() {
        return resolvedFontName;
    }

    /** 当前生效来源，仅用于诊断日志。 */
    public static String resolvedSource() {
        return resolvedSource;
    }

    // ------------------------------------------------------------------
    // 内部实现
    // ------------------------------------------------------------------

    /** 解析显式配置的字体路径；未配置或配置无效时返回 null（交给下一级）。 */
    private Resource resolveConfiguredResource() {
        if (!StringUtils.hasText(configuredFontPath)) {
            return null;
        }
        String path = configuredFontPath.trim();
        Resource resource;
        if (path.startsWith("classpath:")) {
            resource = new org.springframework.core.io.ClassPathResource(path.substring("classpath:".length()));
        } else if (path.startsWith("file:")) {
            resource = new FileSystemResource(path.substring("file:".length()));
        } else {
            resource = new FileSystemResource(path);
        }
        if (!resource.exists()) {
            log.warn("【ChineseFontRegistrar】flowengine.workflow.diagram.font-path 指向的字体不存在，已忽略: {}", path);
            return null;
        }
        return resource;
    }

    /** 扫描 classpath:font/ 下的字体文件（jar 内同样可扫），按文件名排序保证可复现。 */
    private List<Resource> resolveClasspathFonts() {
        Set<Resource> found = new LinkedHashSet<>();
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        try {
            for (Resource r : resolver.getResources(CLASSPATH_PATTERN)) {
                String filename = r.getFilename();
                if (filename == null) {
                    continue;
                }
                int dot = filename.lastIndexOf('.');
                if (dot >= 0 && FONT_EXTENSIONS.contains(filename.substring(dot).toLowerCase(Locale.ROOT))) {
                    found.add(r);
                }
            }
        } catch (Exception e) {
            log.debug("【ChineseFontRegistrar】扫描 {} 失败: {}", CLASSPATH_PATTERN, e.getMessage());
        }
        List<Resource> sorted = new ArrayList<>(found);
        sorted.sort(Comparator.comparing(r -> String.valueOf(r.getFilename()).toLowerCase(Locale.ROOT)));
        return sorted;
    }

    /** 尝试加载并注册单个字体文件，成功返回字体族名，失败返回 null。 */
    private String tryRegister(GraphicsEnvironment ge, Resource resource) {
        try (InputStream is = resource.getInputStream()) {
            Font[] fonts = Font.createFonts(is);
            if (fonts == null || fonts.length == 0) {
                log.warn("【ChineseFontRegistrar】字体文件无法解析，已跳过: {}", resource.getDescription());
                return null;
            }
            String family = null;
            for (Font font : fonts) {
                // ttc 含多个字重，逐个注册；族名取第一个（通常是 Regular）
                boolean registered = ge.registerFont(font);
                if (family == null) {
                    family = font.getFamily(Locale.ROOT);
                }
                log.debug("【ChineseFontRegistrar】注册字体: family={}, name={}, registered={}, source={}",
                        font.getFamily(Locale.ROOT), font.getName(), registered, resource.getDescription());
            }
            return family;
        } catch (Exception e) {
            log.warn("【ChineseFontRegistrar】加载字体失败，已跳过: source={}, error={}", resource.getDescription(), e.getMessage());
            return null;
        }
    }

    /** 在 JVM 已注册字体族中查找可用的 CJK 字体。 */
    private String detectSystemCjkFamily(GraphicsEnvironment ge) {
        Set<String> available = new LinkedHashSet<>();
        for (String name : ge.getAvailableFontFamilyNames(Locale.ROOT)) {
            available.add(name.toLowerCase(Locale.ROOT));
        }
        for (String candidate : SYSTEM_CJK_FAMILIES) {
            if (available.contains(candidate.toLowerCase(Locale.ROOT))) {
                return candidate;
            }
        }
        return null;
    }
}
