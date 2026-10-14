package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.workflow.UserStampPng;
import org.flowengine.workflow.domain.model.workflow.UserStampUsage;
import org.flowengine.workflow.domain.repository.UserStampPngRepository;
import org.flowengine.workflow.domain.repository.UserStampUsageRepository;
import org.flowengine.workflow.domain.gateway.OssUploadGateway;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * User stamp service
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class UserStampService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(UserStampService.class);

    private final UserStampPngRepository userStampPngRepository;
    private final UserStampUsageRepository userStampUsageRepository;
    private final OssUploadGateway ossUploadGateway;

    /**
     * 用于把网络IO排除在事务之外后，显式划定数据库部分的边界。
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     */
    private final PlatformTransactionManager transactionManager;

    public List<UserStampPng> getStampListByUserId(String userId) {
        log.info("Get user stamp list: userId={}", userId);
        if (userId == null || userId.isEmpty()) {
            return new ArrayList<>();
        }
        return userStampPngRepository.selectListByUserId(userId);
    }

    public UserStampPng getStampById(Long id) {
        return userStampPngRepository.selectById(id);
    }

    public UserStampPng getUserStamp(String userId) {
        log.info("Get user stamp: userId={}", userId);
        if (userId == null || userId.isEmpty()) {
            return null;
        }
        return userStampPngRepository.selectDefaultByUserId(userId);
    }

    /**
     * 上传印章
     *
     * 读取文件字节与 OSS 上传都是不可回滚的网络IO，原先被包在事务里，
     * 一次慢上传会把数据库连接一直占用到上传结束为止。这里把IO移到事务外，
     * 仅保留「清除旧默认 + 落库」这一段的原子性。
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     */
    public Long uploadStamp(MultipartFile file, String stampName, String type,
                           Integer isDefault, String userId, String validFrom, String validTo) throws IOException {
        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null || (!originalFilename.toLowerCase().endsWith(".png")
                && !originalFilename.toLowerCase().endsWith(".jpg")
                && !originalFilename.toLowerCase().endsWith(".jpeg")
                && !originalFilename.toLowerCase().endsWith(".gif"))) {
            throw new IllegalArgumentException("Only PNG/JPG/GIF format stamp images are supported");
        }
        if (file.getSize() > 5 * 1024 * 1024) {
            throw new IllegalArgumentException("Stamp image size cannot exceed 5MB");
        }

        String ext = originalFilename.substring(originalFilename.lastIndexOf("."));
        String fileName = "stamp/" + userId + "/" + System.currentTimeMillis() + ext;

        // 事务外：读取字节内容并完成OSS上传
        byte[] bytes = file.getBytes();
        // 使用统一OSS上传服务落地文件，确保印章URL可真实访问，避免“上传成功但仅存占位路径”。
        String stampUrl = ossUploadGateway.upload(bytes, fileName, originalFilename);

        return new TransactionTemplate(transactionManager).execute(status -> {
            if (isDefault != null && isDefault == 1) {
                userStampPngRepository.clearDefaultByUserId(userId);
            }

            UserStampPng stamp = new UserStampPng();
            stamp.setUserId(userId);
            stamp.setStampName(stampName);
            stamp.setStampUrl(stampUrl);
            stamp.setIsDefault(isDefault != null ? isDefault : 0);
            stamp.setCreateTime(LocalDateTime.now());
            stamp.setDelFlag(0);

            Long stampId = userStampPngRepository.insert(stamp).getId();
            log.info("Stamp uploaded successfully: id={}, userId={}, url={}", stampId, userId, stampUrl);

            return stampId;
        });
    }

    @Transactional(rollbackFor = Exception.class)
    public void saveUserStamp(Map<String, Object> params, String userId) {
        String stampUserId = (String) params.get("userId");
        String stampName = (String) params.get("stampName");
        String stampUrl = (String) params.get("stampUrl");
        Integer isDefault = params.get("isDefault") != null ? Integer.parseInt(params.get("isDefault").toString()) : 0;

        if (isDefault == 1) {
            userStampPngRepository.clearDefaultByUserId(stampUserId);
        }

        UserStampPng stamp = new UserStampPng();
        stamp.setUserId(stampUserId);
        stamp.setStampName(stampName);
        stamp.setStampUrl(stampUrl);
        stamp.setIsDefault(isDefault);
        stamp.setCreateTime(LocalDateTime.now());
        stamp.setDelFlag(0);

        userStampPngRepository.insert(stamp);
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateStamp(Long id, Map<String, Object> data) {
        UserStampPng stamp = userStampPngRepository.selectById(id);
        if (stamp == null) {
            throw new WorkflowBusinessException("Stamp not found");
        }
        if (data.containsKey("name")) {
            stamp.setStampName((String) data.get("name"));
        }
        if (data.containsKey("isDefault")) {
            Object v = data.get("isDefault");
            Integer isDefault;
            if (v instanceof Boolean) {
                isDefault = ((Boolean) v) ? 1 : 0;
            } else {
                isDefault = Integer.parseInt(String.valueOf(v));
            }
            if (isDefault == 1) {
                userStampPngRepository.clearDefaultByUserId(stamp.getUserId());
            }
            stamp.setIsDefault(isDefault);
        }
        userStampPngRepository.updateById(stamp);
        log.info("Stamp updated successfully: id={}", id);
    }

    @Transactional(rollbackFor = Exception.class)
    public void setDefaultStamp(Long id, String userId) {
        userStampPngRepository.clearDefaultByUserId(userId);
        userStampPngRepository.setDefaultById(id);
        log.info("Set default stamp: id={}, userId={}", id, userId);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteStamp(Long id, String userId) {
        log.info("Delete user stamp: id={}, userId={}", id, userId);
        userStampPngRepository.deleteByIdAndUserId(id, userId);
    }

    @Transactional(rollbackFor = Exception.class)
    public void recordStampUsage(String stampId, String businessType, String businessId, String userId) {
        UserStampUsage usage = new UserStampUsage();
        usage.setStampId(Long.parseLong(stampId));
        usage.setBusinessType(businessType);
        usage.setBusinessId(businessId);
        usage.setUserId(userId);
        usage.setUseTime(LocalDateTime.now());
        usage.setCreateTime(LocalDateTime.now());
        usage.setDelFlag(0);
        userStampUsageRepository.insert(usage);
        log.info("Stamp usage recorded: stampId={}, businessType={}, businessId={}", stampId, businessType, businessId);
    }

    public List<Map<String, Object>> getStampUsageListByUserId(String userId, String businessType, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        return userStampUsageRepository.selectUsageListByUserId(userId, businessType, offset, pageSize);
    }

    public List<Map<String, Object>> getStampUsageListByInstance(String instanceId, String stepId) {
        return userStampUsageRepository.selectByInstance(instanceId, stepId);
    }

    public List<Map<String, Object>> getStampListByBusiness(String businessType, String businessId) {
        return userStampUsageRepository.selectByBusiness(businessType, businessId);
    }

    public List<Map<String, Object>> getStampUsageListByInstanceAndStep(String instanceId, String stepId) {
        return userStampUsageRepository.selectByInstanceAndStep(instanceId, stepId);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteStampUsage(Long id) {
        userStampUsageRepository.deleteById(id);
    }
}
