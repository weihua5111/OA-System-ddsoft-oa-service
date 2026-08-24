package org.flowengine.workflow.infrastructure.service;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.domain.enums.UrgeResultEnum;
import org.flowengine.workflow.domain.enums.UrgeTypeEnum;
import org.flowengine.workflow.infrastructure.workflow.mapper.WfUrgeRecordMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.WfUrgeRecordPO;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 催办基础设施服务
 * 负责催办记录的数据持久化与 Redis 限流操作，属于 Infrastructure 层。
 * 移动自原 domain.service.UrgeDomainService。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
@Service
public class UrgeInfraService {

    private final WfUrgeRecordMapper urgeRecordMapper;
    private final StringRedisTemplate redisTemplate;

    private static final String URGE_LIMIT_KEY_PREFIX = "workflow:urge:limit:";
    private static final int URGE_INTERVAL_MINUTES = 5;
    private static final int SINGLE_URGE_INTERVAL_MINUTES = 2;

    public UrgeInfraService(WfUrgeRecordMapper urgeRecordMapper,
                            @Qualifier("workflowStringRedisTemplate") StringRedisTemplate redisTemplate) {
        this.urgeRecordMapper = urgeRecordMapper;
        this.redisTemplate = redisTemplate;
    }

    public List<UrgeRecord> urgeAllUsers(String instId, String procId, String procKey,
                                         String stepId, String stepName, String taskId,
                                         String urgeUserId, String urgeUserName,
                                         List<String> targetUserIds, List<String> targetUserNames) {
        log.info("催办全部待办人: instId={}, urgeUserId={}, targetCount={}",
                instId, urgeUserId, targetUserIds.size());

        List<UrgeRecord> results = new ArrayList<>();

        if (isGlobalUrgeLimited(instId, urgeUserId)) {
            log.warn("催办间隔限制: instId={}, urgeUserId={}", instId, urgeUserId);
            for (int i = 0; i < targetUserIds.size(); i++) {
                results.add(new UrgeRecord(
                        targetUserIds.get(i),
                        targetUserNames.size() > i ? targetUserNames.get(i) : "",
                        UrgeResultEnum.SKIPPED,
                        "催办间隔限制，请" + URGE_INTERVAL_MINUTES + "分钟后重试"
                ));
            }
            return results;
        }

        for (int i = 0; i < targetUserIds.size(); i++) {
            String targetUserId = targetUserIds.get(i);
            String targetUserName = targetUserNames.size() > i ? targetUserNames.get(i) : "";

            if (isSingleUrgeLimited(instId, urgeUserId, targetUserId)) {
                log.debug("单独催办限制: instId={}, urgeUserId={}, targetUserId={}",
                        instId, urgeUserId, targetUserId);
                results.add(new UrgeRecord(targetUserId, targetUserName,
                        UrgeResultEnum.SKIPPED, "对" + targetUserName + "的催办间隔限制，请" + SINGLE_URGE_INTERVAL_MINUTES + "分钟后重试"));
                continue;
            }

            createUrgeRecord(instId, procId, procKey, stepId, stepName,
                    taskId, urgeUserId, urgeUserName, targetUserId, targetUserName,
                    UrgeTypeEnum.ALL, null);

            recordSingleUrge(instId, urgeUserId, targetUserId);

            results.add(new UrgeRecord(targetUserId, targetUserName,
                    UrgeResultEnum.SUCCESS, "催办成功"));
        }

        recordGlobalUrge(instId, urgeUserId);

        return results;
    }

    public UrgeRecord urgeSingleUser(String instId, String procId, String procKey,
                                     String stepId, String stepName, String taskId,
                                     String urgeUserId, String urgeUserName,
                                     String targetUserId, String targetUserName,
                                     String remark) {
        log.info("单独催办: instId={}, urgeUserId={}, targetUserId={}",
                instId, urgeUserId, targetUserId);

        if (isSingleUrgeLimited(instId, urgeUserId, targetUserId)) {
            log.warn("单独催办间隔限制: instId={}, urgeUserId={}, targetUserId={}",
                    instId, urgeUserId, targetUserId);
            return new UrgeRecord(targetUserId, targetUserName,
                    UrgeResultEnum.SKIPPED, "催办间隔限制，请" + SINGLE_URGE_INTERVAL_MINUTES + "分钟后重试");
        }

        createUrgeRecord(instId, procId, procKey, stepId, stepName,
                taskId, urgeUserId, urgeUserName, targetUserId, targetUserName,
                UrgeTypeEnum.SINGLE, remark);

        recordSingleUrge(instId, urgeUserId, targetUserId);

        return new UrgeRecord(targetUserId, targetUserName,
                UrgeResultEnum.SUCCESS, "催办成功");
    }

    private boolean isGlobalUrgeLimited(String instId, String urgeUserId) {
        String key = URGE_LIMIT_KEY_PREFIX + "global:" + instId + ":" + urgeUserId;
        return Boolean.TRUE.equals(redisTemplate.hasKey(key));
    }

    private boolean isSingleUrgeLimited(String instId, String urgeUserId, String targetUserId) {
        String key = URGE_LIMIT_KEY_PREFIX + "single:" + instId + ":" + urgeUserId + ":" + targetUserId;
        return Boolean.TRUE.equals(redisTemplate.hasKey(key));
    }

    private void recordGlobalUrge(String instId, String urgeUserId) {
        String key = URGE_LIMIT_KEY_PREFIX + "global:" + instId + ":" + urgeUserId;
        redisTemplate.opsForValue().set(key, "1", Duration.ofMinutes(URGE_INTERVAL_MINUTES));
    }

    private void recordSingleUrge(String instId, String urgeUserId, String targetUserId) {
        String key = URGE_LIMIT_KEY_PREFIX + "single:" + instId + ":" + urgeUserId + ":" + targetUserId;
        redisTemplate.opsForValue().set(key, "1", Duration.ofMinutes(SINGLE_URGE_INTERVAL_MINUTES));
    }

    private WfUrgeRecordPO createUrgeRecord(String instId, String procId, String procKey,
                                           String stepId, String stepName, String taskId,
                                           String urgeUserId, String urgeUserName,
                                           String targetUserId, String targetUserName,
                                           UrgeTypeEnum urgeType, String remark) {
        WfUrgeRecordPO record = new WfUrgeRecordPO();
        record.setRecordId(UUID.randomUUID().toString().replace("-", ""));
        record.setInstId(instId);
        record.setProcId(procId);
        record.setProcKey(procKey);
        record.setStepId(stepId);
        record.setStepName(stepName);
        record.setTaskId(taskId);
        record.setUrgeUserId(urgeUserId);
        record.setUrgeUserName(urgeUserName);
        record.setTargetUserId(targetUserId);
        record.setTargetUserName(targetUserName);
        record.setUrgeType(urgeType.getCode());
        record.setUrgeRemark(remark);
        record.setUrgeTime(LocalDateTime.now());
        record.setResultCode(UrgeResultEnum.SUCCESS.getCode());
        record.setResultMsg("催办成功");
        record.setCreateTime(LocalDateTime.now());
        record.setDelFlag(0);

        urgeRecordMapper.insert(record);
        log.debug("催办记录已创建: recordId={}", record.getRecordId());

        return record;
    }

    public List<WfUrgeRecordPO> getUrgeRecords(String instId) {
        return urgeRecordMapper.selectByInstId(instId);
    }

    public List<WfUrgeRecordPO> getRecentUrgeRecords(String instId, int limit) {
        return urgeRecordMapper.selectRecentByInstId(instId, limit);
    }

    public record UrgeRecord(
            String targetUserId,
            String targetUserName,
            UrgeResultEnum result,
            String message
    ) {}
}
