package org.flowengine.form.application.formdata;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 20261013-chenweihua：F6.3 门禁 —— 生产代码禁用 {@code System.out}（规范 §2.1）。
 *
 * <p>为什么用静态扫描而不是行为断言：把 {@code System.out.println} 换成
 * {@code log.debug} 是纯输出通道变更，行为不变，测行为断言测不到它。
 * 真正会回归的是「有人又加回 {@code System.out}」，那正是本测试要拦的。</p>
 *
 * <p>只扫 {@code src/main/java}：测试代码里用 {@code System.out} 打印实测数据是
 * 合理做法（本仓已有多个 RealDbTest 如此），一并拦掉会逼出难用的替代写法。</p>
 */
@Tag("dev")
class NoSystemOutRuleTest {

    /** 被守护的类：本次清掉 30 处 System.out 的目标文件 */
    private static final Path FORM_DATA_SAVE_SERVICE = Path.of(
            "src/main/java/org/flowengine/form/application/formdata/FormDataSaveService.java");

    @Test
    @DisplayName("🔴 FormDataSaveService 不得残留 System.out（应统一走 @Slf4j）")
    void formDataSaveService_hasNoSystemOut() throws IOException {
        List<String> hits = findSystemOutLines(FORM_DATA_SAVE_SERVICE);
        assertThat(hits)
                .as("FormDataSaveService 仍残留 %d 处 System.out，请改用 @Slf4j 的 log.debug/log.info", hits.size())
                .isEmpty();
    }

    @Test
    @DisplayName("FormDataSaveService 必须持有真实 logger（@Slf4j 或 LoggerFactory 二者之一）")
    void formDataSaveService_declaresLogger() throws IOException {
        // 20261013-chenweihua: 本类用的是显式 LoggerFactory 字段而非 @Slf4j，
        // 两者等价。断言「有没有 logger」而不是「有没有某个注解」——
        // 后者会把一种合规写法判成违规，逼出无意义的改写。
        String src = read(FORM_DATA_SAVE_SERVICE);
        assertThat(src.contains("@Slf4j") || src.contains("LoggerFactory.getLogger"))
                .as("FormDataSaveService 既无 @Slf4j 也无 LoggerFactory，清掉 System.out 后将无处输出")
                .isTrue();
    }

    @Test
    @DisplayName("form-application 生产代码整体不得出现 System.out")
    void wholeModule_hasNoSystemOut() throws IOException {
        Path mainRoot = Path.of("src/main/java");
        assertThat(mainRoot).as("工作目录应为本模块根目录").exists();
        // Files.walk 的 Stream 上 forEach 里再开流会抛 UncheckedIOException，
        // 所以这里先收集路径再逐个读，不用并行流。
        List<Path> javaFiles;
        try (Stream<Path> files = Files.walk(mainRoot)) {
            javaFiles = files.filter(p -> p.toString().endsWith(".java")).toList();
        }
        List<String> offenders = new ArrayList<>();
        for (Path p : javaFiles) {
            if (!findSystemOutLines(p).isEmpty()) {
                offenders.add(p.toString());
            }
        }
        assertThat(offenders)
                .as("以下生产文件含 System.out：%s", offenders)
                .isEmpty();
    }

    private static List<String> findSystemOutLines(Path file) throws IOException {
        if (!Files.exists(file)) {
            return List.of();
        }
        try (Stream<String> lines = Files.lines(file, StandardCharsets.UTF_8)) {
            return lines
                    .filter(l -> l.contains("System.out.print"))
                    // 注释里提到 System.out（如「原为 System.out.println」）不算残留
                    .filter(l -> !l.stripLeading().startsWith("//") && !l.stripLeading().startsWith("*"))
                    .map(l -> file + " :: " + l.strip())
                    .toList();
        }
    }

    private static String read(Path file) throws IOException {
        return Files.exists(file) ? Files.readString(file, StandardCharsets.UTF_8) : "";
    }
}
