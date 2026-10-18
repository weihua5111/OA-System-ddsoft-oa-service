package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.community.infrastructure.oa.persistence.OaTaskPO;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.security.SecureRandom;

/**
 * OA 任务 Mapper Delegate 适配器（Infrastructure 层）。
 *
 * <p>20260706-陈伟华-阶段 3.3 完整实现：原 stub 实现所有方法都返回空，导致
 * {@code OaTaskServiceImpl} 调用 mapper 后业务不通。本类把每一个方法
 * 桥接到 {@link OaTaskMapper} 的真实 SQL，实现完整数据通路。
 *
 * <p>application 模块的 {@code OaTaskServiceImpl} 通过构造器注入
 * {@code OaTaskService.OaTaskMapperDelegate}（application 层内部接口），
 * 真实的 application 层代理见
 * {@code org.flowengine.community.application.oa.config.OaTaskServiceImplDelegateConfig}。
 *
 * @author 陈伟华
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class OaTaskMapperDelegateConfig {

    /** 20261018-chenweihua-安全整改（L-7）：ID/物理文件名后缀改用密码学安全随机源。 */
    /** Math.random() 是线性同余发生器，观测若干次输出即可推算后续值，文件名与业务 ID 可被预测。 */
    private static final SecureRandom ID_RANDOM = new SecureRandom();

    private final OaTaskMapper oaTaskMapper;

    @Bean(name = "oaTaskMapperDelegateAdapter")
    @Primary
    public OaTaskMapperDelegateAdapter oaTaskMapperDelegateAdapter() {
        return new OaTaskMapperDelegateAdapter() {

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
                    log.warn("[OaTaskMapperDelegate] selectTaskPage fallback to empty: {}", e.getMessage());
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
                    log.warn("[OaTaskMapperDelegate] selectTaskDetailById fallback: {}", e.getMessage());
                }
                return null;
            }

            @Override
            public Map<String, Object> selectTaskCountStat(String userId, String searchType, Integer priority,
                    String joinType, String title, List<String> searchUsers) {
                try {
                    return oaTaskMapper.selectTaskCountStat(userId, searchType, priority,
                            joinType, title, searchUsers);
                } catch (Exception e) {
                    log.warn("[OaTaskMapperDelegate] selectTaskCountStat fallback: {}", e.getMessage());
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
                    log.warn("[OaTaskMapperDelegate] selectTaskSerialNo fallback: {}", e.getMessage());
                }
                // 兜底生成：TSK + yyyyMMddHHmmss + 3位随机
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
                    log.warn("[OaTaskMapperDelegate] updateTask 缺少 id 字段");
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
                log.info("[OaTaskMapperDelegate] deleteTaskByLogic id={} 影响行数={}", id, n);
            }

            @Override
            public void updateTaskStatus(String id, Integer status) {
                if (id == null || id.isEmpty() || status == null) {
                    return;
                }
                int n = oaTaskMapper.updateTaskStatus(id, status);
                log.info("[OaTaskMapperDelegate] updateTaskStatus id={}, status={} 影响行数={}", id, status, n);
            }

            /**
             * 把 OaTaskPO 列表转 Map 列表，包含核心字段。
             */
            private List<Map<String, Object>> toMaps(List<OaTaskPO> pos) {
                if (pos == null) return List.of();
                List<Map<String, Object>> result = new java.util.ArrayList<>(pos.size());
                for (OaTaskPO po : pos) {
                    result.add(toMap(po));
                }
                return result;
            }

            /**
             * OaTaskPO → Map（包含主表所有可读字段）。
             */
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

            /**
             * 把前端提交的 Map 转换为 OaTaskPO，仅转换已知字段，未知字段忽略。
             */
            private OaTaskPO toPo(Map<String, Object> data) {
                OaTaskPO po = new OaTaskPO();
                if (data == null) return po;
                putIfPresent(po, "id", data.get("id"), v -> po.setId(parseLong(v)));
                putIfPresent(po, "taskName", data.get("taskName"), v -> po.setTaskName(asString(v)));
                putIfPresent(po, "title", data.get("title"), v -> {
                    if (po.getTaskName() == null) po.setTaskName(asString(v));
                });
                putIfPresent(po, "taskNo", data.get("taskNo"), v -> po.setTaskNo(asString(v)));
                putIfPresent(po, "projectId", data.get("projectId"), v -> po.setProjectId(asString(v)));
                putIfPresent(po, "stageId", data.get("stageId"), v -> po.setStageId(asString(v)));
                putIfPresent(po, "parentId", data.get("parentId"), v -> po.setParentId(asString(v)));
                putIfPresent(po, "status", data.get("status"), v -> po.setStatus(asString(v)));
                putIfPresent(po, "priority", data.get("priority"), v -> po.setPriority(asString(v)));
                putIfPresent(po, "readFlag", data.get("readFlag"), v -> po.setReadFlag(asString(v)));
                putIfPresent(po, "progress", data.get("progress"), v -> po.setProgress(parseInt(v)));
                putIfPresent(po, "executorId", data.get("executorId"), v -> po.setExecutorId(asString(v)));
                putIfPresent(po, "executorName", data.get("executorName"), v -> po.setExecutorName(asString(v)));
                putIfPresent(po, "planBeginDate", data.get("planBeginDate"), v -> po.setPlanBeginDate(parseDate(v)));
                putIfPresent(po, "planEndDate", data.get("planEndDate"), v -> po.setPlanEndDate(parseDate(v)));
                putIfPresent(po, "actualBeginDate", data.get("actualBeginDate"), v -> po.setActualBeginDate(parseDate(v)));
                putIfPresent(po, "actualEndDate", data.get("actualEndDate"), v -> po.setActualEndDate(parseDate(v)));
                putIfPresent(po, "estimateHours", data.get("estimateHours"), v -> po.setEstimateHours(parseDecimal(v)));
                putIfPresent(po, "actualHours", data.get("actualHours"), v -> po.setActualHours(parseDecimal(v)));
                putIfPresent(po, "description", data.get("description"), v -> po.setDescription(asString(v)));
                putIfPresent(po, "sort", data.get("sort"), v -> po.setSort(parseInt(v)));
                putIfPresent(po, "finishDate", data.get("finishDate"), v -> po.setFinishDate(parseDateTime(v)));
                putIfPresent(po, "finishUser", data.get("finishUser"), v -> po.setFinishUser(asString(v)));
                putIfPresent(po, "memo", data.get("memo"), v -> po.setMemo(asString(v)));
                putIfPresent(po, "type", data.get("type"), v -> po.setType(asString(v)));
                putIfPresent(po, "startDate", data.get("startDate"), v -> po.setStartDate(parseDateTime(v)));
                putIfPresent(po, "deadline", data.get("deadline"), v -> po.setDeadline(parseDateTime(v)));
                return po;
            }

            /** 通用转换工具：仅在 data[key] 非 null 时回调 setter。 */
            private void putIfPresent(OaTaskPO po, String key, Object value, java.util.function.Consumer<Object> setter) {
                if (value != null) setter.accept(value);
            }

            private String asString(Object v) { return v == null ? null : v.toString(); }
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
                    try {
                        return java.time.LocalDate.parse(v.toString().substring(0, 10)).atStartOfDay();
                    } catch (Exception e2) { return null; }
                }
            }
        };
    }
}