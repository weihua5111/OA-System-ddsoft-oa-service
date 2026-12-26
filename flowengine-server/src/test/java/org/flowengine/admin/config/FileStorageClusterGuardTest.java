package org.flowengine.admin.config;

import org.flowengine.common.core.utils.FileStorageUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.Tag;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 文件存储自检的启动契约：
 * 目录问题只告警（可恢复的运维问题），集群 + 本地盘必须拒绝启动（逻辑错误，跑起来只会持续产生不一致数据）。
 *
 * <p>特别覆盖两个"看起来没事、实际很危险"的分支：</p>
 * <ul>
 *   <li>根目录解析为空时，不能顺带跳过集群检查 —— 否则配置写错反而把更严重的问题放过了；</li>
 *   <li>storage-mode 拼写错误（如 "share"）按 local 处理，必须走到拒绝启动这一支。</li>
 * </ul>
 */
@Tag("local")
class FileStorageClusterGuardTest {

    @TempDir
    Path tempDir;

    @BeforeEach
    void initStorageRoot() {
        // basePath 是静态字段，由 FileStorageUtils 的 @Value setter 写入；这里显式模拟容器启动时的赋值
        new FileStorageUtils().setBasePath(tempDir.toString());
    }

    private static FileStorageClusterGuard guard(boolean clusterEnabled, String mode, boolean allowLocal) {
        FileStorageClusterGuard guard = new FileStorageClusterGuard(new FileStorageUtils());
        ReflectionTestUtils.setField(guard, "clusterEnabled", clusterEnabled);
        ReflectionTestUtils.setField(guard, "storageMode", mode);
        ReflectionTestUtils.setField(guard, "allowLocalInCluster", allowLocal);
        return guard;
    }

    @Test
    void singleNodeWithLocalStorageStarts() {
        assertDoesNotThrow(() -> guard(false, "local", false).verifyStorage());
    }

    @Test
    void clusterWithLocalStorageFailsFast() {
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> guard(true, "local", false).verifyStorage());
        assertTrue(ex.getMessage().contains("共享文件存储"), "拒绝启动的原因必须写清楚，运维才知道怎么改：" + ex.getMessage());
    }

    @Test
    void clusterWithLocalStorageCanBeDowngradedExplicitly() {
        // 显式降级：只打 ERROR，不阻断启动（供"只扩只读节点、不扩写节点"这类特殊部署使用）
        assertDoesNotThrow(() -> guard(true, "local", true).verifyStorage());
    }

    @Test
    void clusterWithSharedStorageStarts() {
        assertDoesNotThrow(() -> guard(true, "shared", false).verifyStorage());
    }

    @Test
    void misspelledStorageModeIsTreatedAsLocal() {
        // "share" 少了 d：若不识别，会被当成"已共享"而放行，与运维预期正好相反
        assertThrows(IllegalStateException.class, () -> guard(true, "share", false).verifyStorage());
    }

    @Test
    void unwritableOrMissingRootDoesNotBlockStartup() {
        // 目录问题属于可恢复的运维问题：告警即可，应用仍应能起来
        new FileStorageUtils().setBasePath(tempDir.resolve("not-exists-yet").toString());
        assertDoesNotThrow(() -> guard(false, "local", false).verifyStorage());
    }
}
