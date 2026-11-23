package org.flowengine.common.core.utils;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 20261123-chenweihua：统一上传规则的回归用例。
 *
 * <p>覆盖三件事：模块白名单是唯一一份且能归一历史别名、落盘物理名规则固定、
 * 非法模块/非法后缀必须被拒。这些行为是所有上传入口共用的，一旦被改坏
 * 影响面是整个系统的附件，所以必须有断言兜住。</p>
 */
// 20261123-chenweihua：根 pom 用 <groups>${profiles.active}</groups> 过滤，默认激活 dev profile，
// 因此必须同时打 dev 与 local 两个标签（否则整类被过滤，表现为 Tests run: 0）。
@Tag("dev")
@Tag("local")
class FileStorageUtilsUploadTest {

    private static final Pattern STORED_NAME = Pattern.compile("[0-9a-f]{32}_\\d+\\.pdf");

    private String originalBasePath;

    private Path tempRoot;

    @BeforeEach
    void setUp() throws IOException {
        originalBasePath = FileStorageUtils.getBasePath();
        tempRoot = Files.createTempDirectory("flowengine-upload-test");
        new FileStorageUtils().setBasePath(tempRoot.toString());
    }

    @AfterEach
    void tearDown() throws IOException {
        if (originalBasePath != null) {
            new FileStorageUtils().setBasePath(originalBasePath);
        }
        if (tempRoot != null && Files.exists(tempRoot)) {
            try (var paths = Files.walk(tempRoot)) {
                paths.sorted(java.util.Comparator.reverseOrder()).forEach(p -> {
                    try {
                        Files.deleteIfExists(p);
                    } catch (IOException ignored) {
                        // 临时目录清理失败不影响断言结果
                    }
                });
            }
        }
    }

    @Test
    void 模块白名单是唯一来源且能归一历史别名() {
        assertThat(FileStorageUtils.resolveModule("contract", FileStorageUtils.MODULE_COMMON))
                .isEqualTo(FileStorageUtils.MODULE_CONTRACT);
        assertThat(FileStorageUtils.resolveModule("crm", FileStorageUtils.MODULE_COMMON))
                .isEqualTo(FileStorageUtils.MODULE_CRM);
        // 历史别名 news 落到现行目录 newscollect，避免同一业务两套目录
        assertThat(FileStorageUtils.resolveModule("news", FileStorageUtils.MODULE_COMMON))
                .isEqualTo(FileStorageUtils.MODULE_NEWSCOLLECT);
        // 非法模块兜底到默认目录
        assertThat(FileStorageUtils.resolveModule("../../etc", FileStorageUtils.MODULE_FILEMANAGER))
                .isEqualTo(FileStorageUtils.MODULE_FILEMANAGER);
        assertThat(FileStorageUtils.normalizeModule("no-such-module")).isNull();
    }

    @Test
    void 落盘使用固定命名规则且目录按模块加年月() {
        FileStorageUtils.StoredFile stored =
                FileStorageUtils.save(new FakeFile("年度报告 final.pdf", "合同正文"), FileStorageUtils.MODULE_CONTRACT);

        assertThat(stored.getModule()).isEqualTo(FileStorageUtils.MODULE_CONTRACT);
        assertThat(stored.getSuffix()).isEqualTo("pdf");
        assertThat(stored.getStoredName()).matches(STORED_NAME);
        assertThat(stored.getUrl()).startsWith("/" + FileStorageUtils.MODULE_CONTRACT + "/")
                .doesNotContain("年度报告");
        assertThat(stored.getRelativePath()).startsWith(FileStorageUtils.MODULE_CONTRACT + "/")
                .doesNotStartWith("/");
        // 原始文件名只保留在返回值里，不参与路径
        assertThat(stored.getOriginalName()).isEqualTo("年度报告 final.pdf");
        assertThat(new File(stored.getPhysicalPath())).exists();
    }

    @Test
    void 后缀携带路径分隔符直接拒绝() {
        assertThatThrownBy(() -> FileStorageUtils.save(
                new FakeFile("evil.sh/p", "text/plain"), FileStorageUtils.MODULE_COMMON))
                .isInstanceOf(ServiceException.class);
    }

    @Test
    void 空文件拒绝落盘() {
        assertThatThrownBy(() -> FileStorageUtils.save(
                new FakeFile("empty.pdf", "application/pdf", new byte[0]), FileStorageUtils.MODULE_CONTRACT))
                .isInstanceOf(ServiceException.class);
    }

    /** 最小 MultipartFile 桩：只实现被测方法用到的契约，避免为一条用例引入 spring-test。 */
    private static class FakeFile implements MultipartFile {
        private final String originalFilename;
        private final String contentType;
        private final byte[] content;

        FakeFile(String originalFilename, String contentType) {
            this(originalFilename, contentType, "hello".getBytes(StandardCharsets.UTF_8));
        }

        FakeFile(String originalFilename, String contentType, byte[] content) {
            this.originalFilename = originalFilename;
            this.contentType = contentType;
            this.content = content;
        }

        @Override
        public String getName() {
            return "upfile";
        }

        @Override
        public String getOriginalFilename() {
            return originalFilename;
        }

        @Override
        public String getContentType() {
            return contentType;
        }

        @Override
        public boolean isEmpty() {
            return content.length == 0;
        }

        @Override
        public long getSize() {
            return content.length;
        }

        @Override
        public byte[] getBytes() {
            return content;
        }

        @Override
        public InputStream getInputStream() {
            return new ByteArrayInputStream(content);
        }

        @Override
        public void transferTo(File dest) throws IOException {
            Files.write(dest.toPath(), content);
        }
    }
}
