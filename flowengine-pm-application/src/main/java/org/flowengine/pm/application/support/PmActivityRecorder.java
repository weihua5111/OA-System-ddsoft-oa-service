package org.flowengine.pm.application.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.pm.domain.model.entity.PmActivity;
import org.flowengine.pm.domain.repository.PmActivityRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 活动/审计记录器（20261127-chenweihua）
 * <p>
 * append-only：只 insert 与查询，仓储不暴露 update/delete。字段级 before→after diff。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PmActivityRecorder {

    private static final ObjectMapper MAPPER = new ObjectMapper().registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule()).disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private final PmActivityRepository activityRepository;

    public static Map<String, Object> diff(String field, Object before, Object after) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("field", field);
        m.put("before", before);
        m.put("after", after);
        return m;
    }

    /** 值变化才记 diff */
    public static void addIfChanged(List<Map<String, Object>> diffs, String field, Object before, Object after) {
        if (!Objects.equals(before, after)) {
            diffs.add(diff(field, before, after));
        }
    }

    public void record(Long projectId, String targetType, Long targetId, String action, List<Map<String, Object>> diffs) {
        PmActivity a = new PmActivity();
        a.setProjectId(projectId);
        a.setTargetType(targetType);
        a.setTargetId(targetId);
        a.setAction(action);
        try {
            a.setFieldDiffs(diffs == null || diffs.isEmpty() ? null : MAPPER.writeValueAsString(diffs));
        } catch (Exception e) {
            log.error("[PmActivity] diff 序列化失败", e);
        }
        a.setOperatorId(LoginHelper.getUserId());
        a.setOperatorName(LoginHelper.getNickName());
        a.setTenantId(LoginHelper.getTenantId());
        a.setCreateTime(LocalDateTime.now());
        activityRepository.insert(a);
    }

    public List<Map<String, Object>> newDiffs() {
        return new ArrayList<>();
    }
}