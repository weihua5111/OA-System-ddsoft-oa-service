package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.oaproject.task.application.dto.OaTaskAuditCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskAuditVO;
import org.flowengine.oaproject.task.application.dto.OaTaskVO;
import org.flowengine.oaproject.task.application.service.OaTaskAuditService;
import org.flowengine.oaproject.task.application.service.OaTaskLogService;
import org.flowengine.oaproject.task.application.service.OaTaskService;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskAuditPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskAuditMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 任务提交审计服务实现（B-P1-02）
 *
 * <p>执行人提交完成申请时：自动校验必填交付物是否齐全，捕获任务全字段快照，
 * 记录审批轨迹，全程留痕，供验收/追溯使用。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
public class OaTaskAuditServiceImpl implements OaTaskAuditService {

    /** 待校验 */
    private static final int CHECK_PENDING = 0;
    /** 通过 */
    private static final int CHECK_PASS = 1;
    /** 未通过 */
    private static final int CHECK_FAIL = 2;

    private final CollabTaskAuditMapper auditMapper;
    private final OaTaskService taskService;
    private final ObjectMapper objectMapper;
    private final OaTaskLogService taskLogService;

    public OaTaskAuditServiceImpl(CollabTaskAuditMapper auditMapper,
                                  OaTaskService taskService,
                                  ObjectMapper objectMapper,
                                  OaTaskLogService taskLogService) {
        this.auditMapper = auditMapper;
        this.taskService = taskService;
        this.objectMapper = objectMapper;
        this.taskLogService = taskLogService;
    }

    @Override
    public Long submit(OaTaskAuditCreateDTO dto, Long userId, String userName) {
        OaTaskVO task = taskService.getTaskDetail(dto.taskId());
        if (task == null) {
            throw new com.baomidou.mybatisplus.core.exceptions.MybatisPlusException("任务不存在: id=" + dto.taskId());
        }

        List<String> deliverables = dto.deliverableList() == null ? List.of() : dto.deliverableList();
        boolean pass = !deliverables.isEmpty();
        String detail = pass ? null : "必填交付物清单为空，请补充后再提交";

        CollabTaskAuditPO po = new CollabTaskAuditPO();
        po.setTaskId(dto.taskId());
        po.setSubmitNote(dto.submitNote());
        po.setDeliverableList(writeList(deliverables));
        po.setCheckResult(pass ? CHECK_PASS : CHECK_FAIL);
        po.setCheckDetail(detail);
        po.setSnapshot(writeMap(snapshotOf(task)));
        po.setAuditTrajectory(writeList(List.of(
                LocalDateTime.now() + " 提交申请(" + userName + ")，自动校验" + (pass ? "通过" : "未通过")
        )));
        po.setSubmitterId(userId);
        po.setSubmitterName(userName);
        po.setSubmitTime(LocalDateTime.now());
        auditMapper.insert(po);
        // 20261120-chenweihua 补操作日志：提交审计
        taskLogService.record(dto.taskId(), "audit", "提交审计", null,
                pass ? "校验通过" : "校验未通过", userId, userName);
        return po.getId();
    }

    @Override
    public List<OaTaskAuditVO> listByTask(Long taskId) {
        return auditMapper.selectList(new LambdaQueryWrapper<CollabTaskAuditPO>()
                        .eq(CollabTaskAuditPO::getTaskId, taskId)
                        .orderByDesc(CollabTaskAuditPO::getId))
                .stream().map(this::toVO).collect(Collectors.toList());
    }

    @Override
    public OaTaskAuditVO detail(Long id) {
        CollabTaskAuditPO po = auditMapper.selectById(id);
        if (po == null) {
            throw new com.baomidou.mybatisplus.core.exceptions.MybatisPlusException("审计记录不存在: id=" + id);
        }
        return toVO(po);
    }

    /** 提交时全字段快照（取关键字段）。 */
    private Map<String, Object> snapshotOf(OaTaskVO task) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", task.id());
        map.put("title", task.title());
        map.put("status", task.status());
        map.put("progress", task.progress());
        map.put("ownerId", task.ownerId());
        map.put("planStart", task.planStart());
        map.put("planEnd", task.planEnd());
        map.put("estHours", task.estHours());
        map.put("actualHours", task.actualHours());
        return map;
    }

    private String writeList(List<String> list) {
        try {
            return list == null ? "[]" : objectMapper.writeValueAsString(list);
        } catch (Exception e) {
            return "[]";
        }
    }

    private String writeMap(Map<String, Object> map) {
        try {
            return objectMapper.writeValueAsString(map);
        } catch (Exception e) {
            return "{}";
        }
    }

    private List<String> readList(String json) {
        if (!StringUtils.hasText(json)) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {
            });
        } catch (Exception e) {
            return List.of();
        }
    }

    private Map<String, Object> readMap(String json) {
        if (!StringUtils.hasText(json)) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {
            });
        } catch (Exception e) {
            return Map.of();
        }
    }

    private OaTaskAuditVO toVO(CollabTaskAuditPO po) {
        return new OaTaskAuditVO(
                po.getId(),
                po.getTaskId(),
                po.getSubmitNote(),
                readList(po.getDeliverableList()),
                po.getCheckResult(),
                po.getCheckDetail(),
                readMap(po.getSnapshot()),
                readList(po.getAuditTrajectory()),
                po.getSubmitterId(),
                po.getSubmitterName(),
                po.getSubmitTime(),
                checkName(po.getCheckResult())
        );
    }

    private String checkName(Integer checkResult) {
        if (checkResult == null) {
            return "";
        }
        return switch (checkResult) {
            case CHECK_PENDING -> "待校验";
            case CHECK_PASS -> "通过";
            case CHECK_FAIL -> "未通过";
            default -> "未知";
        };
    }
}