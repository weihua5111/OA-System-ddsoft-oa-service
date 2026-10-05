package org.flowengine.workflow.application.workflow.service;

import cn.hutool.core.io.FileUtil;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowStampMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowStampUsageMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowStampPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowStampUsagePO;
import org.flowengine.workflow.application.workflow.dto.StampUsageDTO;
import org.flowengine.workflow.application.workflow.dto.WorkflowStampDTO;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.FileStorageUtils;
import org.flowengine.common.core.utils.FlowEngineFileUploadUtils;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Stamp service
 */
@Service
@RequiredArgsConstructor
public class WorkflowStampService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(WorkflowStampService.class);

    private final WorkflowStampMapper stampMapper;
    private final WorkflowStampUsageMapper usageMapper;
    private final ProcessOperateLogService processOperateLogService;

    /**
     * 用于把文件IO排除在事务之外后，显式划定数据库部分的边界。
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     */
    private final PlatformTransactionManager transactionManager;

    private static final String CACHE_NAME = "workflow:stamp";

    /**
     * Upload stamp
     */
    public List<WorkflowStampDTO> list(Long userId) {
        List<WorkflowStampPO> stamps = stampMapper.selectByUserId(userId);
        return stamps.stream().map(this::convertToDTO).collect(Collectors.toList());
    }

    /**
     * Get stamp by ID
     */
    @Cacheable(value = CACHE_NAME, key = "'id:' + #stampId")
    public WorkflowStampDTO getById(Long stampId) {
        WorkflowStampPO po = stampMapper.selectById(stampId);
        return convertToDTO(po);
    }

    /**
     * Upload stamp
     *
     * 文件落盘属不可回滚的磁盘IO，原先与方法级事务绑定，慢盘或大文件会把数据库连接
     * 占用到写入完成为止。这里把文件上传移到事务外，数据库写入仍在一个独立事务中。
     * 移除 @Transactional 后缓存清除会在事务提交之后才发生，顺序上更安全。
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     */
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public Long upload(MultipartFile file, String stampName, String stampType, Long userId) throws IOException {
        log.info("Upload stamp: stampName={}, stampType={}, userId={}", stampName, stampType, userId);

        // 事务外：20260729-对齐 doc/FILE_UPLOAD_GUIDE.md：走 FlowEngineFileUploadUtils 统一工具类。
        // 原实现用 FileStorageUtils 自己 transferTo，文件名生成规则、文件名校验、url 生成等都和统一工具类不一致。
        FlowEngineFileUploadUtils.FileUploadResult uploadResult =
            FlowEngineFileUploadUtils.upload(file, FlowEngineFileUploadUtils.MODULE_WORKFLOW);

        return new TransactionTemplate(transactionManager).execute(status -> {
            WorkflowStampPO stamp = new WorkflowStampPO();
            stamp.setUserId(userId);
            stamp.setStampName(stampName);
            stamp.setStampPath(uploadResult.getRelativePath());
            stamp.setStampType(stampType);
            stamp.setIsDefault(false);
            stamp.setWidth(100);
            stamp.setHeight(100);
            stamp.setCreateTime(LocalDateTime.now());
            stamp.setUpdateTime(LocalDateTime.now());

            stampMapper.insert(stamp);
            return stamp.getId();
        });
    }

    /**
     * Update stamp
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public void update(WorkflowStampDTO dto) {
        log.info("Update stamp: id={}", dto.getId());
        WorkflowStampPO stamp = stampMapper.selectById(dto.getId());
        if (stamp == null) {
            throw new WorkflowBusinessException("Stamp not found");
        }

        stamp.setStampName(dto.getStampName());
        stamp.setStampType(dto.getStampType());
        stamp.setWidth(dto.getWidth());
        stamp.setHeight(dto.getHeight());
        stamp.setUpdateTime(LocalDateTime.now());

        stampMapper.updateById(stamp);
    }

    /**
     * Delete stamp
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public void delete(Long stampId) {
        log.info("Delete stamp: stampId={}", stampId);
        WorkflowStampPO stamp = stampMapper.selectById(stampId);
        if (stamp == null) {
            throw new WorkflowBusinessException("Stamp not found");
        }

        if (stamp.getStampPath() != null) {
            FileUtil.del(FileStorageUtils.getBasePath() + stamp.getStampPath());
        }

        stamp.setDelFlag(1);
        stampMapper.updateById(stamp);
    }

    /**
     * Set default stamp
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public void setDefault(Long stampId) {
        log.info("Set default stamp: stampId={}", stampId);
        WorkflowStampPO stamp = stampMapper.selectById(stampId);
        if (stamp == null) {
            throw new WorkflowBusinessException("Stamp not found");
        }

        stampMapper.clearDefaultByUserId(stamp.getUserId());
        stampMapper.setDefault(stampId);
    }

    /**
     * Use stamp
     */
    @Transactional(rollbackFor = Exception.class)
    public Long useStamp(StampUsageDTO dto) {
        log.info("Use stamp: stampId={}, instId={}, userId={}", dto.getStampId(), dto.getInstId(), dto.getUserId());

        WorkflowStampUsagePO usage = new WorkflowStampUsagePO();
        usage.setStampId(dto.getStampId());
        usage.setInstId(dto.getInstId());
        usage.setStepId(dto.getStepId());
        usage.setStampX(dto.getStampX());
        usage.setStampY(dto.getStampY());
        usage.setStampPage(dto.getStampPage() != null ? dto.getStampPage() : 1);
        usage.setUserId(dto.getUserId());
        usage.setCreateTime(LocalDateTime.now());

        usageMapper.insert(usage);

        // 20260729-新增：写操作日志到 fe_wf_operate_log。
        try {
            processOperateLogService.addInstOperateLog(
                    dto.getInstId(), dto.getStepId(), null,
                    "USE_STAMP",
                    dto.getUserId() != null ? String.valueOf(dto.getUserId()) : "unknown", null,
                    "使用签章",
                    null, null, null,
                    String.format("{\"stampId\":%d,\"stampX\":%s,\"stampY\":%s,\"page\":%d}",
                            dto.getStampId(),
                            dto.getStampX() != null ? dto.getStampX().toString() : "null",
                            dto.getStampY() != null ? dto.getStampY().toString() : "null",
                            dto.getStampPage() != null ? dto.getStampPage() : 1));
        } catch (Exception logErr) {
            log.warn("[签章] 操作日志写入失败（不影响盖章）: instId={}, err={}", dto.getInstId(), logErr.getMessage());
        }

        return usage.getId();
    }

    /**
     * Get stamp usage record list
     */
    public List<StampUsageDTO> getUsageList(String instId) {
        List<WorkflowStampUsagePO> usages = usageMapper.selectByInstId(instId);
        return usages.stream().map(this::convertUsageToDTO).collect(Collectors.toList());
    }

    /**
     * Get instance's stamp list
     */
    public List<StampUsageDTO> getInstStamps(String instId) {
        return getUsageList(instId);
    }

    /**
     * Get step's stamp list
     */
    public List<StampUsageDTO> getStepStamps(String instId, String stepId) {
        List<WorkflowStampUsagePO> usages = usageMapper.selectByInstIdAndStepId(instId, stepId);
        return usages.stream().map(this::convertUsageToDTO).collect(Collectors.toList());
    }

    /**
     * Delete stamp usage record
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteUsage(Long usageId) {
        log.info("Delete stamp usage record: usageId={}", usageId);
        WorkflowStampUsagePO usage = new WorkflowStampUsagePO();
        usage.setId(usageId);
        usage.setDelFlag(1);
        usageMapper.updateById(usage);
    }

    private WorkflowStampDTO convertToDTO(WorkflowStampPO po) {
        if (po == null) {
            return null;
        }
        WorkflowStampDTO dto = new WorkflowStampDTO();
        dto.setId(po.getId());
        dto.setUserId(po.getUserId());
        dto.setStampName(po.getStampName());
        dto.setStampPath(po.getStampPath());
        dto.setStampType(po.getStampType());
        dto.setIsDefault(po.getIsDefault());
        dto.setWidth(po.getWidth());
        dto.setHeight(po.getHeight());
        return dto;
    }

    private StampUsageDTO convertUsageToDTO(WorkflowStampUsagePO po) {
        if (po == null) {
            return null;
        }
        StampUsageDTO dto = new StampUsageDTO();
        dto.setId(po.getId());
        dto.setStampId(po.getStampId());
        dto.setInstId(po.getInstId());
        dto.setStepId(po.getStepId());
        dto.setStampX(po.getStampX());
        dto.setStampY(po.getStampY());
        dto.setStampPage(po.getStampPage());
        dto.setUserId(po.getUserId());
        WorkflowStampPO stamp = stampMapper.selectById(po.getStampId());
        if (stamp != null) {
            dto.setStampName(stamp.getStampName());
            dto.setStampPath(stamp.getStampPath());
        }
        return dto;
    }
}
