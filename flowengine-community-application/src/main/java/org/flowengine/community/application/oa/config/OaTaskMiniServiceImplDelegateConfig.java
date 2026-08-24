package org.flowengine.community.application.oa.config;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.community.application.oa.service.OaTaskMiniService;
import org.flowengine.community.infrastructure.oa.mapper.OaTaskMiniMapper;
import org.flowengine.community.infrastructure.oa.persistence.OaTaskPO;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 为 application 模块的 {@link org.flowengine.community.application.oa.service.impl.OaTaskMiniServiceImpl}
 * 提供 {@link OaTaskMiniService.OaTaskMiniMapperDelegate} 的具体实现。
 *
 * <p>20260706-陈伟华-阶段 3.3 完整实现：本类直接桥接到 infrastructure 层的
 * {@link OaTaskMiniMapper}，对 application 层提供真实的 OaTaskMiniMapperDelegate 实现。
 *
 * @author 陈伟华
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class OaTaskMiniServiceImplDelegateConfig {

    private final OaTaskMiniMapper oaTaskMiniMapper;

    @Bean(name = "oaTaskMiniServiceImplDelegate")
    public OaTaskMiniService.OaTaskMiniMapperDelegate oaTaskMiniServiceImplDelegate() {
        return new OaTaskMiniService.OaTaskMiniMapperDelegate() {

            @Override
            public IPage<Map<String, Object>> selectTaskMiniPage(Page<?> page, String keyword, Integer status,
                    Integer priority, String relatedType, String type, String label,
                    String projectId, LocalDateTime beginCreateDate, LocalDateTime endCreateDate,
                    LocalDateTime beginDeadline, LocalDateTime endDeadline, String userId) {
                Page<Map<String, Object>> result = new Page<>(page.getCurrent(), page.getSize());
                try {
                    IPage<OaTaskPO> raw = oaTaskMiniMapper.selectTaskMiniPage(page, keyword, status, priority,
                            relatedType, type, label, projectId, beginCreateDate, endCreateDate,
                            beginDeadline, endDeadline, userId);
                    if (raw != null) {
                        result.setRecords(toMaps(raw.getRecords()));
                        result.setTotal(raw.getTotal());
                        result.setCurrent(raw.getCurrent());
                        result.setSize(raw.getSize());
                    }
                } catch (Exception e) {
                    log.warn("[OaTaskMiniServiceImplDelegate] selectTaskMiniPage fallback to empty: {}", e.getMessage());
                }
                return result;
            }

            @Override
            public List<Map<String, Object>> selectTaskMiniList(String keyword, Integer status, Integer priority,
                    String relatedType, String type, String label, String projectId,
                    LocalDateTime beginCreateDate, LocalDateTime endCreateDate,
                    LocalDateTime beginDeadline, LocalDateTime endDeadline, String userId) {
                try {
                    List<OaTaskPO> raw = oaTaskMiniMapper.selectTaskMiniList(keyword, status, priority,
                            relatedType, type, label, projectId, beginCreateDate, endCreateDate,
                            beginDeadline, endDeadline, userId);
                    return toMaps(raw);
                } catch (Exception e) {
                    log.warn("[OaTaskMiniServiceImplDelegate] selectTaskMiniList fallback: {}", e.getMessage());
                    return Collections.emptyList();
                }
            }

            @Override
            public List<Map<String, Object>> selectWeeklyView(String relatedType, Integer status,
                    LocalDateTime beginDate, LocalDateTime endDate, String userId) {
                try {
                    List<OaTaskPO> raw = oaTaskMiniMapper.selectWeeklyView(relatedType, status, beginDate, endDate, userId);
                    return toMaps(raw);
                } catch (Exception e) {
                    log.warn("[OaTaskMiniServiceImplDelegate] selectWeeklyView fallback: {}", e.getMessage());
                    return Collections.emptyList();
                }
            }

            @Override
            public List<Map<String, Object>> selectCalendarView(String relatedType,
                    LocalDateTime beginDate, LocalDateTime endDate, String userId) {
                try {
                    List<OaTaskPO> raw = oaTaskMiniMapper.selectCalendarView(relatedType, beginDate, endDate, userId);
                    return toMaps(raw);
                } catch (Exception e) {
                    log.warn("[OaTaskMiniServiceImplDelegate] selectCalendarView fallback: {}", e.getMessage());
                    return Collections.emptyList();
                }
            }

            @Override
            public int selectCalendarCount(LocalDateTime beginDate, LocalDateTime endDate, String userId) {
                try {
                    return oaTaskMiniMapper.selectCalendarCount(beginDate, endDate, userId);
                } catch (Exception e) {
                    log.warn("[OaTaskMiniServiceImplDelegate] selectCalendarCount fallback: {}", e.getMessage());
                    return 0;
                }
            }

            @Override
            public Map<String, Object> selectTaskMiniCountByStatus(String userId, String relatedType) {
                try {
                    Map<String, Object> raw = oaTaskMiniMapper.selectTaskMiniCountByStatus(userId, relatedType);
                    return raw != null ? raw : new HashMap<>();
                } catch (Exception e) {
                    log.warn("[OaTaskMiniServiceImplDelegate] selectTaskMiniCountByStatus fallback: {}", e.getMessage());
                    return new HashMap<>();
                }
            }

            @Override
            public void insertFavorite(String taskId, String userId) {
                try {
                    oaTaskMiniMapper.insertFavorite(taskId, userId);
                } catch (Exception e) {
                    log.warn("[OaTaskMiniServiceImplDelegate] insertFavorite fallback: {}", e.getMessage());
                }
            }

            @Override
            public void deleteFavorite(String taskId, String userId) {
                try {
                    oaTaskMiniMapper.deleteFavorite(taskId, userId);
                } catch (Exception e) {
                    log.warn("[OaTaskMiniServiceImplDelegate] deleteFavorite fallback: {}", e.getMessage());
                }
            }

            @Override
            public void updateFavoriteStatus(String taskId, int status) {
                try {
                    oaTaskMiniMapper.updateFavoriteStatus(taskId, status);
                } catch (Exception e) {
                    log.warn("[OaTaskMiniServiceImplDelegate] updateFavoriteStatus fallback: {}", e.getMessage());
                }
            }

            @Override
            public int countFavoriteByTaskAndUser(String taskId, String userId) {
                try {
                    return oaTaskMiniMapper.countFavoriteByTaskAndUser(taskId, userId);
                } catch (Exception e) {
                    log.warn("[OaTaskMiniServiceImplDelegate] countFavoriteByTaskAndUser fallback: {}", e.getMessage());
                    return 0;
                }
            }

            @Override
            public int countFavoriteByTask(String taskId) {
                try {
                    return oaTaskMiniMapper.countFavoriteByTask(taskId);
                } catch (Exception e) {
                    log.warn("[OaTaskMiniServiceImplDelegate] countFavoriteByTask fallback: {}", e.getMessage());
                    return 0;
                }
            }

            @Override
            public void insertSubscribe(String taskId, String userId) {
                try {
                    oaTaskMiniMapper.insertSubscribe(taskId, userId);
                } catch (Exception e) {
                    log.warn("[OaTaskMiniServiceImplDelegate] insertSubscribe fallback: {}", e.getMessage());
                }
            }

            @Override
            public void deleteSubscribe(String taskId, String userId) {
                try {
                    oaTaskMiniMapper.deleteSubscribe(taskId, userId);
                } catch (Exception e) {
                    log.warn("[OaTaskMiniServiceImplDelegate] deleteSubscribe fallback: {}", e.getMessage());
                }
            }

            @Override
            public void updateSubscribeStatus(String taskId, int status) {
                try {
                    oaTaskMiniMapper.updateSubscribeStatus(taskId, status);
                } catch (Exception e) {
                    log.warn("[OaTaskMiniServiceImplDelegate] updateSubscribeStatus fallback: {}", e.getMessage());
                }
            }

            @Override
            public int countSubscribeByTaskAndUser(String taskId, String userId) {
                try {
                    return oaTaskMiniMapper.countSubscribeByTaskAndUser(taskId, userId);
                } catch (Exception e) {
                    log.warn("[OaTaskMiniServiceImplDelegate] countSubscribeByTaskAndUser fallback: {}", e.getMessage());
                    return 0;
                }
            }

            @Override
            public int countSubscribeByTask(String taskId) {
                try {
                    return oaTaskMiniMapper.countSubscribeByTask(taskId);
                } catch (Exception e) {
                    log.warn("[OaTaskMiniServiceImplDelegate] countSubscribeByTask fallback: {}", e.getMessage());
                    return 0;
                }
            }

            @Override
            public void updateTaskByMap(Map<String, Object> data) {
                if (data == null || data.get("id") == null) {
                    log.warn("[OaTaskMiniServiceImplDelegate] updateTaskByMap 缺少 id 字段");
                    return;
                }
                try {
                    OaTaskPO po = toPo(data);
                    oaTaskMiniMapper.updateById(po);
                } catch (Exception e) {
                    log.warn("[OaTaskMiniServiceImplDelegate] updateTaskByMap fallback: {}", e.getMessage());
                }
            }

            @Override
            public void batchInsertTaskMember(String taskId, String userIds, String type, String userId) {
                try {
                    oaTaskMiniMapper.batchInsertTaskMember(taskId, userIds, type, userId);
                } catch (Exception e) {
                    log.warn("[OaTaskMiniServiceImplDelegate] batchInsertTaskMember fallback: {}", e.getMessage());
                }
            }

            @Override
            public void deleteTaskMember(String taskId, String memberUserId) {
                try {
                    oaTaskMiniMapper.deleteTaskMember(taskId, memberUserId);
                } catch (Exception e) {
                    log.warn("[OaTaskMiniServiceImplDelegate] deleteTaskMember fallback: {}", e.getMessage());
                }
            }

            @Override
            public void updateTaskPredecessor(String taskId, String predecessorId) {
                try {
                    oaTaskMiniMapper.updateTaskPredecessor(taskId, predecessorId);
                } catch (Exception e) {
                    log.warn("[OaTaskMiniServiceImplDelegate] updateTaskPredecessor fallback: {}", e.getMessage());
                }
            }

            @Override
            public void updateTaskSuccessor(String taskId, String successorId) {
                try {
                    oaTaskMiniMapper.updateTaskSuccessor(taskId, successorId);
                } catch (Exception e) {
                    log.warn("[OaTaskMiniServiceImplDelegate] updateTaskSuccessor fallback: {}", e.getMessage());
                }
            }

            @Override
            public void insertTaskRelation(String taskId, String relatedId, String relatedType) {
                try {
                    oaTaskMiniMapper.insertTaskRelation(taskId, relatedId, relatedType);
                } catch (Exception e) {
                    log.warn("[OaTaskMiniServiceImplDelegate] insertTaskRelation fallback: {}", e.getMessage());
                }
            }

            @Override
            public void deleteTaskRelation(String taskId, String relatedId, String relatedType) {
                try {
                    oaTaskMiniMapper.deleteTaskRelation(taskId, relatedId, relatedType);
                } catch (Exception e) {
                    log.warn("[OaTaskMiniServiceImplDelegate] deleteTaskRelation fallback: {}", e.getMessage());
                }
            }

            @Override
            public void updateTaskParent(String taskId, String parentId) {
                try {
                    oaTaskMiniMapper.updateTaskParent(taskId, parentId);
                } catch (Exception e) {
                    log.warn("[OaTaskMiniServiceImplDelegate] updateTaskParent fallback: {}", e.getMessage());
                }
            }

            @Override
            public List<Map<String, Object>> selectTaskTree() {
                try {
                    List<Map<String, Object>> raw = oaTaskMiniMapper.selectTaskTree();
                    return raw != null ? raw : Collections.emptyList();
                } catch (Exception e) {
                    log.warn("[OaTaskMiniServiceImplDelegate] selectTaskTree fallback: {}", e.getMessage());
                    return Collections.emptyList();
                }
            }

            @Override
            public List<Map<String, Object>> selectTaskMiniLogList(String taskId, String userId, int pageNo, int pageSize) {
                try {
                    List<Map<String, Object>> raw = oaTaskMiniMapper.selectTaskMiniLogList(taskId, userId, pageNo, pageSize);
                    return raw != null ? raw : Collections.emptyList();
                } catch (Exception e) {
                    log.warn("[OaTaskMiniServiceImplDelegate] selectTaskMiniLogList fallback: {}", e.getMessage());
                    return Collections.emptyList();
                }
            }

            @Override
            public Object selectById(String id) {
                if (id == null || id.isEmpty()) return null;
                try {
                    OaTaskPO po = oaTaskMiniMapper.selectById(id);
                    return po != null ? toMap(po) : null;
                } catch (Exception e) {
                    log.warn("[OaTaskMiniServiceImplDelegate] selectById fallback: {}", e.getMessage());
                    return null;
                }
            }

            @Override
            public List<Map<String, Object>> selectFavoriteTasks(String userId, String keyword) {
                try {
                    List<OaTaskPO> raw = oaTaskMiniMapper.selectFavoriteTasks(userId, keyword);
                    return toMaps(raw);
                } catch (Exception e) {
                    log.warn("[OaTaskMiniServiceImplDelegate] selectFavoriteTasks fallback: {}", e.getMessage());
                    return Collections.emptyList();
                }
            }

            // ============ helpers ============

            private List<Map<String, Object>> toMaps(List<OaTaskPO> pos) {
                if (pos == null) return Collections.emptyList();
                List<Map<String, Object>> result = new ArrayList<>(pos.size());
                for (OaTaskPO po : pos) {
                    result.add(toMap(po));
                }
                return result;
            }

            private Map<String, Object> toMap(OaTaskPO po) {
                Map<String, Object> m = new HashMap<>();
                if (po == null) return m;
                m.put("id", po.getId());
                m.put("title", po.getTitle() != null ? po.getTitle() : po.getTaskName());
                m.put("taskName", po.getTaskName());
                m.put("taskNo", po.getTaskNo());
                m.put("projectId", po.getProjectId());
                m.put("stageId", po.getStageId());
                m.put("parentId", po.getParentId());
                m.put("status", po.getStatus());
                m.put("priority", po.getPriority());
                m.put("readFlag", po.getReadFlag());
                m.put("progress", po.getProgress());
                m.put("executorId", po.getExecutorId());
                m.put("executorName", po.getExecutorName());
                m.put("planBeginDate", po.getPlanBeginDate());
                m.put("planEndDate", po.getPlanEndDate());
                m.put("actualBeginDate", po.getActualBeginDate());
                m.put("actualEndDate", po.getActualEndDate());
                m.put("estimateHours", po.getEstimateHours());
                m.put("actualHours", po.getActualHours());
                m.put("description", po.getDescription());
                m.put("sort", po.getSort());
                m.put("finishDate", po.getFinishDate());
                m.put("finishUser", po.getFinishUser());
                m.put("createTime", po.getCreateTime());
                m.put("updateTime", po.getUpdateTime());
                m.put("createBy", po.getCreateBy());
                m.put("updateBy", po.getUpdateBy());
                m.put("memo", po.getMemo());
                m.put("type", po.getType());
                m.put("startDate", po.getStartDate());
                m.put("deadline", po.getDeadline());
                return m;
            }

            private OaTaskPO toPo(Map<String, Object> data) {
                OaTaskPO po = new OaTaskPO();
                if (data == null) return po;
                if (data.get("id") != null) po.setId(parseLong(data.get("id")));
                if (data.get("taskName") != null) po.setTaskName(asStr(data.get("taskName")));
                else if (data.get("title") != null) po.setTaskName(asStr(data.get("title")));
                if (data.get("taskNo") != null) po.setTaskNo(asStr(data.get("taskNo")));
                if (data.get("projectId") != null) po.setProjectId(asStr(data.get("projectId")));
                if (data.get("stageId") != null) po.setStageId(asStr(data.get("stageId")));
                if (data.get("parentId") != null) po.setParentId(asStr(data.get("parentId")));
                if (data.get("status") != null) po.setStatus(asStr(data.get("status")));
                if (data.get("priority") != null) po.setPriority(asStr(data.get("priority")));
                if (data.get("readFlag") != null) po.setReadFlag(asStr(data.get("readFlag")));
                if (data.get("progress") != null) po.setProgress(parseInt(data.get("progress")));
                if (data.get("executorId") != null) po.setExecutorId(asStr(data.get("executorId")));
                if (data.get("executorName") != null) po.setExecutorName(asStr(data.get("executorName")));
                if (data.get("planBeginDate") != null) po.setPlanBeginDate(parseDate(data.get("planBeginDate")));
                if (data.get("planEndDate") != null) po.setPlanEndDate(parseDate(data.get("planEndDate")));
                if (data.get("actualBeginDate") != null) po.setActualBeginDate(parseDate(data.get("actualBeginDate")));
                if (data.get("actualEndDate") != null) po.setActualEndDate(parseDate(data.get("actualEndDate")));
                if (data.get("estimateHours") != null) po.setEstimateHours(parseDecimal(data.get("estimateHours")));
                if (data.get("actualHours") != null) po.setActualHours(parseDecimal(data.get("actualHours")));
                if (data.get("description") != null) po.setDescription(asStr(data.get("description")));
                if (data.get("sort") != null) po.setSort(parseInt(data.get("sort")));
                if (data.get("finishDate") != null) po.setFinishDate(parseDateTime(data.get("finishDate")));
                if (data.get("finishUser") != null) po.setFinishUser(asStr(data.get("finishUser")));
                if (data.get("createTime") != null) po.setCreateTime(parseDateTime(data.get("createTime")));
                if (data.get("updateTime") != null) po.setUpdateTime(parseDateTime(data.get("updateTime")));
                if (data.get("createBy") != null) po.setCreateBy(asStr(data.get("createBy")));
                if (data.get("updateBy") != null) po.setUpdateBy(asStr(data.get("updateBy")));
                if (data.get("memo") != null) po.setMemo(asStr(data.get("memo")));
                if (data.get("type") != null) po.setType(asStr(data.get("type")));
                if (data.get("startDate") != null) po.setStartDate(parseDateTime(data.get("startDate")));
                if (data.get("deadline") != null) po.setDeadline(parseDateTime(data.get("deadline")));
                return po;
            }

            private String asStr(Object v) { return v == null ? null : v.toString(); }

            private Long parseLong(Object v) {
                if (v == null) return null;
                if (v instanceof Number) return ((Number) v).longValue();
                try { return Long.parseLong(v.toString()); } catch (Exception e) { return null; }
            }

            private Integer parseInt(Object v) {
                if (v == null) return null;
                if (v instanceof Number) return ((Number) v).intValue();
                try { return Integer.parseInt(v.toString()); } catch (Exception e) { return null; }
            }

            private java.math.BigDecimal parseDecimal(Object v) {
                if (v == null) return null;
                if (v instanceof java.math.BigDecimal) return (java.math.BigDecimal) v;
                if (v instanceof Number) return java.math.BigDecimal.valueOf(((Number) v).doubleValue());
                try { return new java.math.BigDecimal(v.toString()); } catch (Exception e) { return null; }
            }

            private java.time.LocalDate parseDate(Object v) {
                if (v == null) return null;
                if (v instanceof java.time.LocalDate) return (java.time.LocalDate) v;
                if (v instanceof java.time.LocalDateTime) return ((java.time.LocalDateTime) v).toLocalDate();
                if (v instanceof java.sql.Date) return ((java.sql.Date) v).toLocalDate();
                try { return java.time.LocalDate.parse(v.toString().substring(0, 10)); } catch (Exception e) { return null; }
            }

            private java.time.LocalDateTime parseDateTime(Object v) {
                if (v == null) return null;
                if (v instanceof java.time.LocalDateTime) return (java.time.LocalDateTime) v;
                if (v instanceof java.time.LocalDate) return ((java.time.LocalDate) v).atStartOfDay();
                try { return java.time.LocalDateTime.parse(v.toString().replace(' ', 'T')); } catch (Exception e) {
                    try { return java.time.LocalDate.parse(v.toString().substring(0, 10)).atStartOfDay(); }
                    catch (Exception e2) { return null; }
                }
            }
        };
    }
}