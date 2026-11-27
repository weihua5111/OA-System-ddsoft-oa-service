package org.flowengine.pm.application.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.pm.domain.model.entity.PmRecycle;
import org.flowengine.pm.domain.repository.PmRecycleRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 回收批次记录器（20261127-chenweihua）：软删前后写 pm_recycle，使风险/问题/变更/里程碑/文档
 * 与项目、任务一样可在回收站恢复。级联键必须是 PmRecycleRepository 白名单表名。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PmRecycleRecorder {

    private static final ObjectMapper MAPPER = new ObjectMapper().registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule()).disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private final PmRecycleRepository recycleRepository;

    public void record(Long projectId, String targetType, Long targetId, String targetName, Map<String, List<Long>> cascade) {
        PmRecycle r = new PmRecycle();
        r.setProjectId(projectId);
        r.setTargetType(targetType);
        r.setTargetId(targetId);
        r.setTargetName(targetName);
        try {
            r.setCascadeJson(MAPPER.writeValueAsString(cascade));
        } catch (Exception e) {
            log.error("[PmRecycle] 级联清单序列化失败", e);
        }
        r.setDeletedBy(LoginHelper.getUserId());
        r.setDeletedName(LoginHelper.getNickName());
        r.setDeletedAt(LocalDateTime.now());
        r.setTenantId(LoginHelper.getTenantId());
        r.setCreateTime(LocalDateTime.now());
        recycleRepository.insert(r);
    }
}