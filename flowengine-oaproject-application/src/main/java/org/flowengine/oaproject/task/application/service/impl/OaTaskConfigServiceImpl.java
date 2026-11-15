package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.oaproject.task.application.service.OaTaskConfigService;
import org.flowengine.oaproject.task.common.constant.OaTaskStatus;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTagPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskFieldDefPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskFormPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskSetPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskStatusConfigPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskTagPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskViewPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTagMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskFieldDefMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskFormMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskSetMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskStatusConfigMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskTagMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskViewMapper;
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
 * @author 陈伟华
 * @since JDK 25
 */
@Service
public class OaTaskConfigServiceImpl implements OaTaskConfigService {

    private static final Set<String> FIELD_TYPES = Set.of("text", "number", "date", "select", "member");

    private final CollabTaskFieldDefMapper fieldMapper;
    private final CollabTaskStatusConfigMapper statusMapper;
    private final CollabTagMapper tagMapper;
    private final CollabTaskTagMapper taskTagMapper;
    private final CollabTaskSetMapper setMapper;
    private final CollabTaskViewMapper viewMapper;
    private final CollabTaskFormMapper formMapper;
    private final ObjectMapper objectMapper;

    public OaTaskConfigServiceImpl(CollabTaskFieldDefMapper fieldMapper,
                                   CollabTaskStatusConfigMapper statusMapper,
                                   CollabTagMapper tagMapper,
                                   CollabTaskTagMapper taskTagMapper,
                                   CollabTaskSetMapper setMapper,
                                   CollabTaskViewMapper viewMapper,
                                   CollabTaskFormMapper formMapper,
                                   ObjectMapper objectMapper) {
        this.fieldMapper = fieldMapper;
        this.statusMapper = statusMapper;
        this.tagMapper = tagMapper;
        this.taskTagMapper = taskTagMapper;
        this.setMapper = setMapper;
        this.viewMapper = viewMapper;
        this.formMapper = formMapper;
        this.objectMapper = objectMapper;
    }

    // ==================== 自定义字段 ====================

    @Override
    public List<CollabTaskFieldDefPO> listFields(Long projectId) {
        return fieldMapper.selectList(Wrappers.<CollabTaskFieldDefPO>lambdaQuery()
                .and(w -> w.isNull(CollabTaskFieldDefPO::getProjectId)
                        .or().eq(projectId != null, CollabTaskFieldDefPO::getProjectId, projectId))
                .eq(CollabTaskFieldDefPO::getEnabled, 1)
                .orderByAsc(CollabTaskFieldDefPO::getSortOrder));
    }

    @Override
    public Long saveField(CollabTaskFieldDefPO po, Long userId) {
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
            fieldMapper.insert(po);
        } else {
            po.setUpdateBy(userId);
            po.setUpdateTime(LocalDateTime.now());
            fieldMapper.updateById(po);
        }
        return po.getId();
    }

    @Override
    public void deleteField(Long id) {
        fieldMapper.deleteById(id);
    }

    @Override
    public String validateCustomFields(Long projectId, Map<String, Object> values) {
        List<CollabTaskFieldDefPO> defs = listFields(projectId);
        Map<String, Object> clean = new HashMap<>();
        for (CollabTaskFieldDefPO def : defs) {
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
    public List<CollabTaskStatusConfigPO> listStatusConfig(Long projectId) {
        return statusMapper.selectList(Wrappers.<CollabTaskStatusConfigPO>lambdaQuery()
                .eq(CollabTaskStatusConfigPO::getProjectId, projectId == null ? 0L : projectId)
                .eq(CollabTaskStatusConfigPO::getEnabled, 1)
                .orderByAsc(CollabTaskStatusConfigPO::getSortOrder));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveStatusConfig(List<CollabTaskStatusConfigPO> configs, Long userId) {
        if (configs == null || configs.isEmpty()) {
            return;
        }
        Long projectId = configs.get(0).getProjectId() == null ? 0L : configs.get(0).getProjectId();
        statusMapper.delete(Wrappers.<CollabTaskStatusConfigPO>lambdaQuery()
                .eq(CollabTaskStatusConfigPO::getProjectId, projectId));
        for (CollabTaskStatusConfigPO c : configs) {
            c.setId(null);
            c.setProjectId(projectId);
            c.setCreateBy(userId);
            c.setCreateTime(LocalDateTime.now());
            statusMapper.insert(c);
        }
    }

    @Override
    public boolean canTransition(Long projectId, Integer from, Integer to) {
        List<CollabTaskStatusConfigPO> configs = listStatusConfig(projectId);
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
        List<CollabTaskStatusConfigPO> configs = listStatusConfig(projectId);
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
    public List<CollabTagPO> listTags() {
        return tagMapper.selectList(Wrappers.<CollabTagPO>lambdaQuery()
                .orderByDesc(CollabTagPO::getUseCount));
    }

    @Override
    public Long saveTag(CollabTagPO po, Long userId) {
        if (po.getName() == null || po.getName().isBlank()) {
            throw new ServiceException("标签名称必填");
        }
        if (po.getId() == null) {
            po.setCreateBy(userId);
            po.setCreateTime(LocalDateTime.now());
            tagMapper.insert(po);
        } else {
            tagMapper.updateById(po);
        }
        return po.getId();
    }

    @Override
    public void deleteTag(Long id) {
        tagMapper.deleteById(id);
        taskTagMapper.delete(Wrappers.<CollabTaskTagPO>lambdaQuery().eq(CollabTaskTagPO::getTagId, id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void tagTask(Long taskId, List<Long> tagIds) {
        List<Long> old = taskTagIds(taskId);
        taskTagMapper.delete(Wrappers.<CollabTaskTagPO>lambdaQuery().eq(CollabTaskTagPO::getTaskId, taskId));
        List<Long> ids = tagIds == null ? List.of() : tagIds;
        for (Long tagId : ids) {
            CollabTaskTagPO rel = new CollabTaskTagPO();
            rel.setTaskId(taskId);
            rel.setTagId(tagId);
            rel.setCreateTime(LocalDateTime.now());
            taskTagMapper.insert(rel);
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
        CollabTagPO tag = tagMapper.selectById(tagId);
        if (tag != null) {
            tag.setUseCount(Math.max(0, (tag.getUseCount() == null ? 0 : tag.getUseCount()) + delta));
            tagMapper.updateById(tag);
        }
    }

    @Override
    public List<Long> taskTagIds(Long taskId) {
        return taskTagMapper.selectList(Wrappers.<CollabTaskTagPO>lambdaQuery()
                        .eq(CollabTaskTagPO::getTaskId, taskId))
                .stream().map(CollabTaskTagPO::getTagId).collect(Collectors.toList());
    }

    // ==================== 任务集 ====================

    @Override
    public List<CollabTaskSetPO> listSets(Long projectId) {
        return setMapper.selectList(Wrappers.<CollabTaskSetPO>lambdaQuery()
                .eq(projectId != null, CollabTaskSetPO::getProjectId, projectId)
                .orderByAsc(CollabTaskSetPO::getSortOrder));
    }

    @Override
    public Long saveSet(CollabTaskSetPO po, Long userId) {
        if (po.getProjectId() == null || po.getName() == null || po.getName().isBlank()) {
            throw new ServiceException("任务集须归属项目且名称必填");
        }
        if (po.getId() == null) {
            po.setCreateBy(userId);
            po.setCreateTime(LocalDateTime.now());
            setMapper.insert(po);
        } else {
            po.setUpdateBy(userId);
            po.setUpdateTime(LocalDateTime.now());
            setMapper.updateById(po);
        }
        return po.getId();
    }

    @Override
    public void deleteSet(Long id) {
        setMapper.deleteById(id);
    }

    // ==================== 保存视图 ====================

    @Override
    public List<CollabTaskViewPO> listViews(Long userId) {
        return viewMapper.selectList(Wrappers.<CollabTaskViewPO>lambdaQuery()
                .eq(CollabTaskViewPO::getUserId, userId)
                .orderByDesc(CollabTaskViewPO::getUpdateTime));
    }

    @Override
    public Long saveView(CollabTaskViewPO po, Long userId) {
        if (po.getName() == null || po.getName().isBlank() || po.getQuery() == null) {
            throw new ServiceException("视图名称与查询条件必填");
        }
        po.setUserId(userId);
        if (po.getId() == null) {
            po.setCreateTime(LocalDateTime.now());
            viewMapper.insert(po);
        } else {
            CollabTaskViewPO existing = viewMapper.selectById(po.getId());
            if (existing == null || !Objects.equals(existing.getUserId(), userId)) {
                throw new ServiceException("视图不存在或无权修改");
            }
            po.setUpdateTime(LocalDateTime.now());
            viewMapper.updateById(po);
        }
        return po.getId();
    }

    @Override
    public void deleteView(Long id, Long userId) {
        CollabTaskViewPO existing = viewMapper.selectById(id);
        if (existing != null && Objects.equals(existing.getUserId(), userId)) {
            viewMapper.deleteById(id);
        }
    }

    // ==================== 收集表单 ====================

    @Override
    public List<CollabTaskFormPO> listForms() {
        return formMapper.selectList(Wrappers.<CollabTaskFormPO>lambdaQuery()
                .orderByDesc(CollabTaskFormPO::getCreateTime));
    }

    @Override
    public Long saveForm(CollabTaskFormPO po, Long userId) {
        if (po.getName() == null || po.getName().isBlank()) {
            throw new ServiceException("表单名称必填");
        }
        if (po.getId() == null) {
            if (po.getToken() == null || po.getToken().isBlank()) {
                po.setToken(java.util.UUID.randomUUID().toString().replace("-", ""));
            }
            po.setCreateBy(userId);
            po.setCreateTime(LocalDateTime.now());
            formMapper.insert(po);
        } else {
            formMapper.updateById(po);
        }
        return po.getId();
    }

    @Override
    public void deleteForm(Long id) {
        formMapper.deleteById(id);
    }

    @Override
    public CollabTaskFormPO formByToken(String token) {
        return formMapper.selectOne(Wrappers.<CollabTaskFormPO>lambdaQuery()
                .eq(CollabTaskFormPO::getToken, token)
                .eq(CollabTaskFormPO::getEnabled, 1));
    }
}