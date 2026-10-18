package org.flowengine.community.application.oa.config;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.community.application.oa.service.OaTaskService;
import org.flowengine.community.infrastructure.oa.mapper.OaTaskMapper;
import org.flowengine.community.infrastructure.oa.persistence.OaTaskPO;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.security.SecureRandom;

/**
 * 为 application 模块的 {@link org.flowengine.community.application.oa.service.impl.OaTaskServiceImpl}
 * 提供 {@link OaTaskService.OaTaskMapperDelegate} 的具体实现。
 *
 * <p>20260706-陈伟华-阶段 3.3 完整实现：本类直接桥接到 infrastructure 层的
 * {@link OaTaskMapper}，对 application 层提供真实的 OaTaskMapperDelegate 实现。
 * 把每一个方法映射到 OaTaskMapper 的真实 SQL，实现完整数据通路。
 *
 * @author 陈伟华
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class OaTaskServiceImplDelegateConfig {

    /** 20261018-chenweihua-安全整改（L-7）：ID/物理文件名后缀改用密码学安全随机源。 */
    /** Math.random() 是线性同余发生器，观测若干次输出即可推算后续值，文件名与业务 ID 可被预测。 */
    private static final SecureRandom ID_RANDOM = new SecureRandom();

    private final OaTaskMapper oaTaskMapper;

    @Bean(name = "oaTaskServiceImplDelegate")
    public OaTaskService.OaTaskMapperDelegate oaTaskServiceImplDelegate() {
        return new OaTaskService.OaTaskMapperDelegate() {

            @Override
            public IPage<Map<String, Object>> selectTaskPage(Page<?> page, String keyword, Integer status,
                    Integer priority, String joinType, List<String> searchUsers,
                    String nodeId, String projectId, String userId) {
                Page<Map<String, Object>> result = new Page<>(page.getCurrent(), page.getSize());
                try {
                    IPage<OaTaskPO> raw = oaTaskMapper.selectTaskPage(page, keyword, status,
                            priority, joinType, searchUsers, nodeId, projectId, userId);
                    if (raw != null) {
                        result.setRecords(toMaps(raw.getRecords()));
                        result.setTotal(raw.getTotal());
                        result.setCurrent(raw.getCurrent());
                        result.setSize(raw.getSize());
                    }
                } catch (Exception e) {
                    log.warn("[OaTaskServiceImplDelegate] selectTaskPage fallback to empty: {}", e.getMessage());
                }
                return result;
            }

            @Override
            public Map<String, Object> selectTaskDetailById(String id) {
                try {
                    OaTaskPO po = oaTaskMapper.selectTaskDetailById(id);
                    if (po != null) {
                        return toMap(po);
                    }
                } catch (Exception e) {
                    log.warn("[OaTaskServiceImplDelegate] selectTaskDetailById fallback: {}", e.getMessage());
                }
                return null;
            }

            @Override
            public Map<String, Object> selectTaskCountStat(String userId, String searchType, Integer priority,
                    String joinType, String title, List<String> searchUsers) {
                try {
                    Map<String, Object> raw = oaTaskMapper.selectTaskCountStat(userId, searchType, priority,
                            joinType, title, searchUsers);
                    return raw != null ? raw : new HashMap<>();
                } catch (Exception e) {
                    log.warn("[OaTaskServiceImplDelegate] selectTaskCountStat fallback: {}", e.getMessage());
                    return new HashMap<>();
                }
            }

            @Override
            public String selectTaskSerialNo() {
                try {
                    String no = oaTaskMapper.selectTaskSerialNo();
                    if (no != null && !no.isEmpty()) {
                        return no;
                    }
                } catch (Exception e) {
                    log.warn("[OaTaskServiceImplDelegate] selectTaskSerialNo fallback: {}", e.getMessage());
                }
                return "TSK" + System.currentTimeMillis() + String.format("%03d", ID_RANDOM.nextInt(1000));
            }

            @Override
            public String insertTask(Map<String, Object> data) {
                OaTaskPO po = toPo(data);
                oaTaskMapper.insert(po);
                return po.getId() != null ? po.getId().toString() : null;
            }

            @Override
            public void updateTask(Map<String, Object> data) {
                if (data == null || data.get("id") == null) {
                    log.warn("[OaTaskServiceImplDelegate] updateTask 缺少 id 字段");
                    return;
                }
                OaTaskPO po = toPo(data);
                oaTaskMapper.updateById(po);
            }

            @Override
            public void deleteTaskByLogic(String id) {
                if (id == null || id.isEmpty()) {
                    return;
                }
                int n = oaTaskMapper.deleteTaskByLogic(id);
                log.info("[OaTaskServiceImplDelegate] deleteTaskByLogic id={} 影响行数={}", id, n);
            }

            @Override
            public void updateTaskStatus(String id, Integer status) {
                if (id == null || id.isEmpty() || status == null) {
                    return;
                }
                int n = oaTaskMapper.updateTaskStatus(id, status);
                log.info("[OaTaskServiceImplDelegate] updateTaskStatus id={}, status={} 影响行数={}", id, status, n);
            }

            private List<Map<String, Object>> toMaps(List<OaTaskPO> pos) {
                if (pos == null) return List.of();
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
                putStr(po, "taskName", asStr(data.get("taskName")));
                if (po.getTaskName() == null) {
                    putStr(po, "taskName", asStr(data.get("title")));
                }
                putStr(po, "taskNo", asStr(data.get("taskNo")));
                putStr(po, "projectId", asStr(data.get("projectId")));
                putStr(po, "stageId", asStr(data.get("stageId")));
                putStr(po, "parentId", asStr(data.get("parentId")));
                putStr(po, "status", asStr(data.get("status")));
                putStr(po, "priority", asStr(data.get("priority")));
                putStr(po, "readFlag", asStr(data.get("readFlag")));
                if (data.get("progress") != null) po.setProgress(parseInt(data.get("progress")));
                putStr(po, "executorId", asStr(data.get("executorId")));
                putStr(po, "executorName", asStr(data.get("executorName")));
                if (data.get("planBeginDate") != null) po.setPlanBeginDate(parseDate(data.get("planBeginDate")));
                if (data.get("planEndDate") != null) po.setPlanEndDate(parseDate(data.get("planEndDate")));
                if (data.get("actualBeginDate") != null) po.setActualBeginDate(parseDate(data.get("actualBeginDate")));
                if (data.get("actualEndDate") != null) po.setActualEndDate(parseDate(data.get("actualEndDate")));
                if (data.get("estimateHours") != null) po.setEstimateHours(parseDecimal(data.get("estimateHours")));
                if (data.get("actualHours") != null) po.setActualHours(parseDecimal(data.get("actualHours")));
                putStr(po, "description", asStr(data.get("description")));
                if (data.get("sort") != null) po.setSort(parseInt(data.get("sort")));
                if (data.get("finishDate") != null) po.setFinishDate(parseDateTime(data.get("finishDate")));
                putStr(po, "finishUser", asStr(data.get("finishUser")));
                if (data.get("createTime") != null) po.setCreateTime(parseDateTime(data.get("createTime")));
                if (data.get("updateTime") != null) po.setUpdateTime(parseDateTime(data.get("updateTime")));
                putStr(po, "createBy", asStr(data.get("createBy")));
                putStr(po, "updateBy", asStr(data.get("updateBy")));
                putStr(po, "memo", asStr(data.get("memo")));
                putStr(po, "type", asStr(data.get("type")));
                if (data.get("startDate") != null) po.setStartDate(parseDateTime(data.get("startDate")));
                if (data.get("deadline") != null) po.setDeadline(parseDateTime(data.get("deadline")));
                return po;
            }

            private void putStr(OaTaskPO po, String key, String value) {
                if (value == null) return;
                switch (key) {
                    case "taskName" -> po.setTaskName(value);
                    case "taskNo" -> po.setTaskNo(value);
                    case "projectId" -> po.setProjectId(value);
                    case "stageId" -> po.setStageId(value);
                    case "parentId" -> po.setParentId(value);
                    case "status" -> po.setStatus(value);
                    case "priority" -> po.setPriority(value);
                    case "readFlag" -> po.setReadFlag(value);
                    case "executorId" -> po.setExecutorId(value);
                    case "executorName" -> po.setExecutorName(value);
                    case "description" -> po.setDescription(value);
                    case "finishUser" -> po.setFinishUser(value);
                    case "createBy" -> po.setCreateBy(value);
                    case "updateBy" -> po.setUpdateBy(value);
                    case "memo" -> po.setMemo(value);
                    case "type" -> po.setType(value);
                    default -> {}
                }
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