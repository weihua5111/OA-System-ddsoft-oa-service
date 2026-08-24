package org.flowengine.workflow.application.workflow.config;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.io.InputStream;

/**
 * 20260719-陈伟华-中文字体注册器：
 * 把 classpath:/font/*.ttf 中的字体文件（默认 simhei.ttf）注册到 JVM 的 GraphicsEnvironment，
 * 这样 Flowable DefaultProcessDiagramCanvas 在创建 Font(labelFontName=...) 时就能找到中文字体，
 * 避免 BPMN 图中文 label 显示成方块。
 *
 * <p>无需服务器装系统字体，纯代码加载。</p>
 */
@Slf4j
@Component
public class ChineseFontRegistrar {

    /** classpath 字体目录，扫描路径。 */
    private static final String FONT_DIR = "font/";
    private static final String DEFAULT_FONT_FILENAME = "simhei.ttf";

    @PostConstruct
    public void registerFonts() {
        GraphicsEnvironment ge = GraphicsEnvironment.getLocalGraphicsEnvironment();
        String fontPath = FONT_DIR + DEFAULT_FONT_FILENAME;
        try {
            Resource resource = new ClassPathResource(fontPath);
            if (!resource.exists()) {
                log.warn("【ChineseFontRegistrar】classpath:{} 不存在，跳过中文字体注册（流程图中文 label 可能乱码）", fontPath);
                return;
            }
            try (InputStream is = resource.getInputStream()) {
                Font font = Font.createFont(Font.TRUETYPE_FONT, is);
                // 显式注册到 GE，Java 后续 new Font(font.getName(), ...) 能找到
                boolean registered = ge.registerFont(font);
                log.info("【ChineseFontRegistrar】注册中文字体: path={}, fontName={}, fontFamily={}, registered={}",
                        fontPath, font.getName(), font.getFamily(), registered);
            }
        } catch (Exception e) {
            log.error("【ChineseFontRegistrar】注册字体失败: {}", e.getMessage(), e);
        }
    }

    /**
     * 返回注册后的字体名称，让 Flowable 用此名称创建 Font：
     * <pre>
     *   generator.generateDiagram(bpmnModel, "png", activities, flows,
     *       ChineseFontRegistrar.ACTIVITY_FONT_NAME,
     *       ChineseFontRegistrar.LABEL_FONT_NAME,
     *       ChineseFontRegistrar.ANNOTATION_FONT_NAME,
     *       ...)
     * </pre>
     */
    public static final String ACTIVITY_FONT_NAME = "SimHei";
    public static final String LABEL_FONT_NAME = "SimHei";
    public static final String ANNOTATION_FONT_NAME = "SimHei";
}
