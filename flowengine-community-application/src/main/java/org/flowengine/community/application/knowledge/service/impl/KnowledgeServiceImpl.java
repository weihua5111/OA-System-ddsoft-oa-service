package org.flowengine.community.application.knowledge.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.IdUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.community.application.knowledge.dto.*;
import org.flowengine.community.application.knowledge.service.IKnowledgeService;
import org.flowengine.community.domain.model.knowledge.aggregate.KnowledgeColumn;
import org.flowengine.community.domain.model.knowledge.aggregate.KnowledgeCategory;
import org.flowengine.community.domain.repository.knowledge.KnowledgeColumnRepository;
import org.flowengine.community.domain.repository.knowledge.KnowledgeCategoryRepository;
import org.flowengine.community.domain.service.knowledge.KnowledgeColumnUserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 知识库服务实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeServiceImpl implements IKnowledgeService {

    private final KnowledgeColumnRepository columnRepository;
    private final KnowledgeCategoryRepository classRepository;
    private final KnowledgeColumnUserService columnUserService;

    // ==================== 知识栏目管理 ====================

    @Override
    public Map<String, Object> findColumnPage(String keyword, String moduleId, int pageNo, int pageSize) {
        List<KnowledgeColumn> columns = columnRepository.findList(keyword, moduleId, pageNo, pageSize);
        int total = columnRepository.count(keyword, moduleId);

        Map<String, Object> result = new HashMap<>();
        result.put("list", columns.stream().map(this::toColumnMap).collect(Collectors.toList()));
        result.put("total", total);
        result.put("pageNo", pageNo);
        result.put("pageSize", pageSize);
        result.put("totalPages", (total + pageSize - 1) / pageSize);

        return result;
    }

    private Map<String, Object> toColumnMap(KnowledgeColumn column) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", column.getId());
        map.put("name", column.getName());
        map.put("moduleId", column.getModuleId());
        map.put("description", column.getDescription());
        return map;
    }

    @Override
    public Map<String, Object> getColumnDetail(String id) {
        Map<String, Object> detail = columnRepository.findById(id)
            .map(c -> {
                Map<String, Object> map = new HashMap<>();
                map.put("id", c.getId());
                map.put("name", c.getName());
                map.put("moduleId", c.getModuleId());
                map.put("description", c.getDescription());
                map.put("logo", c.getLogo());
                map.put("visibility", c.getVisibility());
                return map;
            })
            .orElse(null);
        if (detail == null) {
            return null;
        }

        List<Map<String, Object>> users = columnUserService.findUsersByColumnId(id);
        detail.put("users", users);

        return detail;
    }

    @Override
    public List<Map<String, Object>> findColumnsByModuleId(String moduleId) {
        return columnRepository.findByModuleId(moduleId).stream()
            .map(this::toColumnMap)
            .collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createColumn(KnowledgeColumnSaveRequest request, String operator, String operatorName) {
        KnowledgeColumn column = new KnowledgeColumn();
        column.setId(IdUtil.getSnowflakeNextId());
        column.setParentId(request.parentId());
        column.setModuleId(request.moduleId());
        column.setName(request.name());
        column.setSort(request.sort());
        column.setManagerAuth(request.managerAuth());
        column.setBackgroundType(request.backgroundType());
        column.setBackgroundColor(request.backgroundColor());
        column.setBackgroundImage(request.backgroundImage());
        column.setDescription(request.description());
        column.setLogo(request.logo());
        column.setApplication(request.application());
        column.setTitle(request.title());
        column.setFontSize(request.fontSize());
        column.setFontColor(request.fontColor());
        column.setVisibility(request.visibility() != null ? request.visibility() : KnowledgeColumnDTO.Visibility.PUBLIC);
        column.setCreateBy(operator);
        column.setCreateTime(LocalDateTime.now());
        column.setUpdateBy(operator);
        column.setUpdateTime(LocalDateTime.now());
        column.setDelFlag("0");

        columnRepository.save(column);

        if (CollUtil.isNotEmpty(request.users())) {
            saveColumnUsers(column.getId().toString(), request.users(), operator);
        }

        log.info("[知识库] 创建知识栏目成功, id={}, name={}", column.getId(), request.name());
        return column.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateColumn(String id, KnowledgeColumnSaveRequest request, String operator, String operatorName) {
        KnowledgeColumn existing = columnRepository.findById(id)
            .orElse(null);
        if (existing == null || "1".equals(existing.getDelFlag())) {
            log.warn("[知识库] 更新栏目失败，栏目不存在或已删除, id={}", id);
            return false;
        }

        existing.setParentId(request.parentId());
        existing.setModuleId(request.moduleId());
        existing.setName(request.name());
        existing.setSort(request.sort());
        existing.setManagerAuth(request.managerAuth());
        existing.setBackgroundType(request.backgroundType());
        existing.setBackgroundColor(request.backgroundColor());
        existing.setBackgroundImage(request.backgroundImage());
        existing.setDescription(request.description());
        existing.setLogo(request.logo());
        existing.setApplication(request.application());
        existing.setTitle(request.title());
        existing.setFontSize(request.fontSize());
        existing.setFontColor(request.fontColor());
        if (request.visibility() != null) {
            existing.setVisibility(request.visibility());
        }
        existing.setUpdateBy(operator);
        existing.setUpdateTime(LocalDateTime.now());

        columnRepository.save(existing);

        if (request.users() != null) {
            columnUserService.deleteByColumnId(id);
            saveColumnUsers(id, request.users(), operator);
        }

        log.info("[知识库] 更新知识栏目成功, id={}, name={}", id, request.name());
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteColumn(String id, String operator) {
        columnRepository.deleteById(id);
        columnUserService.deleteByColumnId(id);
        log.info("[知识库] 删除知识栏目成功, id={}", id);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteColumns(List<String> ids, String operator) {
        if (CollUtil.isEmpty(ids)) {
            return 0;
        }
        for (String id : ids) {
            columnRepository.deleteById(id);
            columnUserService.deleteByColumnId(id);
        }
        log.info("[知识库] 批量删除知识栏目成功, ids={}, count={}", ids, ids.size());
        return ids.size();
    }

    // ==================== 知识分类管理 ====================

    @Override
    public Map<String, Object> findClassPage(String keyword, String columnId, String moduleId, int pageNo, int pageSize) {
        List<KnowledgeCategory> classes = classRepository.findList(keyword, columnId, moduleId, pageNo, pageSize);
        int total = classRepository.count(keyword, columnId, moduleId);

        Map<String, Object> result = new HashMap<>();
        result.put("list", classes.stream().map(this::toClassMap).collect(Collectors.toList()));
        result.put("total", total);
        result.put("pageNo", pageNo);
        result.put("pageSize", pageSize);
        result.put("totalPages", (total + pageSize - 1) / pageSize);

        return result;
    }

    private Map<String, Object> toClassMap(KnowledgeCategory category) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", category.getId());
        map.put("name", category.getName());
        map.put("columnId", category.getColumnId());
        map.put("moduleId", category.getModuleId());
        map.put("description", category.getDescription());
        return map;
    }

    @Override
    public Map<String, Object> getClassDetail(String id) {
        Map<String, Object> detail = classRepository.findById(id)
            .map(c -> {
                Map<String, Object> map = new HashMap<>();
                map.put("id", c.getId());
                map.put("name", c.getName());
                map.put("columnId", c.getColumnId());
                map.put("moduleId", c.getModuleId());
                map.put("description", c.getDescription());
                map.put("logo", c.getLogo());
                map.put("visibility", c.getVisibility());
                return map;
            })
            .orElse(null);
        if (detail == null) {
            return null;
        }

        List<?> users = classRepository.findUsersByClassId(id);
        detail.put("users", users);

        return detail;
    }

    @Override
    public List<Map<String, Object>> findClassesByColumnId(String columnId) {
        return classRepository.findByColumnId(columnId).stream()
            .map(this::toClassMap)
            .collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createClass(KnowledgeClassSaveRequest request, String operator, String operatorName) {
        KnowledgeCategory category = new KnowledgeCategory();
        category.setId(IdUtil.getSnowflakeNextId());
        category.setModuleId(request.moduleId());
        category.setColumnId(request.columnId());
        category.setName(request.name());
        category.setSort(request.sort());
        category.setManagerAuth(request.managerAuth());
        category.setBackgroundType(request.backgroundType());
        category.setBackgroundColor(request.backgroundColor());
        category.setBackgroundImage(request.backgroundImage());
        category.setDescription(request.description());
        category.setLogo(request.logo());
        category.setApplication(request.application());
        category.setTitle(request.title());
        category.setFontSize(request.fontSize());
        category.setFontColor(request.fontColor());
        category.setCreateBy(operator);
        category.setCreateTime(LocalDateTime.now());
        category.setUpdateBy(operator);
        category.setUpdateTime(LocalDateTime.now());
        category.setDelFlag("0");

        classRepository.save(category);

        if (CollUtil.isNotEmpty(request.users())) {
            saveClassUsers(category.getId().toString(), request.users(), operator);
        }

        log.info("[知识库] 创建知识分类成功, id={}, name={}", category.getId(), request.name());
        return category.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateClass(String id, KnowledgeClassSaveRequest request, String operator, String operatorName) {
        KnowledgeCategory existing = classRepository.findById(id)
            .orElse(null);
        if (existing == null || "1".equals(existing.getDelFlag())) {
            log.warn("[知识库] 更新分类失败，分类不存在或已删除, id={}", id);
            return false;
        }

        existing.setModuleId(request.moduleId());
        existing.setColumnId(request.columnId());
        existing.setName(request.name());
        existing.setSort(request.sort());
        existing.setManagerAuth(request.managerAuth());
        existing.setBackgroundType(request.backgroundType());
        existing.setBackgroundColor(request.backgroundColor());
        existing.setBackgroundImage(request.backgroundImage());
        existing.setDescription(request.description());
        existing.setLogo(request.logo());
        existing.setApplication(request.application());
        existing.setTitle(request.title());
        existing.setFontSize(request.fontSize());
        existing.setFontColor(request.fontColor());
        existing.setUpdateBy(operator);
        existing.setUpdateTime(LocalDateTime.now());

        classRepository.save(existing);

        if (request.users() != null) {
            classRepository.deleteUserPermissions(id);
            saveClassUsers(existing.getId().toString(), request.users(), operator);
        }

        log.info("[知识库] 更新知识分类成功, id={}, name={}", id, request.name());
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteClass(String id, String operator) {
        classRepository.deleteById(id, operator);
        classRepository.deleteUserPermissions(id);
        log.info("[知识库] 删除知识分类成功, id={}", id);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteClasses(List<String> ids, String operator) {
        if (CollUtil.isEmpty(ids)) {
            return 0;
        }
        for (String id : ids) {
            classRepository.deleteById(id, operator);
            classRepository.deleteUserPermissions(id);
        }
        log.info("[知识库] 批量删除知识分类成功, ids={}, count={}", ids, ids.size());
        return ids.size();
    }

    // ==================== 栏目权限管理 ====================

    @Override
    public List<Map<String, Object>> getColumnUsers(String columnId) {
        return columnUserService.findUsersByColumnId(columnId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean setColumnPermissions(KnowledgeColumnPermissionRequest request, String operator, String operatorName) {
        if (request.columnId() == null || request.columnId().isEmpty()) {
            log.warn("[知识库] 设置栏目权限失败，栏目ID不能为空");
            return false;
        }

        columnUserService.deleteByColumnId(request.columnId());

        if (CollUtil.isNotEmpty(request.users())) {
            LocalDateTime now = LocalDateTime.now();
            List<Map<String, Object>> userPOList = request.users().stream()
                    .map(u -> {
                        Map<String, Object> po = new HashMap<>();
                        po.put("id", IdUtil.getSnowflakeNextId());
                        po.put("columnId", request.columnId());
                        po.put("userId", u.userId());
                        po.put("userName", u.userName());
                        po.put("type", u.type());
                        po.put("createBy", operator);
                        po.put("createTime", now);
                        po.put("updateBy", operator);
                        po.put("updateTime", now);
                        po.put("delFlag", "0");
                        return po;
                    })
                    .toList();

            columnUserService.batchSave(userPOList);
        }

        log.info("[知识库] 设置栏目用户权限成功, columnId={}", request.columnId());
        return true;
    }

    @Override
    public boolean checkColumnPermission(String columnId, String userId, Integer type) {
        int count = columnUserService.hasPermission(columnId, userId, type) ? 1 : 0;
        return count > 0;
    }

    // ==================== 分类权限管理 ====================

    @Override
    public List<Map<String, Object>> getClassUsers(String classId) {
        return (List<Map<String, Object>>) (List<?>) classRepository.findUsersByClassId(classId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean setClassPermissions(String classId, List<KnowledgeColumnPermissionRequest.UserPermissionDTO> users,
                                     String operator, String operatorName) {
        if (classId == null || classId.isEmpty()) {
            log.warn("[知识库] 设置分类权限失败，分类ID不能为空");
            return false;
        }

        classRepository.deleteUserPermissions(classId);

        if (CollUtil.isNotEmpty(users)) {
            LocalDateTime now = LocalDateTime.now();
            List<Object> userPermissions = users.stream()
                    .map(u -> {
                        Map<String, Object> po = new HashMap<>();
                        po.put("id", IdUtil.getSnowflakeNextId());
                        po.put("classId", classId);
                        po.put("userId", u.userId());
                        po.put("userName", u.userName());
                        po.put("type", u.type());
                        po.put("createBy", operator);
                        po.put("createTime", now);
                        po.put("updateBy", operator);
                        po.put("updateTime", now);
                        po.put("delFlag", "0");
                        return (Object) po;
                    })
                    .toList();

            classRepository.batchSaveUserPermissions(classId, userPermissions);
        }

        log.info("[知识库] 设置分类用户权限成功, classId={}", classId);
        return true;
    }

    // ==================== 统计查询 ====================

    @Override
    public Map<String, Object> getKnowledgeStatistics(String moduleId) {
        Map<String, Object> statistics = new HashMap<>();

        int columnCount = columnRepository.count(null, moduleId);
        int classCount = classRepository.count(null, null, moduleId);

        statistics.put("columnCount", columnCount);
        statistics.put("classCount", classCount);

        return statistics;
    }

    // ==================== 私有方法 ====================

    private void saveColumnUsers(String columnId, List<KnowledgeColumnUserSaveRequest> users, String operator) {
        LocalDateTime now = LocalDateTime.now();
        List<Map<String, Object>> userPOList = users.stream()
                .map(u -> {
                    Map<String, Object> po = new HashMap<>();
                    po.put("id", IdUtil.getSnowflakeNextId());
                    po.put("columnId", columnId);
                    po.put("userId", u.userId());
                    po.put("userName", u.userName());
                    po.put("type", u.type());
                    po.put("createBy", operator);
                    po.put("createTime", now);
                    po.put("updateBy", operator);
                    po.put("updateTime", now);
                    po.put("delFlag", "0");
                    return po;
                })
                .toList();

        columnUserService.batchSave(userPOList);
    }

    private void saveClassUsers(String classId, List<KnowledgeColumnUserSaveRequest> users, String operator) {
        LocalDateTime now = LocalDateTime.now();
        List<Object> userPermissions = users.stream()
                .map(u -> {
                    Map<String, Object> po = new HashMap<>();
                    po.put("id", IdUtil.getSnowflakeNextId());
                    po.put("classId", classId.toString());
                    po.put("userId", u.userId());
                    po.put("userName", u.userName());
                    po.put("type", u.type());
                    po.put("createBy", operator);
                    po.put("createTime", now);
                    po.put("updateBy", operator);
                    po.put("updateTime", now);
                    po.put("delFlag", "0");
                    return (Object) po;
                })
                .toList();

        classRepository.batchSaveUserPermissions(classId.toString(), userPermissions);
    }
}
