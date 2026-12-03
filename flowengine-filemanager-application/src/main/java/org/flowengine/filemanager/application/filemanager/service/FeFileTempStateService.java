package org.flowengine.filemanager.application.filemanager.service;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.file.FileReferenceMarker;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.TempFileRef;
import org.flowengine.filemanager.domain.model.filemanager.repository.TempFileStateRepository;
import org.flowengine.filemanager.domain.service.filemanager.FileStorage;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 统一上传入口的"临时态"维护。
 *
 * <p>生命周期：统一入口上传成功 → {@link #markTemp} 打 temp=1 → 业务登记成功
 * {@link #markReferenced} 置 0 → 未登记且超过 72h 的由 {@link #purgeExpired} 回收行 + 物理文件。
 * 这样即使业务登记失败，也不会永久占用磁盘。</p>
 */
@Slf4j
@Service
public class FeFileTempStateService implements FileReferenceMarker {

    /** 临时态保留时长（小时）。短了会把"上传后慢慢填表单"的正常场景误删，长了磁盘压力大。 */
    private static final int TEMP_RETENTION_HOURS = 72;

    /** 单轮回收上限：避免一次扫表把连接池占满，剩下的下一轮继续。 */
    private static final int MAX_PURGE_BATCH = 200;

    private final TempFileStateRepository tempFileStateRepository;

    private final FileStorage fileStorage;

    public FeFileTempStateService(TempFileStateRepository tempFileStateRepository, FileStorage fileStorage) {
        this.tempFileStateRepository = tempFileStateRepository;
        this.fileStorage = fileStorage;
    }

    /**
     * 标记为临时态（仅统一入口的"纯上传"场景调用；文件管理器里带 parentId 的落盘不进临时态）。
     */
    public void markTemp(Long fileId) {
        if (fileId == null) {
            return;
        }
        tempFileStateRepository.markTemp(fileId);
    }

    @Override
    public int markReferenced(String fileHref) {
        if (fileHref == null || fileHref.isBlank()) {
            return 0;
        }
        // 统一入口返回的 fileHref 带前导斜杠，业务表里存的常常是去掉斜杠的相对路径，
        // 两种写法都认，避免"明明登记了却没置 0"。
        String normalized = fileHref.trim();
        String withoutSlash = normalized.startsWith("/") ? normalized.substring(1) : normalized;
        String withSlash = normalized.startsWith("/") ? normalized : "/" + normalized;
        return tempFileStateRepository.markReferenced(withSlash, withoutSlash);
    }

    /**
     * 回收超过保留期的临时态文件：先删物理文件再删台账行。
     *
     * <p>单次上限 200 条，避免一次任务扫表把连接池占满；剩下的下一轮继续。</p>
     *
     * @return 实际回收条数
     */
    public int purgeExpired() {
        LocalDateTime before = LocalDateTime.now().minusHours(TEMP_RETENTION_HOURS);
        List<TempFileRef> expired = tempFileStateRepository.selectExpired(before, MAX_PURGE_BATCH);
        int purged = 0;
        for (TempFileRef ref : expired) {
            try {
                // 物理文件按 file_path 优先、file_href 兜底解析，找不到就只删行（文件可能早被手工删了）
                String physical = fileStorage.resolvePhysicalPath(ref.getFilePath(), ref.getFileHref());
                if (physical != null) {
                    fileStorage.delete(physical);
                }
                tempFileStateRepository.deleteById(ref.getId());
                purged++;
            } catch (Exception e) {
                // 单条失败不影响其它条，留给下一轮重试
                log.warn("[TempCleanup] 回收失败: id={}, href={}, err={}", ref.getId(), ref.getFileHref(), e.getMessage());
            }
        }
        if (purged > 0) {
            log.info("[TempCleanup] 回收临时态文件 {} 条（阈值 {} 小时）", purged, TEMP_RETENTION_HOURS);
        }
        return purged;
    }
}
