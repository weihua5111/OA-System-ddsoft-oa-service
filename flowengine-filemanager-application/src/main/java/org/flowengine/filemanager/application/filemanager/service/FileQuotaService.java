package org.flowengine.filemanager.application.filemanager.service;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileQuotaRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

/**
 * 20261115-chenweihua：P1-03 用户存储配额服务。
 *
 * <p>已用容量按 fe_file_manager 实时 SUM（不含回收站/已删除/文件夹），不落地存储避免漂移。
 * 配额上限取 fe_file_quota；无记录走配置默认 flowengine.filemanager.quota.default-bytes（默认 -1 不限制，
 * 保证未配置配额时不打断既有上传）。超限在上传落库前拒绝。</p>
 */
@Slf4j
@Service
public class FileQuotaService {

    private static final String SUBJECT_USER = "user";
    /** -1 表示不限制 */
    private static final long UNLIMITED = -1L;

    private final FileQuotaRepository quotaRepository;
    private final FileManagerRepository fileManagerRepository;
    private final long defaultQuotaBytes;

    public FileQuotaService(FileQuotaRepository quotaRepository,
                            FileManagerRepository fileManagerRepository,
                            @Value("${flowengine.filemanager.quota.default-bytes:-1}") long defaultQuotaBytes) {
        this.quotaRepository = quotaRepository;
        this.fileManagerRepository = fileManagerRepository;
        this.defaultQuotaBytes = defaultQuotaBytes;
    }

    /**
     * 查询用户配额概览：已用 / 上限 / 是否 unlimited。
     */
    public Map<String, Object> getQuota(String userId) {
        long used = fileManagerRepository.sumFileSizeByCreateBy(userId);
        Long configured = quotaRepository.findQuotaBytes(SUBJECT_USER, userId);
        long limit = configured != null ? configured : defaultQuotaBytes;
        Map<String, Object> result = new HashMap<>();
        result.put("used", used);
        result.put("limit", limit);
        result.put("unlimited", limit == UNLIMITED);
        result.put("percent", limit > 0 ? Math.min(100, Math.round(used * 100.0 / limit)) : 0);
        return result;
    }

    /**
     * 上传落库前校验：已用 +  incoming 是否超上限。超限抛 ServiceException 拒绝。
     * 不限制（-1）时直接放行。
     */
    public void checkQuota(String userId, long incomingBytes) {
        Long configured = quotaRepository.findQuotaBytes(SUBJECT_USER, userId);
        long limit = configured != null ? configured : defaultQuotaBytes;
        if (limit == UNLIMITED) {
            return;
        }
        long used = fileManagerRepository.sumFileSizeByCreateBy(userId);
        if (used + incomingBytes > limit) {
            log.warn("[配额] 超出存储上限: userId={}, used={}, incoming={}, limit={}", userId, used, incomingBytes, limit);
            throw new ServiceException("存储空间不足，已超出配额上限，请清理文件或联系管理员扩容");
        }
    }

    /**
     * 设置用户配额（管理操作）。quotaBytes=-1 表示不限制。
     */
    public void setQuota(String userId, long quotaBytes, String operator) {
        if (quotaBytes < UNLIMITED) {
            throw new ServiceException("配额非法：-1 表示不限制，其余须 >= 0");
        }
        quotaRepository.upsert(SUBJECT_USER, userId, quotaBytes, operator);
        log.info("[配额] 设置用户配额: userId={}, quotaBytes={}, operator={}", userId, quotaBytes, operator);
    }
}