package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.oaproject.task.application.service.OaTaskTemplateService;
import org.flowengine.oaproject.task.common.constant.OaTaskStatus;
import org.flowengine.oaproject.task.domain.model.CollabTaskChecklist;
import org.flowengine.oaproject.task.domain.model.CollabTask;
import org.flowengine.oaproject.task.domain.model.CollabTaskTemplate;
import org.flowengine.oaproject.task.domain.repository.CollabTaskChecklistStorePort;
import org.flowengine.oaproject.task.domain.repository.CollabTaskStorePort;
import org.flowengine.oaproject.task.domain.repository.CollabTaskTemplateStorePort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 任务模板服务实现（P2-03）
 *
 * <p>snapshot 结构：{task:{...}}, children:[{task:{...}, children:[...]}], checklists:[{...}]。
 * 日期以源任务 planStart 为基准存偏移天数，实例化时按今天重算。
 *
 */
@Service
public class OaTaskTemplateServiceImpl implements OaTaskTemplateService {

    private final CollabTaskTemplateStorePort templatePort;
    private final CollabTaskStorePort taskPort;
    private final CollabTaskChecklistStorePort checklistPort;
    private final ObjectMapper objectMapper;

    public OaTaskTemplateServiceImpl(CollabTaskTemplateStorePort templatePort,
                                     CollabTaskStorePort taskPort,
                                     CollabTaskChecklistStorePort checklistPort,
                                     ObjectMapper objectMapper) {
        this.templatePort = templatePort;
        this.taskPort = taskPort;
        this.checklistPort = checklistPort;
        this.objectMapper = objectMapper;
    }

    @Override
    public List<CollabTaskTemplate> list(Long projectId) {
        return templatePort.selectList(Wrappers.<CollabTaskTemplate>query()
                .and(w -> w.isNull("project_id")
                        .or().eq(projectId != null, "project_id", projectId))
                .orderByDesc("create_time"));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long saveFromTask(Long taskId, String name, String description, Long userId) {
        CollabTask root = taskPort.selectById(taskId);
        if (root == null) {
            throw new ServiceException("任务不存在: id=" + taskId);
        }
        if (name == null || name.isBlank()) {
            throw new ServiceException("模板名称必填");
        }
        LocalDate base = root.getPlanStart() != null ? root.getPlanStart().toLocalDate() : LocalDate.now();
        ObjectNode snapshot = objectMapper.createObjectNode();
        snapshot.set("root", buildNode(root, base));
        ArrayNode checklists = snapshot.putArray("checklists");
        collectChecklists(taskId, base, checklists);
        CollabTaskTemplate po = templatePort.create();
        po.setName(name);
        po.setDescription(description);
        po.setProjectId(root.getProjectId());
        po.setSnapshot(snapshot.toString());
        po.setCreateBy(userId);
        po.setCreateTime(LocalDateTime.now());
        templatePort.insert(po);
        return po.getId();
    }

    /** 递归构建子树节点（日期转偏移） */
    private ObjectNode buildNode(CollabTask task, LocalDate base) {
        ObjectNode node = objectMapper.createObjectNode();
        node.put("title", task.getTitle());
        node.put("description", task.getDescription());
        node.put("type", task.getType());
        node.put("priority", task.getPriority());
        node.put("estHours", task.getEstHours());
        node.put("weight", task.getWeight());
        node.put("acceptanceCriteria", task.getAcceptanceCriteria());
        node.put("tags", task.getTags());
        node.put("participantIds", task.getParticipantIds());
        node.put("ccIds", task.getCcIds());
        node.put("customFields", task.getCustomFields());
        node.put("startOffset", offset(base, task.getPlanStart()));
        node.put("endOffset", offset(base, task.getPlanEnd()));
        node.put("dueOffset", offset(base, task.getDueDate()));
        ArrayNode children = node.putArray("children");
        taskPort.selectList(Wrappers.<CollabTask>query()
                        .eq("parent_id", task.getId()))
                .forEach(c -> children.add(buildNode(c, base)));
        return node;
    }

    private void collectChecklists(Long taskId, LocalDate base, ArrayNode out) {
        List<CollabTaskChecklist> items = checklistPort.selectList(Wrappers.<CollabTaskChecklist>query()
                .eq("task_id", taskId));
        for (CollabTaskChecklist item : items) {
            ObjectNode n = objectMapper.createObjectNode();
            n.put("title", item.getTitle());
            n.put("checkCycle", item.getCheckCycle());
            n.put("sortOrder", item.getSortOrder());
            n.put("dueOffset", item.getDueDate() == null ? null : ChronoUnit.DAYS.between(base, item.getDueDate()));
            out.add(n);
        }
        taskPort.selectList(Wrappers.<CollabTask>query()
                        .eq("parent_id", taskId))
                .forEach(c -> collectChecklists(c.getId(), base, out));
    }

    private Long offset(LocalDate base, LocalDateTime dt) {
        return dt == null ? null : ChronoUnit.DAYS.between(base, dt.toLocalDate());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long instantiate(Long templateId, Long userId, String userName) {
        CollabTaskTemplate tpl = templatePort.selectById(templateId);
        if (tpl == null) {
            throw new ServiceException("模板不存在: id=" + templateId);
        }
        JsonNode snapshot;
        try {
            snapshot = objectMapper.readTree(tpl.getSnapshot());
        } catch (Exception e) {
            throw new ServiceException("模板快照解析失败");
        }
        LocalDate today = LocalDate.now();
        Map<String, Long> idMap = new HashMap<>();
        Long rootId = createFromNode(snapshot.get("root"), null, today, userId, idMap, 1);
        // 检查项挂到根（模板内子任务检查项按标题匹配简化处理：全部挂根，subTaskId 置空）
        JsonNode checklists = snapshot.get("checklists");
        if (checklists != null && checklists.isArray()) {
            for (JsonNode item : checklists) {
                CollabTaskChecklist ci = checklistPort.create();
                ci.setTaskId(rootId);
                ci.setTitle(item.path("title").asText(""));
                ci.setChecked(0);
                ci.setSortOrder(item.path("sortOrder").asInt(0));
                ci.setCheckCycle(item.path("checkCycle").asText("ONCE"));
                JsonNode due = item.get("dueOffset");
                if (due != null && !due.isNull()) {
                    ci.setDueDate(today.plusDays(due.asLong()));
                }
                ci.setCreateBy(userId);
                ci.setCreateTime(LocalDateTime.now());
                checklistPort.insert(ci);
            }
        }
        return rootId;
    }

    private Long createFromNode(JsonNode node, Long parentId, LocalDate today, Long userId,
                                Map<String, Long> idMap, int level) {
        if (node == null) {
            throw new ServiceException("模板缺少根节点");
        }
        if (level > 5) {
            throw new ServiceException("模板子任务最多支持5层嵌套");
        }
        CollabTask po = taskPort.create();
        po.setTitle(node.path("title").asText("未命名任务"));
        po.setDescription(node.path("description").asText(null));
        po.setType(node.path("type").asText(null));
        po.setPriority(node.path("priority").asInt(2));
        po.setEstHours(node.path("estHours").asInt(0));
        po.setWeight(node.path("weight").asInt(1));
        po.setAcceptanceCriteria(node.path("acceptanceCriteria").asText(null));
        po.setTags(node.path("tags").asText(null));
        po.setParticipantIds(node.path("participantIds").asText(null));
        po.setCcIds(node.path("ccIds").asText(null));
        JsonNode cf = node.get("customFields");
        po.setCustomFields(cf == null || cf.isNull() ? null : cf.toString());
        po.setStatus(OaTaskStatus.PENDING);
        po.setProgress(0);
        po.setReadFlag(0);
        po.setLevel(level);
        po.setParentId(parentId);
        po.setPlanStart(dateFromOffset(today, node.get("startOffset")));
        po.setPlanEnd(dateFromOffset(today, node.get("endOffset")));
        po.setDueDate(dateFromOffset(today, node.get("dueOffset")));
        po.setOwnerId(userId);
        po.setCreatorId(userId);
        po.setCreateBy(userId);
        po.setUpdateBy(userId);
        po.setCreateTime(LocalDateTime.now());
        po.setUpdateTime(LocalDateTime.now());
        po.setTaskNo("CT" + IdWorker.getId());
        taskPort.insert(po);
        if (parentId == null) {
            po.setRootId(po.getId());
            taskPort.updateById(po);
        }
        JsonNode children = node.get("children");
        if (children != null && children.isArray()) {
            for (JsonNode child : children) {
                createFromNode(child, po.getId(), today, userId, idMap, level + 1);
            }
        }
        return po.getId();
    }

    private LocalDateTime dateFromOffset(LocalDate today, JsonNode offset) {
        return offset == null || offset.isNull() ? null : today.plusDays(offset.asLong()).atStartOfDay();
    }

    @Override
    public void delete(Long id) {
        templatePort.deleteById(id);
    }
}