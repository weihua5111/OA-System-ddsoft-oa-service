package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.oaproject.task.application.service.OaTaskConfigService;
import org.flowengine.oaproject.task.common.constant.OaTaskStatus;
import org.flowengine.oaproject.task.domain.model.CollabTag;
import org.flowengine.oaproject.task.domain.model.CollabTaskFieldDef;
import org.flowengine.oaproject.task.domain.model.CollabTaskForm;
import org.flowengine.oaproject.task.domain.model.CollabTaskSet;
import org.flowengine.oaproject.task.domain.model.CollabTaskStatusConfig;
import org.flowengine.oaproject.task.domain.model.CollabTaskTag;
import org.flowengine.oaproject.task.domain.model.CollabTaskView;
import org.flowengine.oaproject.task.domain.repository.CollabTagStorePort;
import org.flowengine.oaproject.task.domain.repository.CollabTaskFieldDefStorePort;
import org.flowengine.oaproject.task.domain.repository.CollabTaskFormStorePort;
import org.flowengine.oaproject.task.domain.repository.CollabTaskSetStorePort;
import org.flowengine.oaproject.task.domain.repository.CollabTaskStatusConfigStorePort;
import org.flowengine.oaproject.task.domain.repository.CollabTaskTagStorePort;
import org.flowengine.oaproject.task.domain.repository.CollabTaskViewStorePort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 任务配置服务实现（P2-01/02/05/06 / P3-08 / P2-15）
 *
 */
@Service
public class OaTaskConfigServiceImpl implements OaTaskConfigService {

    private static final Set<String> FIELD_TYPES = Set.of("text", "number", "date", "select", "member");

    private final CollabTaskFieldDefStorePort fieldPort;
    private final CollabTaskStatusConfigStorePort statusPort;
    private final CollabTagStorePort tagPort;
    private final CollabTaskTagStorePort taskTagPort;
    private final CollabTaskSetStorePort setPort;
    private final CollabTaskViewStorePort viewPort;
    private final CollabTaskFormStorePort formPort;
    private final ObjectMapper objectMapper;

    public OaTaskConfigServiceImpl(CollabTaskFieldDefStorePort fieldPort,
                                   CollabTaskStatusConfigStorePort statusPort,
                                   CollabTagStorePort tagPort,
                                   CollabTaskTagStorePort taskTagPort,
                                   CollabTaskSetStorePort setPort,
                                   CollabTaskViewStorePort viewPort,
                                   CollabTaskFormStorePort formPort,
                                   ObjectMapper objectMapper) {
        this.fieldPort = fieldPort;
        this.statusPort = statusPort;
        this.tagPort = tagPort;
        this.taskTagPort = taskTagPort;
        this.setPort = setPort;
        this.viewPort = viewPort;
        this.formPort = formPort;
        this.objectMapper = objectMapper;
    }

    // ==================== 自定义字段 ====================

    @Override
    public List<CollabTaskFieldDef> listFields(Long projectId) {
        return fieldPort.selectList(Wrappers.<CollabTaskFieldDef>query()
                .and(w -> w.isNull("project_id")
                        .or().eq(projectId != null, "project_id", projectId))
                .eq("enabled", 1)
                .orderByAsc("sort_order"));
    }

    @Override
    public Long saveField(CollabTaskFieldDef po, Long userId) {
        if (po.getFieldKey() == null || !po.getFieldKey().matches("[a-zA-Z][a-zA-Z0-9_]{0,63}")) {
            throw new ServiceException("字段标识须为字母开头的字母数字下划线（≤64位）");
        }
        if (po.getFieldName() == null || po.getFieldName().isBlank()) {
            throw new ServiceException("字段名称必填");
        }
        if (!FIELD_TYPES.contains(po.getFieldType())) {
            throw new ServiceException("字段类型仅支持 text/number/date/select/member");
        }
        if ("select".equals(po.getFieldType()) && (po.getOptions() == null || po.getOptions().isBlank())) {
            throw new ServiceException("下拉字段必须配置选项");
        }
        if (po.getId() == null) {
            po.setCreateBy(userId);
            po.setCreateTime(LocalDateTime.now());
            fieldPort.insert(po);
        } else {
            po.setUpdateBy(userId);
            po.setUpdateTime(LocalDateTime.now());
            fieldPort.updateById(po);
        }
        return po.getId();
    }

    @Override
    public void deleteField(Long id) {
        fieldPort.deleteById(id);
    }

    @Override
    public String validateCustomFields(Long projectId, Map<String, Object> values) {
        List<CollabTaskFieldDef> defs = listFields(projectId);
        Map<String, Object> clean = new HashMap<>();
        for (CollabTaskFieldDef def : defs) {
            Object v = values == null ? null : values.get(def.getFieldKey());
            boolean empty = v == null || (v instanceof String s && s.isBlank());
            if (empty) {
                if (Objects.equals(def.getRequired(), 1)) {
                    throw new ServiceException("自定义字段「" + def.getFieldName() + "」必填");
                }
                continue;
            }
            switch (def.getFieldType()) {
                case "number" -> {
                    try {
                        clean.put(def.getFieldKey(), Double.parseDouble(String.valueOf(v)));
                    } catch (NumberFormatException e) {
                        throw new ServiceException("字段「" + def.getFieldName() + "」须为数字");
                    }
                }
                case "select" -> {
                    List<String> options = parseOptions(def.getOptions());
                    if (!options.contains(String.valueOf(v))) {
                        throw new ServiceException("字段「" + def.getFieldName() + "」取值不在选项内");
                    }
                    clean.put(def.getFieldKey(), v);
                }
                default -> clean.put(def.getFieldKey(), v);
            }
        }
        try {
            return objectMapper.writeValueAsString(clean);
        } catch (Exception e) {
            throw new ServiceException("自定义字段序列化失败");
        }
    }

    private List<String> parseOptions(String json) {
        try {
            return objectMapper.readValue(json, objectMapper.getTypeFactory()
                    .constructCollectionType(List.class, String.class));
        } catch (Exception e) {
            return List.of();
        }
    }

    // ==================== 状态工作流 ====================

    @Override
    public List<CollabTaskStatusConfig> listStatusConfig(Long projectId) {
        return statusPort.selectList(Wrappers.<CollabTaskStatusConfig>query()
                .eq("project_id", projectId == null ? 0L : projectId)
                .eq("enabled", 1)
                .orderByAsc("sort_order"));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveStatusConfig(List<CollabTaskStatusConfig> configs, Long userId) {
        if (configs == null || configs.isEmpty()) {
            return;
        }
        Long projectId = configs.get(0).getProjectId() == null ? 0L : configs.get(0).getProjectId();
        statusPort.delete(Wrappers.<CollabTaskStatusConfig>query()
                .eq("project_id", projectId));
        for (CollabTaskStatusConfig c : configs) {
            c.setId(null);
            c.setProjectId(projectId);
            c.setCreateBy(userId);
            c.setCreateTime(LocalDateTime.now());
            statusPort.insert(c);
        }
    }

    @Override
    public boolean canTransition(Long projectId, Integer from, Integer to) {
        List<CollabTaskStatusConfig> configs = listStatusConfig(projectId);
        if (configs.isEmpty()) {
            return OaTaskStatus.canTransition(from, to);
        }
        return configs.stream()
                .filter(c -> Objects.equals(c.getStatusCode(), from))
                .findFirst()
                .map(c -> splitCodes(c.getTransitions()).contains(to))
                .orElse(false);
    }

    @Override
    public List<Integer> nextStatuses(Long projectId, Integer from) {
        List<CollabTaskStatusConfig> configs = listStatusConfig(projectId);
        if (configs.isEmpty()) {
            List<Integer> out = new ArrayList<>();
            for (int code = 1; code <= 9; code++) {
                if (OaTaskStatus.canTransition(from, code)) {
                    out.add(code);
                }
            }
            return out;
        }
        return configs.stream()
                .filter(c -> Objects.equals(c.getStatusCode(), from))
                .findFirst()
                .map(c -> splitCodes(c.getTransitions()))
                .orElse(List.of());
    }

    private List<Integer> splitCodes(String csv) {
        if (csv == null || csv.isBlank()) {
            return List.of();
        }
        return Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(Integer::valueOf)
                .collect(Collectors.toList());
    }

    // ==================== 标签字典 ====================

    @Override
    public List<CollabTag> listTags() {
        return tagPort.selectList(Wrappers.<CollabTag>query()
                .orderByDesc("use_count"));
    }

    @Override
    public Long saveTag(CollabTag po, Long userId) {
        if (po.getName() == null || po.getName().isBlank()) {
            throw new ServiceException("标签名称必填");
        }
        if (po.getId() == null) {
            po.setCreateBy(userId);
            po.setCreateTime(LocalDateTime.now());
            tagPort.insert(po);
        } else {
            tagPort.updateById(po);
        }
        return po.getId();
    }

    @Override
    public void deleteTag(Long id) {
        tagPort.deleteById(id);
        taskTagPort.delete(Wrappers.<CollabTaskTag>query().eq("tag_id", id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void tagTask(Long taskId, List<Long> tagIds) {
        List<Long> old = taskTagIds(taskId);
        taskTagPort.delete(Wrappers.<CollabTaskTag>query().eq("task_id", taskId));
        List<Long> ids = tagIds == null ? List.of() : tagIds;
        for (Long tagId : ids) {
            CollabTaskTag rel = taskTagPort.create();
            rel.setTaskId(taskId);
            rel.setTagId(tagId);
            rel.setCreateTime(LocalDateTime.now());
            taskTagPort.insert(rel);
        }
        // 使用计数增减（只统计变化量，避免全量重算）
        for (Long tagId : old) {
            if (!ids.contains(tagId)) {
                adjustUseCount(tagId, -1);
            }
        }
        for (Long tagId : ids) {
            if (!old.contains(tagId)) {
                adjustUseCount(tagId, 1);
            }
        }
    }

    private void adjustUseCount(Long tagId, int delta) {
        CollabTag tag = tagPort.selectById(tagId);
        if (tag != null) {
            tag.setUseCount(Math.max(0, (tag.getUseCount() == null ? 0 : tag.getUseCount()) + delta));
            tagPort.updateById(tag);
        }
    }

    @Override
    public List<Long> taskTagIds(Long taskId) {
        return taskTagPort.selectList(Wrappers.<CollabTaskTag>query()
                        .eq("task_id", taskId))
                .stream().map(CollabTaskTag::getTagId).collect(Collectors.toList());
    }

    // ==================== 任务集 ====================

    @Override
    public List<CollabTaskSet> listSets(Long projectId) {
        return setPort.selectList(Wrappers.<CollabTaskSet>query()
                .eq(projectId != null, "project_id", projectId)
                .orderByAsc("sort_order"));
    }

    @Override
    public Long saveSet(CollabTaskSet po, Long userId) {
        if (po.getProjectId() == null || po.getName() == null || po.getName().isBlank()) {
            throw new ServiceException("任务集须归属项目且名称必填");
        }
        if (po.getId() == null) {
            po.setCreateBy(userId);
            po.setCreateTime(LocalDateTime.now());
            setPort.insert(po);
        } else {
            po.setUpdateBy(userId);
            po.setUpdateTime(LocalDateTime.now());
            setPort.updateById(po);
        }
        return po.getId();
    }

    @Override
    public void deleteSet(Long id) {
        setPort.deleteById(id);
    }

    // ==================== 保存视图 ====================

    @Override
    public List<CollabTaskView> listViews(Long userId) {
        return viewPort.selectList(Wrappers.<CollabTaskView>query()
                .eq("user_id", userId)
                .orderByDesc("update_time"));
    }

    @Override
    public Long saveView(CollabTaskView po, Long userId) {
        if (po.getName() == null || po.getName().isBlank() || po.getQuery() == null) {
            throw new ServiceException("视图名称与查询条件必填");
        }
        po.setUserId(userId);
        if (po.getId() == null) {
            po.setCreateTime(LocalDateTime.now());
            viewPort.insert(po);
        } else {
            CollabTaskView existing = viewPort.selectById(po.getId());
            if (existing == null || !Objects.equals(existing.getUserId(), userId)) {
                throw new ServiceException("视图不存在或无权修改");
            }
            po.setUpdateTime(LocalDateTime.now());
            viewPort.updateById(po);
        }
        return po.getId();
    }

    @Override
    public void deleteView(Long id, Long userId) {
        CollabTaskView existing = viewPort.selectById(id);
        if (existing != null && Objects.equals(existing.getUserId(), userId)) {
            viewPort.deleteById(id);
        }
    }

    // ==================== 收集表单 ====================

    @Override
    public List<CollabTaskForm> listForms() {
        return formPort.selectList(Wrappers.<CollabTaskForm>query()
                .orderByDesc("create_time"));
    }

    @Override
    public Long saveForm(CollabTaskForm po, Long userId) {
        if (po.getName() == null || po.getName().isBlank()) {
            throw new ServiceException("表单名称必填");
        }
        if (po.getId() == null) {
            if (po.getToken() == null || po.getToken().isBlank()) {
                po.setToken(java.util.UUID.randomUUID().toString().replace("-", ""));
            }
            po.setCreateBy(userId);
            po.setCreateTime(LocalDateTime.now());
            formPort.insert(po);
        } else {
            formPort.updateById(po);
        }
        return po.getId();
    }

    @Override
    public void deleteForm(Long id) {
        formPort.deleteById(id);
    }

    @Override
    public CollabTaskForm formByToken(String token) {
        return formPort.selectOne(Wrappers.<CollabTaskForm>query()
                .eq("token", token)
                .eq("enabled", 1));
    }
}