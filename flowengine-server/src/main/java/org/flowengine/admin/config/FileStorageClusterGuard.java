package org.flowengine.admin.config;

import jakarta.annotation.PostConstruct;
import org.flowengine.common.core.utils.FileStorageUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 文件存储自检（启动期执行）。
 *
 * <p>【解决什么问题】{@code file.upload.path} 指向的是<b>本机目录</b>，而系统一旦部署成多节点，
 * 就会出现「A 节点上传成功、B 节点下载 404」「OnlyOffice 回调打到没有该文件的节点、
 * 预览直接报错」。这类故障在单机联调阶段完全看不出来，往往要等到扩容上线、
 * 或者负载均衡把人打到另一台机器时才爆发，且表现为"偶发"，极难归因。</p>
 *
 * <p>【为什么不直接改成对象存储】{@code FileStorageUtils} 是纯本地文件系统实现
 * （静态 basePath + {@code Files.copy}），仓库里的 {@code flowengine-common-oss} 走的是
 * 另一套 {@code SysOssService} 体系，业务上传链路并未接入（{@code fe_file_storage_object}
 * 表只做去重元数据）。整体切 OSS 是一次涉及全部上传入口的改造，不应该和「先把并发撑住」
 * 混在同一个变更里。所以这里做的是<b>把静默故障变成启动期失败</b>：
 * 只要开了集群模式却没声明共享存储，就直接拒绝启动，让人在上线前 10 分钟发现，
 * 而不是在上线后第 3 天发现。</p>
 *
 * <p>【为什么目录不可写只告警不拒绝启动】目录缺失/不可写是可恢复的运维问题
 * （挂载没挂上、权限错、磁盘满），应用本身能起来，告警比拒绝启动更有价值；
 * 而「多节点 + 本地盘」是逻辑错误，跑起来只会持续产生不一致数据，必须 fail-fast。
 * 两者严重程度不同，处置方式也不同。</p>
 *
 * <p>【与 ProdSecretGuard 同口径】同样 {@code @Lazy(false)}：全局开了
 * {@code spring.main.lazy-initialization=true}，若挂在业务 bean 上，自检会退化成
 * 「首次有人注入才执行」（详见 ProdSecretGuard 类注释）。</p>
 *
 * <p>配置项（生产见 application-prod.yml）：</p>
 * <ul>
 *   <li>{@code flowengine.cluster.enabled} —— 是否多节点部署，默认 false；</li>
 *   <li>{@code flowengine.file.storage-mode} —— {@code local} | {@code shared}；</li>
 *   <li>{@code flowengine.file.allow-local-in-cluster} —— 显式降级开关，仅在"确实想用
 *       本地盘硬扛"时设 true，此时只打 ERROR 不拒绝启动。</li>
 * </ul>
 */
@Configuration
@Lazy(false)
public class FileStorageClusterGuard {

    private static final Logger log = LoggerFactory.getLogger(FileStorageClusterGuard.class);

    /** 磁盘剩余空间告警阈值：低于此值提示扩容，避免 5000 人上传把数据盘写满 */
    private static final long LOW_DISK_THRESHOLD_BYTES = 20L * 1024 * 1024 * 1024;

    @Value("${flowengine.cluster.enabled:false}")
    private boolean clusterEnabled;

    @Value("${flowengine.file.storage-mode:local}")
    private String storageMode;

    @Value("${flowengine.file.allow-local-in-cluster:false}")
    private boolean allowLocalInCluster;

    /**
     * 注入而非直接读配置：构造注入会强制 {@link FileStorageUtils} 先完成初始化，
     * 保证 {@link FileStorageUtils#getBasePath()} 读到的是 {@code setBasePath} 归一化之后的值
     * （含末尾斜杠、分隔符已统一为 {@code /}）。直接读 {@code @Value} 会拿到原始未归一化的字符串。
     */
    private final FileStorageUtils fileStorageUtils;

    public FileStorageClusterGuard(FileStorageUtils fileStorageUtils) {
        this.fileStorageUtils = fileStorageUtils;
    }

    @PostConstruct
    public void verifyStorage() {
        String root = FileStorageUtils.getBasePath();
        boolean rootValid = root != null && !root.isBlank();
        if (!rootValid) {
            // setBasePath 有默认值兜底，走到这里说明有人把配置改成了空白串。
            // 注意不能在这里直接 return：目录检查可以跳过，但集群/共享存储的一致性检查
            // 必须照常执行，否则「配置写错」反而把「本地盘多节点」这个更严重的问题放过了。
            log.error("[存储自检] 文件存储根目录解析为空，上传功能将不可用；"
                    + "请检查 file.upload.path / FLOWENGINE_FILE_ROOT 配置");
        } else {
            checkDirectory(root);
        }

        String mode = storageMode == null ? "local" : storageMode.trim().toLowerCase();
        if (!"local".equals(mode) && !"shared".equals(mode)) {
            // 拼写错误必须报出来：写成 "shard"/"share" 会被当成"未共享"，
            // 与运维的预期相反，属于典型的静默错配
            log.error("[存储自检] flowengine.file.storage-mode 取值非法：'{}'（只允许 local / shared），按 local 处理",
                    storageMode);
            mode = "local";
        }

        checkCluster(mode);

        if (rootValid) {
            log.info("[存储自检] 文件存储根目录={}，模式={}，集群={}",
                    root, mode, clusterEnabled);
        }
    }

    /**
     * 目录存在性与可写性：只告警，不拒绝启动（理由见类注释）。
     * 探测文件用 {@code .write-probe}，写完立刻删除，不在业务目录里留垃圾。
     */
    private void checkDirectory(String root) {
        Path dir;
        try {
            dir = Paths.get(root);
        } catch (RuntimeException e) {
            log.error("[存储自检] 文件存储根目录不是合法路径：{}（{}）", root, e.getMessage());
            return;
        }

        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            log.error("[存储自检] 文件存储根目录无法创建：{}（{}）。"
                    + "多节点部署请确认共享存储已挂载到该路径", root, e.getMessage());
            return;
        }

        Path probe = dir.resolve(".write-probe");
        try {
            Files.write(probe, new byte[]{0});
            Files.deleteIfExists(probe);
        } catch (IOException e) {
            log.error("[存储自检] 文件存储根目录不可写：{}（{}）。"
                    + "上传将失败；请检查挂载点权限（容器内为非 root 用户 oa）", root, e.getMessage());
            return;
        }

        checkDiskSpace(dir, root);
    }

    private void checkDiskSpace(Path dir, String root) {
        try {
            long usable = Files.getFileStore(dir).getUsableSpace();
            if (usable < LOW_DISK_THRESHOLD_BYTES) {
                log.warn("[存储自检] 文件存储所在磁盘剩余空间偏低：{}，仅剩 {} GB。"
                                + "5000 在线用户的附件/头像/流程附件增长较快，建议扩容或接入对象存储",
                        root, usable / 1024 / 1024 / 1024);
            } else {
                log.info("[存储自检] 磁盘剩余空间 {} GB", usable / 1024 / 1024 / 1024);
            }
        } catch (IOException e) {
            // 取不到容量不影响启动，忽略即可
            log.debug("[存储自检] 无法读取磁盘容量：{}", e.getMessage());
        }
    }

    /**
     * 集群模式与共享存储的一致性校验：这是本类唯一会拒绝启动的分支。
     */
    private void checkCluster(String mode) {
        if (!clusterEnabled || "shared".equals(mode)) {
            return;
        }

        String message = String.format(
                "[存储自检] 已开启集群模式（flowengine.cluster.enabled=true），但文件存储仍是本机目录（storage-mode=%s）。"
                        + "%n  后果：各节点只能看到自己机器上的文件 —— A 节点上传的附件，B 节点下载 404；"
                        + "OnlyOffice / kkFileView 回调落到另一节点时预览直接失败，且表现为偶发。"
                        + "%n  二选一：%n"
                        + "    1) 把 file.upload.path 指到所有节点共享的挂载点（NFS / CephFS / SMB），"
                        + "并设 flowengine.file.storage-mode=shared；%n"
                        + "    2) 迁移到对象存储（仓库已有 flowengine-common-oss，业务上传链路需改造）。%n"
                        + "  确实要用本地盘硬扛，设 flowengine.file.allow-local-in-cluster=true 显式降级。"
                        + "%n  详见 docs/20261204-5000并发容量设计与实施方案.md 第 5.6 节。",
                mode);

        if (allowLocalInCluster) {
            log.error(message);
            log.error("[存储自检] 已显式降级（allow-local-in-cluster=true），本实例继续启动，"
                    + "但多节点间的文件不一致会持续发生");
            return;
        }

        log.error(message);
        throw new IllegalStateException("[存储自检] 集群模式要求共享文件存储，拒绝启动");
    }
}
