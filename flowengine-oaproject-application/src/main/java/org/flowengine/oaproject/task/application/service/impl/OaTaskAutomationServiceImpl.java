package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.oaproject.task.application.dto.OaTaskNotifyCreateDTO;
import org.flowengine.oaproject.task.application.service.OaTaskAutomationService;
import org.flowengine.oaproject.task.application.service.OaTaskNotifyService;
import org.flowengine.oaproject.task.common.constant.OaTaskStatus;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskAutomationLogPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskAutomationPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskAutomationLogMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskAutomationMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 自动化规则引擎实现（P2-12）
 *
 * <p>触发器：status_change（可配 from/to）/ created / due；
 * 动作：notify / set_field（优先级/风险级）/ assign / create_subtask。
 * 每次执行落日志（成功/失败+原因），失败不中断主流程。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
public class OaTaskAutomationServiceImpl implements OaTaskAutomationService {

    private static final Logger log = LoggerFactory.getLogger(OaTaskAutomationServiceImpl.class);

    private final CollabTaskAutomationMapper ruleMapper;
    private final CollabTaskAutomationLogMapper logMapper;
    private final CollabTaskMapper taskMapper;
    private final OaTaskNotifyService notifyService;
    private final ObjectMapper objectMapper;

    public OaTaskAutomationServiceImpl(CollabTaskAutomationMapper ruleMapper,
                                       CollabTaskAutomationLogMapper logMapper,
                                       CollabTaskMapper taskMapper,
                                       OaTaskNotifyService notifyService,
                                       ObjectMapper objectMapper) {
        this.ruleMapper = ruleMapper;
        this.logMapper = logMapper;
        this.taskMapper = taskMapper;
        this.notifyService = notifyService;
        this.objectMapper = objectMapper;
    }

    @Override
    public List<CollabTaskAutomationPO> list(Long projectId) {
        return ruleMapper.selectList(Wrappers.<CollabTaskAutomationPO>lambdaQuery()
                .and(w -> w.isNull(CollabTaskAutomationPO::getProjectId)
                        .or().eq(projectId != null, CollabTaskAutomationPO::getProjectId, projectId))
                .orderByDesc(CollabTaskAutomationPO::getCreateTime));
    }

    @Override
    public Long save(CollabTaskAutomationPO po, Long userId) {
        if (po.getName() == null || po.getName().isBlank()) {
            throw new org.flowengine.common.core.exception.ServiceException("规则名称必填");
        }
        if (po.getTriggerType() == null || po.getActionType() == null) {
            throw new org.flowengine.common.core.exception.ServiceException("触发器与动作类型必填");
        }
        if (po.getId() == null) {
            po.setCreateBy(userId);
            po.setCreateTime(LocalDateTime.now());
            ruleMapper.insert(po);
        } else {
            po.setUpdateBy(userId);
            po.setUpdateTime(LocalDateTime.now());
            ruleMapper.updateById(po);
        }
        return po.getId();
    }

    @Override
    public void delete(Long id) {
        ruleMapper.deleteById(id);
    }

    @Override
    public void onTaskEvent(CollabTaskPO task, String eventType, Map<String, Object> context) {
        List<CollabTaskAutomationPO> rules = ruleMapper.selectList(Wrappers.<CollabTaskAutomationPO>lambdaQuery()
                .eq(CollabTaskAutomationPO::getEnabled, 1)
                .eq(CollabTaskAutomationPO::getTriggerType, eventType)
                .and(w -> w.isNull(CollabTaskAutomationPO::getProjectId)
                        .or().eq(CollabTaskAutomationPO::getProjectId, task.getProjectId())));
        for (CollabTaskAutomationPO rule : rules) {
            try {
                if (!matchesTrigger(rule, context)) {
                    continue;
                }
                executeAction(rule, task);
                writeLog(rule.getId(), task.getId(), "success", null);
            } catch (Exception e) {
                log.error("[P2-12] 自动化规则执行失败 ruleId={} taskId={}", rule.getId(), task.getId(), e);
                writeLog(rule.getId(), task.getId(), "fail", e.getMessage());
            }
        }
    }

    private boolean matchesTrigger(CollabTaskAutomationPO rule, Map<String, Object> context) {
        JsonNode cfg = parse(rule.getTriggerConfig());
        if (cfg == null || cfg.isEmpty()) {
            return true;
        }
        if (cfg.has("to") && !Objects.equals(cfg.get("to").asInt(), context.get("to"))) {
            return false;
        }
        if (cfg.has("from") && !Objects.equals(cfg.get("from").asInt(), context.get("from"))) {
            return false;
        }
        return true;
    }

    private void executeAction(CollabTaskAutomationPO rule, CollabTaskPO task) {
        JsonNode cfg = parse(rule.getActionConfig());
        switch (rule.getActionType()) {
            case "notify" -> {
                Long target = cfg != null && cfg.has("assigneeId") ? cfg.get("assigneeId").asLong() : task.getOwnerId();
                String title = cfg != null && cfg.has("title") ? cfg.get("title").asText() : "自动化提醒";
                String content = cfg != null && cfg.has("content") ? cfg.get("content").asText() : "任务「" + task.getTitle() + "」触发规则「" + rule.getName() + "」";
                if (target != null) {
                    notifyService.sendBatch(List.of(new OaTaskNotifyCreateDTO(target, task.getId(), title, content,
                            "system", 1, "automation", task.getId(), "automation:" + rule.getId() + ":" + task.getId())));
                }
            }
            case "set_field" -> {
                if (cfg == null || !cfg.has("fieldKey")) {
                    throw new IllegalArgumentException("set_field 动作缺少 fieldKey");
                }
                String key = cfg.get("fieldKey").asText();
                CollabTaskPO upd = new CollabTaskPO();
                upd.setId(task.getId());
                if ("priority".equals(key)) {
                    upd.setPriority(cfg.get("value").asInt());
                } else if ("riskLevel".equals(key)) {
                    upd.setRiskLevel(cfg.get("value").asInt());
                } else {
                    throw new IllegalArgumentException("set_field 仅支持 priority/riskLevel");
                }
                upd.setUpdateTime(LocalDateTime.now());
                taskMapper.updateById(upd);
            }
            case "assign" -> {
                if (cfg == null || !cfg.has("assigneeId")) {
                    throw new IllegalArgumentException("assign 动作缺少 assigneeId");
                }
                CollabTaskPO upd = new CollabTaskPO();
                upd.setId(task.getId());
                upd.setOwnerId(cfg.get("assigneeId").asLong());
                upd.setUpdateTime(LocalDateTime.now());
                taskMapper.updateById(upd);
            }
            case "create_subtask" -> {
                CollabTaskPO sub = new CollabTaskPO();
                sub.setTitle(cfg != null && cfg.has("subtaskTitle") ? cfg.get("subtaskTitle").asText() : "自动化子任务");
                sub.setParentId(task.getId());
                sub.setRootId(task.getRootId() == null ? task.getId() : task.getRootId());
                sub.setLevel((task.getLevel() == null ? 1 : task.getLevel()) + 1);
                sub.setStatus(OaTaskStatus.PENDING);
                sub.setPriority(task.getPriority());
                sub.setProgress(0);
                sub.setReadFlag(0);
                sub.setOwnerId(task.getOwnerId());
                sub.setCreatorId(task.getCreatorId());
                sub.setCreateBy(task.getCreatorId());
                sub.setUpdateBy(task.getCreatorId());
                sub.setCreateTime(LocalDateTime.now());
                sub.setUpdateTime(LocalDateTime.now());
                sub.setTaskNo("CT" + IdWorker.getId());
                taskMapper.insert(sub);
            }
            default -> throw new IllegalArgumentException("未知动作类型: " + rule.getActionType());
        }
    }

    private JsonNode parse(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readTree(json);
        } catch (Exception e) {
            return null;
        }
    }

    private void writeLog(Long ruleId, Long taskId, String result, String message) {
        CollabTaskAutomationLogPO po = new CollabTaskAutomationLogPO();
        po.setRuleId(ruleId);
        po.setTaskId(taskId);
        po.setResult(result);
        po.setMessage(message == null ? null : message.substring(0, Math.min(message.length(), 480)));
        po.setCreateTime(LocalDateTime.now());
        logMapper.insert(po);
    }

    @Override
    public List<Map<String, Object>> logs(Long ruleId, int limit) {
        List<CollabTaskAutomationLogPO> rows = logMapper.selectList(Wrappers.<CollabTaskAutomationLogPO>lambdaQuery()
                .eq(ruleId != null, CollabTaskAutomationLogPO::getRuleId, ruleId)
                .orderByDesc(CollabTaskAutomationLogPO::getCreateTime)
                .last("LIMIT " + Math.max(1, Math.min(limit, 200))));
        List<Map<String, Object>> out = new ArrayList<>();
        for (CollabTaskAutomationLogPO r : rows) {
            Map<String, Object> row = new HashMap<>();
            row.put("id", r.getId());
            row.put("ruleId", r.getRuleId());
            row.put("taskId", r.getTaskId());
            row.put("result", r.getResult());
            row.put("message", r.getMessage());
            row.put("createTime", r.getCreateTime());
            out.add(row);
        }
        return out;
    }
}