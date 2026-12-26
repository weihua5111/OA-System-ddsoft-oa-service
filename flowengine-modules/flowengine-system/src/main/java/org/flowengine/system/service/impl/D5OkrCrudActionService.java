package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.FeOkrKeyResult;
import org.flowengine.system.domain.FeOkrObjective;
import org.flowengine.system.domain.FeOkrReview;
import org.flowengine.system.mapper.FeOkrKeyResultMapper;
import org.flowengine.system.mapper.FeOkrObjectiveMapper;
import org.flowengine.system.mapper.FeOkrReviewMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 26 条 project.* 与 okr.* 能力中的 okr.* 部分：真实 PostgreSQL 读写。
 *
 * <p>FeOkr* Mapper/Entity 覆盖目标、KR、复盘主表；fe_okr_cycle/fe_okr_checkin/
 * fe_okr_plan/fe_okr_task_link 及支撑任务 collab_task 由 JdbcTemplate 读写。
 * 所有写操作校验权限、状态与幂等键，并在同一事务内写 Outbox 标准事件。
 */
@Service
@RequiredArgsConstructor
public class D5OkrCrudActionService {

    private static final String ACTION_CHECKIN_CREATE = "okr.checkin.create";
    private static final String ACTION_OBJECTIVE_DELETE = "okr.delete";
    private static final String ACTION_KR_CREATE = "okr.kr.create";
    private static final String ACTION_KR_UPDATE = "okr.kr.update";
    private static final String ACTION_OBJECTIVE_CREATE = "okr.objective.create";
    private static final String ACTION_PLAN_CREATE = "okr.plan.create";
    private static final String ACTION_OBJECTIVE_UPDATE = "okr.update";
    private static final Set<String> CONFIDENCES = Set.of("on_track", "at_risk", "off_track");
    private static final Set<String> OBJECTIVE_STATUSES = Set.of("draft", "active", "paused", "completed", "closed");
    private static final Set<String> KR_STATUSES = Set.of("draft", "active", "completed", "closed");

    private final D5ActionSupport support;
    private final FeOkrObjectiveMapper objectiveMapper;
    private final FeOkrKeyResultMapper krMapper;
    private final FeOkrReviewMapper reviewMapper;
    private final JdbcTemplate jdbcTemplate;

    public Map<String, Object> createOkrCheckin(Long krId, BigDecimal currentValue, String confidence,
                                                String progressDesc, Long planId, Long taskId, String requestKey) {
        return support.guarded("D5_OKR_CHECKIN_CREATE_FAILED", () -> docreateOkrCheckin(krId, currentValue, confidence, progressDesc, planId, taskId, requestKey));
    }

    @Transactional(rollbackFor = Exception.class)
    private Map<String, Object> docreateOkrCheckin(Long krId, BigDecimal currentValue, String confidence,
                                                String progressDesc, Long planId, Long taskId, String requestKey) {
        String tenantId = support.requirePermission("okr:checkin:add");
        Long id = support.requireId(krId, "krId", "D5_OKR_KR_ID_REQUIRED");
        BigDecimal current = support.requireValue(currentValue, "currentValue", "D5_OKR_CURRENT_VALUE_REQUIRED");
        String conf = confidence == null || confidence.isBlank() ? "on_track" : confidence.trim().toLowerCase();
        if (!CONFIDENCES.contains(conf)) {
            throw new ServiceException("[D5_OKR_CONFIDENCE_INVALID] 信心指数非法: " + conf);
        }
        FeOkrKeyResult kr = requireKr(tenantId, id);
        String key = support.resolveRequestKey(ACTION_CHECKIN_CREATE, requestKey,
                args("krId", id, "currentValue", current, "confidence", conf, "progressDesc", progressDesc,
                        "planId", planId, "taskId", taskId));
        if (support.alreadyExecuted(ACTION_CHECKIN_CREATE, tenantId, key)) {
            return checkinResult(existingCheckinId(tenantId, id, current, progressDesc), current, progress(kr.getStartValue(), kr.getTargetValue(), current), true);
        }
        int ratio = progress(kr.getStartValue(), kr.getTargetValue(), current);
        Integer maxWeek = jdbcTemplate.queryForObject(
                "SELECT MAX(cycle_week) FROM fe_okr_checkin WHERE tenant_id = ? AND key_result_id = ? "
                        + "AND del_flag = '0' AND granularity = 'week'",
                Integer.class, tenantId, kr.getId());
        int cycleWeek = (maxWeek == null ? 0 : maxWeek) + 1;
        LocalDateTime now = LocalDateTime.now();
        long checkinId = IdWorker.getId();
        jdbcTemplate.update("INSERT INTO fe_okr_checkin (id, key_result_id, objective_id, cycle_id, cycle_week, "
                        + "checkin_date, current_value, confidence, progress_desc, owner_id, dept_id, "
                        + "del_flag, tenant_id, version, create_by, create_time, granularity, plan_id, task_id) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, '0', ?, 0, ?, ?, 'week', ?, ?)",
                checkinId, kr.getId(), kr.getObjectiveId(), kr.getCycleId(), cycleWeek, LocalDate.now(), current,
                conf, progressDesc, kr.getOwnerId(), kr.getDeptId(), tenantId, support.actorId(), now, planId, taskId);
        kr.setCurrentValue(current);
        kr.setProgress(ratio);
        kr.setConfidence(conf);
        krMapper.updateById(kr);
        jdbcTemplate.update("UPDATE fe_okr_key_result SET update_by = ?, update_time = ? WHERE id = ? AND tenant_id = ?",
                support.actorId(), now, kr.getId(), tenantId);
        support.appendEvent("D5OkrCheckinCreated", "D5OkrCheckin", String.valueOf(checkinId), tenantId, key,
                Map.of("checkinId", checkinId, "krId", kr.getId(), "objectiveId", kr.getObjectiveId(),
                        "currentValue", current, "progress", ratio, "confidence", conf));
        return checkinResult(checkinId, current, ratio, false);
    }

    private Map<String, Object> checkinResult(Long checkinId, BigDecimal current, int progress, boolean idempotent) {
        Map<String, Object> out = D5ActionSupport.map();
        out.put("checkinId", checkinId == null ? "" : String.valueOf(checkinId));
        out.put("progress", progress);
        out.put("currentValue", current);
        out.put("created", !idempotent);
        out.put("idempotent", idempotent);
        return out;
    }

    private Long existingCheckinId(String tenantId, Long krId, BigDecimal current, String progressDesc) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id FROM fe_okr_checkin WHERE tenant_id = ? AND key_result_id = ? AND current_value = ? "
                        + "AND (CAST(? AS VARCHAR) IS NULL OR progress_desc = ?) AND del_flag = '0' ORDER BY id DESC LIMIT 1",
                tenantId, krId, current, progressDesc, progressDesc);
        return rows.isEmpty() ? null : ((Number) rows.get(0).get("id")).longValue();
    }

    public Map<String, Object> listOkrCheckins(Long objectiveId, Long krId, Integer limit) {
        String tenantId = support.requirePermission("okr:checkin:list");
        int size = clamp(limit, 50, 200);
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT c.id, c.objective_id, c.key_result_id, c.checkin_date, c.current_value, c.confidence, "
                        + "c.progress_desc, COALESCE(u.nick_name, '') AS owner_name "
                        + "FROM fe_okr_checkin c LEFT JOIN sys_user u ON u.user_id = c.owner_id "
                        + "WHERE c.tenant_id = ? AND c.del_flag = '0' "
                        + "AND (CAST(? AS BIGINT) IS NULL OR c.objective_id = ?) AND (CAST(? AS BIGINT) IS NULL OR c.key_result_id = ?) "
                        + "ORDER BY c.checkin_date DESC, c.id DESC LIMIT ?",
                tenantId, objectiveId, objectiveId, krId, krId, size);
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> item = D5ActionSupport.map();
            item.put("checkinId", String.valueOf(r.get("id")));
            item.put("objectiveId", stringOf(r.get("objective_id")));
            item.put("krId", String.valueOf(r.get("key_result_id")));
            item.put("checkinDate", dateText(r.get("checkin_date")));
            item.put("currentValue", decimalOf(r.get("current_value")));
            item.put("confidence", text(r.get("confidence")));
            item.put("progressDesc", text(r.get("progress_desc")));
            item.put("ownerName", text(r.get("owner_name")));
            items.add(item);
        }
        return D5ActionSupport.result(items);
    }

    public Map<String, Object> listOkrCycles() {
        String tenantId = support.requirePermission("okr:cycle:list");
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, cycle_name, cycle_type, start_date, end_date, status, is_current "
                        + "FROM fe_okr_cycle WHERE tenant_id = ? AND del_flag = '0' ORDER BY start_date DESC, id DESC",
                tenantId);
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> item = D5ActionSupport.map();
            item.put("cycleId", String.valueOf(r.get("id")));
            item.put("cycleName", text(r.get("cycle_name")));
            item.put("cycleType", text(r.get("cycle_type")));
            item.put("startDate", dateText(r.get("start_date")));
            item.put("endDate", dateText(r.get("end_date")));
            item.put("status", text(r.get("status")));
            item.put("isCurrent", text(r.get("is_current")));
            items.add(item);
        }
        return D5ActionSupport.result(items);
    }

    public Map<String, Object> deleteOkrObjective(Long id, String requestKey) {
        return support.guarded("D5_OKR_OBJECTIVE_DELETE_FAILED", () -> dodeleteOkrObjective(id, requestKey));
    }

    @Transactional(rollbackFor = Exception.class)
    private Map<String, Object> dodeleteOkrObjective(Long id, String requestKey) {
        String tenantId = support.requirePermission("okr:goal:remove");
        Long oid = support.requireId(id, "id", "D5_OKR_OBJECTIVE_ID_REQUIRED");
        String key = support.resolveRequestKey(ACTION_OBJECTIVE_DELETE, requestKey, args("id", oid));
        FeOkrObjective objective = requireObjective(tenantId, oid);
        if (support.alreadyExecuted(ACTION_OBJECTIVE_DELETE, tenantId, key)) {
            return objectiveResult(oid, true);
        }
        Long krCount = krMapper.selectCount(new LambdaQueryWrapper<FeOkrKeyResult>()
                .eq(FeOkrKeyResult::getTenantId, tenantId).eq(FeOkrKeyResult::getObjectiveId, oid)
                .eq(FeOkrKeyResult::getDelFlag, "0"));
        if (krCount != null && krCount > 0) {
            throw new ServiceException("[D5_OKR_OBJECTIVE_HAS_KR] 目标下仍有 " + krCount + " 条 KR，拒绝删除");
        }
        LocalDateTime now = LocalDateTime.now();
        int updated = objectiveMapper.update(null, new LambdaUpdateWrapper<FeOkrObjective>()
                .eq(FeOkrObjective::getId, oid).eq(FeOkrObjective::getTenantId, tenantId)
                .eq(FeOkrObjective::getDelFlag, "0")
                .set(FeOkrObjective::getDelFlag, "1")
                .set(FeOkrObjective::getUpdateBy, support.actorId())
                .set(FeOkrObjective::getUpdateTime, now));
        if (updated <= 0) {
            throw new ServiceException("[D5_OKR_OBJECTIVE_DELETE_FAILED] 目标删除失败: " + oid);
        }
        support.appendEvent("D5OkrObjectiveDeleted", "D5OkrObjective", String.valueOf(oid), tenantId, key,
                Map.of("objectiveId", oid, "title", text(objective.getTitle())));
        return objectiveResult(oid, false);
    }

    private Map<String, Object> objectiveResult(Long objectiveId, boolean idempotent) {
        Map<String, Object> out = D5ActionSupport.map();
        out.put("objectiveId", String.valueOf(objectiveId));
        out.put("deleted", !idempotent);
        out.put("idempotent", idempotent);
        return out;
    }

    public Map<String, Object> getOkrDetail(Long id) {
        String tenantId = support.requirePermission("okr:goal:query");
        FeOkrObjective row = requireObjective(tenantId, support.requireId(id, "id", "D5_OKR_OBJECTIVE_ID_REQUIRED"));
        String cycleName = queryText("SELECT cycle_name FROM fe_okr_cycle WHERE id = ? AND tenant_id = ?",
                row.getCycleId(), tenantId);
        String ownerName = queryText("SELECT nick_name FROM sys_user WHERE user_id = ? AND tenant_id = ?",
                row.getOwnerId(), tenantId);
        List<FeOkrKeyResult> krs = krMapper.selectList(new LambdaQueryWrapper<FeOkrKeyResult>()
                .eq(FeOkrKeyResult::getTenantId, tenantId).eq(FeOkrKeyResult::getObjectiveId, row.getId())
                .eq(FeOkrKeyResult::getDelFlag, "0").orderByAsc(FeOkrKeyResult::getSortOrder));
        List<Map<String, Object>> krViews = new ArrayList<>();
        for (FeOkrKeyResult kr : krs) {
            Map<String, Object> item = D5ActionSupport.map();
            item.put("krId", String.valueOf(kr.getId()));
            item.put("krNo", text(kr.getKrNo()));
            item.put("title", text(kr.getTitle()));
            item.put("description", text(kr.getDescription()));
            item.put("unit", text(kr.getUnit()));
            item.put("startValue", kr.getStartValue());
            item.put("targetValue", kr.getTargetValue());
            item.put("currentValue", kr.getCurrentValue());
            item.put("progress", nvl(kr.getProgress()));
            item.put("confidence", text(kr.getConfidence()));
            item.put("status", text(kr.getStatus()));
            krViews.add(item);
        }
        Map<String, Object> out = D5ActionSupport.map();
        out.put("objectiveId", String.valueOf(row.getId()));
        out.put("cycleId", stringOf(row.getCycleId()));
        out.put("cycleName", cycleName);
        out.put("objectiveNo", text(row.getObjectiveNo()));
        out.put("title", text(row.getTitle()));
        out.put("description", text(row.getDescription()));
        out.put("level", text(row.getLevel()));
        out.put("progress", nvl(row.getProgress()));
        out.put("status", text(row.getStatus()));
        out.put("isPublic", text(row.getIsPublic()));
        out.put("ownerName", ownerName);
        out.put("createTime", row.getCreateTime() == null ? "" : String.valueOf(row.getCreateTime()));
        out.put("keyResults", krViews);
        return out;
    }

    public Map<String, Object> createOkrKeyResult(Long objectiveId, String title, String description, String unit,
                                                  BigDecimal startValue, BigDecimal targetValue,
                                                  BigDecimal currentValue, String requestKey) {
        return support.guarded("D5_OKR_KR_CREATE_FAILED", () -> docreateOkrKeyResult(objectiveId, title, description, unit, startValue, targetValue, currentValue, requestKey));
    }

    @Transactional(rollbackFor = Exception.class)
    private Map<String, Object> docreateOkrKeyResult(Long objectiveId, String title, String description, String unit,
                                                  BigDecimal startValue, BigDecimal targetValue,
                                                  BigDecimal currentValue, String requestKey) {
        String tenantId = support.requirePermission("okr:keyResult:add");
        Long oid = support.requireId(objectiveId, "objectiveId", "D5_OKR_OBJECTIVE_ID_REQUIRED");
        String subject = support.requireText(title, "title", "D5_OKR_KR_TITLE_REQUIRED");
        FeOkrObjective objective = requireObjective(tenantId, oid);
        BigDecimal start = startValue == null ? BigDecimal.ZERO : startValue;
        BigDecimal target = targetValue == null ? BigDecimal.ONE : targetValue;
        BigDecimal current = currentValue == null ? start : currentValue;
        String key = support.resolveRequestKey(ACTION_KR_CREATE, requestKey,
                args("objectiveId", oid, "title", subject, "description", description, "unit", unit,
                        "startValue", start, "targetValue", target, "currentValue", current));
        String krNo = "KR-" + support.shortCode(tenantId, key);
        if (support.alreadyExecuted(ACTION_KR_CREATE, tenantId, key)) {
            FeOkrKeyResult exists = findKrByNo(tenantId, krNo);
            if (exists != null) {
                return krCreatedResult(exists, true);
            }
        }
        FeOkrKeyResult exists = findKrByNo(tenantId, krNo);
        if (exists != null) {
            return krCreatedResult(exists, true);
        }
        LocalDateTime now = LocalDateTime.now();
        FeOkrKeyResult row = new FeOkrKeyResult();
        row.setId(IdWorker.getId());
        row.setObjectiveId(oid);
        row.setCycleId(objective.getCycleId());
        row.setKrNo(krNo);
        row.setTitle(subject);
        row.setDescription(description);
        row.setUnit(unit);
        row.setStartValue(start);
        row.setTargetValue(target);
        row.setCurrentValue(current);
        row.setOwnerId(objective.getOwnerId());
        row.setDeptId(objective.getDeptId());
        row.setWeight(BigDecimal.ONE);
        row.setConfidence("on_track");
        row.setProgress(progress(start, target, current));
        row.setStatus("active");
        row.setSortOrder(0);
        row.setDelFlag("0");
        row.setTenantId(tenantId);
        row.setVersion(0);
        krMapper.insert(row);
        jdbcTemplate.update("UPDATE fe_okr_key_result SET create_by = ?, create_time = ? WHERE id = ? AND tenant_id = ?",
                support.actorId(), now, row.getId(), tenantId);
        support.appendEvent("D5OkrKeyResultCreated", "D5OkrKeyResult", String.valueOf(row.getId()), tenantId, key,
                Map.of("krId", row.getId(), "krNo", krNo, "objectiveId", oid, "title", subject));
        return krCreatedResult(row, false);
    }

    private Map<String, Object> krCreatedResult(FeOkrKeyResult row, boolean idempotent) {
        Map<String, Object> out = D5ActionSupport.map();
        out.put("krId", String.valueOf(row.getId()));
        out.put("krNo", text(row.getKrNo()));
        out.put("created", !idempotent);
        out.put("idempotent", idempotent);
        return out;
    }

    private FeOkrKeyResult findKrByNo(String tenantId, String krNo) {
        return krMapper.selectOne(new LambdaQueryWrapper<FeOkrKeyResult>()
                .eq(FeOkrKeyResult::getTenantId, tenantId).eq(FeOkrKeyResult::getKrNo, krNo)
                .eq(FeOkrKeyResult::getDelFlag, "0").last("LIMIT 1"));
    }

    public Map<String, Object> listOkrKeyResults(Long objectiveId) {
        String tenantId = support.requirePermission("okr:keyResult:list");
        Long oid = support.requireId(objectiveId, "objectiveId", "D5_OKR_OBJECTIVE_ID_REQUIRED");
        requireObjective(tenantId, oid);
        List<FeOkrKeyResult> rows = krMapper.selectList(new LambdaQueryWrapper<FeOkrKeyResult>()
                .eq(FeOkrKeyResult::getTenantId, tenantId).eq(FeOkrKeyResult::getObjectiveId, oid)
                .eq(FeOkrKeyResult::getDelFlag, "0").orderByAsc(FeOkrKeyResult::getSortOrder));
        List<Map<String, Object>> items = new ArrayList<>();
        for (FeOkrKeyResult r : rows) {
            Map<String, Object> item = D5ActionSupport.map();
            item.put("krId", String.valueOf(r.getId()));
            item.put("krNo", text(r.getKrNo()));
            item.put("title", text(r.getTitle()));
            item.put("description", text(r.getDescription()));
            item.put("metricType", text(r.getMetricType()));
            item.put("unit", text(r.getUnit()));
            item.put("startValue", r.getStartValue());
            item.put("targetValue", r.getTargetValue());
            item.put("currentValue", r.getCurrentValue());
            item.put("progress", nvl(r.getProgress()));
            item.put("confidence", text(r.getConfidence()));
            item.put("status", text(r.getStatus()));
            items.add(item);
        }
        return D5ActionSupport.result(items);
    }

    public Map<String, Object> updateOkrKeyResult(Long krId, String title, BigDecimal currentValue,
                                                  String status, String confidence, String requestKey) {
        return support.guarded("D5_OKR_KR_UPDATE_FAILED", () -> doupdateOkrKeyResult(krId, title, currentValue, status, confidence, requestKey));
    }

    @Transactional(rollbackFor = Exception.class)
    private Map<String, Object> doupdateOkrKeyResult(Long krId, String title, BigDecimal currentValue,
                                                  String status, String confidence, String requestKey) {
        String tenantId = support.requirePermission("okr:keyResult:edit");
        Long id = support.requireId(krId, "krId", "D5_OKR_KR_ID_REQUIRED");
        String nextStatus = status == null || status.isBlank() ? null : status.trim().toLowerCase();
        if (nextStatus != null && !KR_STATUSES.contains(nextStatus)) {
            throw new ServiceException("[D5_OKR_KR_STATUS_INVALID] KR 状态非法: " + nextStatus);
        }
        String conf = confidence == null || confidence.isBlank() ? null : confidence.trim().toLowerCase();
        if (conf != null && !CONFIDENCES.contains(conf)) {
            throw new ServiceException("[D5_OKR_CONFIDENCE_INVALID] 信心指数非法: " + conf);
        }
        if (title == null && currentValue == null && nextStatus == null && conf == null) {
            throw new ServiceException("[D5_OKR_KR_UPDATE_EMPTY] 至少需要更新一个 KR 字段");
        }
        String key = support.resolveRequestKey(ACTION_KR_UPDATE, requestKey,
                args("krId", id, "title", title, "currentValue", currentValue, "status", nextStatus,
                        "confidence", conf));
        FeOkrKeyResult row = requireKr(tenantId, id);
        if (support.alreadyExecuted(ACTION_KR_UPDATE, tenantId, key)) {
            return krUpdateResult(id, row.getCurrentValue(), nvl(row.getProgress()), true);
        }
        if (title != null && !title.isBlank()) {
            row.setTitle(title.trim());
        }
        if (currentValue != null) {
            row.setCurrentValue(currentValue);
            row.setProgress(progress(row.getStartValue(), row.getTargetValue(), currentValue));
        }
        if (nextStatus != null) {
            row.setStatus(nextStatus);
        }
        if (conf != null) {
            row.setConfidence(conf);
        }
        row.setVersion(row.getVersion() == null ? 1 : row.getVersion() + 1);
        krMapper.updateById(row);
        LocalDateTime now = LocalDateTime.now();
        jdbcTemplate.update("UPDATE fe_okr_key_result SET update_by = ?, update_time = ? WHERE id = ? AND tenant_id = ?",
                support.actorId(), now, id, tenantId);
        support.appendEvent("D5OkrKeyResultUpdated", "D5OkrKeyResult", String.valueOf(id), tenantId, key,
                Map.of("krId", id, "progress", nvl(row.getProgress()), "currentValue", row.getCurrentValue(),
                        "status", text(row.getStatus())));
        return krUpdateResult(id, row.getCurrentValue(), nvl(row.getProgress()), false);
    }

    private Map<String, Object> krUpdateResult(Long krId, BigDecimal currentValue, int progress, boolean idempotent) {
        Map<String, Object> out = D5ActionSupport.map();
        out.put("krId", String.valueOf(krId));
        out.put("progress", progress);
        out.put("currentValue", currentValue);
        out.put("updated", !idempotent);
        out.put("idempotent", idempotent);
        return out;
    }

    public Map<String, Object> createOkrObjective(String title, String description, Long cycleId,
                                                  BigDecimal weight, String requestKey) {
        return support.guarded("D5_OKR_OBJECTIVE_CREATE_FAILED", () -> docreateOkrObjective(title, description, cycleId, weight, requestKey));
    }

    @Transactional(rollbackFor = Exception.class)
    private Map<String, Object> docreateOkrObjective(String title, String description, Long cycleId,
                                                  BigDecimal weight, String requestKey) {
        String tenantId = support.requirePermission("okr:goal:add");
        String subject = support.requireText(title, "title", "D5_OKR_TITLE_REQUIRED");
        if (weight != null && (weight.compareTo(BigDecimal.ZERO) < 0 || weight.compareTo(BigDecimal.ONE) > 0)) {
            throw new ServiceException("[D5_OKR_WEIGHT_INVALID] 目标权重必须介于 0 与 1 之间");
        }
        String key = support.resolveRequestKey(ACTION_OBJECTIVE_CREATE, requestKey,
                args("title", subject, "description", description, "cycleId", cycleId, "weight", weight));
        Long cycle = cycleId;
        if (cycle == null) {
            List<Map<String, Object>> current = jdbcTemplate.queryForList(
                    "SELECT id FROM fe_okr_cycle WHERE tenant_id = ? AND del_flag = '0' AND is_current = '1' LIMIT 1",
                    tenantId);
            if (current.isEmpty()) {
                throw new ServiceException("[D5_OKR_CYCLE_NOT_FOUND] 未找到当前进行中的 OKR 周期");
            }
            cycle = ((Number) current.get(0).get("id")).longValue();
        } else {
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(1) FROM fe_okr_cycle WHERE id = ? AND tenant_id = ? AND del_flag = '0'",
                    Integer.class, cycle, tenantId);
            if (count == null || count == 0) {
                throw new ServiceException("[D5_OKR_CYCLE_NOT_FOUND] OKR 周期不存在或跨租户: " + cycle);
            }
        }
        String objectiveNo = "OBJ-" + support.shortCode(tenantId, key);
        if (support.alreadyExecuted(ACTION_OBJECTIVE_CREATE, tenantId, key)) {
            FeOkrObjective exists = findObjectiveByNo(tenantId, objectiveNo);
            if (exists != null) {
                return objectiveCreatedResult(exists, true);
            }
        }
        FeOkrObjective exists = findObjectiveByNo(tenantId, objectiveNo);
        if (exists != null) {
            return objectiveCreatedResult(exists, true);
        }
        Long actor = support.actorId();
        LocalDateTime now = LocalDateTime.now();
        FeOkrObjective row = new FeOkrObjective();
        row.setId(IdWorker.getId());
        row.setCycleId(cycle);
        row.setParentId(0L);
        row.setObjectiveNo(objectiveNo);
        row.setTitle(subject);
        row.setDescription(description);
        row.setLevel(1);
        row.setOwnerId(actor);
        row.setWeight(weight == null ? BigDecimal.ONE : weight);
        row.setProgress(0);
        row.setStatus("draft");
        row.setObjectiveType("committed");
        row.setIsPublic("0");
        row.setSortOrder(0);
        row.setDelFlag("0");
        row.setTenantId(tenantId);
        row.setVersion(0);
        objectiveMapper.insert(row);
        jdbcTemplate.update("UPDATE fe_okr_objective SET create_by = ?, create_time = ? WHERE id = ? AND tenant_id = ?",
                actor, now, row.getId(), tenantId);
        support.appendEvent("D5OkrObjectiveCreated", "D5OkrObjective", String.valueOf(row.getId()), tenantId, key,
                Map.of("objectiveId", row.getId(), "cycleId", cycle, "title", subject));
        return objectiveCreatedResult(row, false);
    }

    private Map<String, Object> objectiveCreatedResult(FeOkrObjective row, boolean idempotent) {
        Map<String, Object> out = D5ActionSupport.map();
        out.put("objectiveId", String.valueOf(row.getId()));
        out.put("cycleId", stringOf(row.getCycleId()));
        out.put("title", text(row.getTitle()));
        out.put("created", !idempotent);
        out.put("idempotent", idempotent);
        return out;
    }

    private FeOkrObjective findObjectiveByNo(String tenantId, String no) {
        return objectiveMapper.selectOne(new LambdaQueryWrapper<FeOkrObjective>()
                .eq(FeOkrObjective::getTenantId, tenantId).eq(FeOkrObjective::getObjectiveNo, no)
                .eq(FeOkrObjective::getDelFlag, "0").last("LIMIT 1"));
    }

    public Map<String, Object> listOkrObjectives(Integer limit) {
        String tenantId = support.requirePermission("okr:goal:list");
        int size = clamp(limit, 50, 200);
        List<Map<String, Object>> cycleNames = jdbcTemplate.queryForList(
                "SELECT id, cycle_name FROM fe_okr_cycle WHERE tenant_id = ? AND del_flag = '0'", tenantId);
        Map<Long, String> names = new LinkedHashMap<>();
        for (Map<String, Object> c : cycleNames) {
            names.put(((Number) c.get("id")).longValue(), text(c.get("cycle_name")));
        }
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, title, cycle_id, level, progress, status, objective_type, create_time "
                        + "FROM fe_okr_objective WHERE tenant_id = ? AND del_flag = '0' "
                        + "ORDER BY create_time DESC, id DESC LIMIT ?", tenantId, size);
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> item = D5ActionSupport.map();
            item.put("objectiveId", String.valueOf(r.get("id")));
            item.put("title", text(r.get("title")));
            item.put("cycleId", stringOf(r.get("cycle_id")));
            item.put("cycleName", names.getOrDefault(numOf(r.get("cycle_id")), ""));
            item.put("level", nvl(r.get("level")));
            item.put("progress", nvl(r.get("progress")));
            item.put("status", text(r.get("status")));
            item.put("objectiveType", text(r.get("objective_type")));
            item.put("createTime", dateTimeText(r.get("create_time")));
            items.add(item);
        }
        return D5ActionSupport.result(items);
    }

    public Map<String, Object> createOkrPlan(Long objectiveId, Long krId, String title, String description,
                                             String startDate, String endDate, List<Map<String, Object>> tasks,
                                             String requestKey) {
        return support.guarded("D5_OKR_PLAN_CREATE_FAILED", () -> docreateOkrPlan(objectiveId, krId, title, description, startDate, endDate, tasks, requestKey));
    }

    @Transactional(rollbackFor = Exception.class)
    private Map<String, Object> docreateOkrPlan(Long objectiveId, Long krId, String title, String description,
                                             String startDate, String endDate, List<Map<String, Object>> tasks,
                                             String requestKey) {
        String tenantId = support.requirePermission("okr:plan:save");
        Long oid = support.requireId(objectiveId, "objectiveId", "D5_OKR_OBJECTIVE_ID_REQUIRED");
        Long kid = support.requireId(krId, "krId", "D5_OKR_KR_ID_REQUIRED");
        String subject = support.requireText(title, "title", "D5_OKR_PLAN_TITLE_REQUIRED");
        if (subject.length() > 200) {
            throw new ServiceException("[D5_OKR_PLAN_TITLE_TOO_LONG] 行动计划标题不能超过 200 字");
        }
        if (description != null && description.length() > 1000) {
            throw new ServiceException("[D5_OKR_PLAN_DESC_TOO_LONG] 行动计划描述不能超过 1000 字");
        }
        if (tasks == null || tasks.isEmpty()) {
            throw new ServiceException("[D5_OKR_PLAN_TASKS_REQUIRED] 行动计划至少需要一项支撑任务");
        }
        FeOkrObjective objective = requireObjective(tenantId, oid);
        FeOkrKeyResult kr = requireKr(tenantId, kid);
        if (!oid.equals(kr.getObjectiveId())) {
            throw new ServiceException("[D5_OKR_PLAN_KR_MISMATCH] KR 不属于指定目标: " + kid);
        }
        LocalDate start = parseDate(startDate, "startDate");
        LocalDate end = parseDate(endDate, "endDate");
        if (start != null && end != null && end.isBefore(start)) {
            throw new ServiceException("[D5_OKR_PLAN_DATE_INVALID] endDate 不能早于 startDate");
        }
        String key = support.resolveRequestKey(ACTION_PLAN_CREATE, requestKey,
                args("objectiveId", oid, "krId", kid, "title", subject, "description", description,
                        "startDate", startDate, "endDate", endDate, "tasks", tasks));
        String keyJson = "{\"requestKey\":\"" + key.replace("\\", "\\\\").replace("\"", "\\\"") + "\"}";
        if (support.alreadyExecuted(ACTION_PLAN_CREATE, tenantId, key)) {
            Long existing = findPlanIdByKey(tenantId, oid, kid, keyJson);
            if (existing != null) {
                return planCreatedResult(existing, true);
            }
        }
        Long existing = findPlanIdByKey(tenantId, oid, kid, keyJson);
        if (existing != null) {
            return planCreatedResult(existing, true);
        }
        Long actor = support.actorId();
        LocalDateTime now = LocalDateTime.now();
        long planId = IdWorker.getId();
        jdbcTemplate.update("INSERT INTO fe_okr_plan (id, kr_id, objective_id, cycle_id, title, description, "
                        + "start_date, end_date, owner_id, dept_id, sort_order, del_flag, tenant_id, version, "
                        + "create_by, create_time, attach_json) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0, '0', ?, 0, ?, ?, ?)",
                planId, kid, oid, objective.getCycleId(), subject, description, start, end,
                objective.getOwnerId(), objective.getDeptId(), tenantId, actor, now, keyJson);
        List<Long> taskIds = new ArrayList<>();
        int sort = 0;
        for (Map<String, Object> task : tasks) {
            Object rawTitle = task == null ? null : task.get("title");
            if (rawTitle == null || String.valueOf(rawTitle).isBlank()) {
                throw new ServiceException("[D5_OKR_TASK_TITLE_REQUIRED] 支撑任务缺少 title");
            }
            long taskId = IdWorker.getId();
            Long owner = numOf(task.get("ownerId"));
            Long dept = numOf(task.get("deptId"));
            Long project = numOf(task.get("projectId"));
            jdbcTemplate.update("INSERT INTO collab_task (id, task_no, title, description, status, priority, level, "
                            + "progress, read_flag, version, del_flag, tenant_id, owner_id, creator_id, dept_id, "
                            + "project_id, plan_start, plan_end, create_by, create_time, sort_order) "
                            + "VALUES (?, ?, ?, ?, 1, 2, 1, 0, 0, 0, 0, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    taskId, "OKRT-" + support.shortCode(tenantId, key) + "-" + (++sort),
                    String.valueOf(rawTitle).trim(), text(task.get("description")), tenantId,
                    owner == null ? objective.getOwnerId() : owner, actor,
                    dept == null ? objective.getDeptId() : dept, project,
                    parseDate(text(task.get("planStart")), "planStart"),
                    parseDate(text(task.get("planEnd")), "planEnd"),
                    actor, now, sort);
            jdbcTemplate.update("INSERT INTO fe_okr_task_link (id, key_result_id, objective_id, cycle_id, "
                            + "task_id, link_type, milestone_flag, sort_order, del_flag, tenant_id, version, plan_id) "
                            + "VALUES (?, ?, ?, ?, ?, 'support', '0', ?, '0', ?, 0, ?)",
                    IdWorker.getId(), kid, oid, objective.getCycleId(), taskId, sort, tenantId, planId);
            taskIds.add(taskId);
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("planId", planId);
        body.put("objectiveId", oid);
        body.put("krId", kid);
        body.put("title", subject);
        body.put("taskIds", taskIds);
        support.appendEvent("D5OkrPlanCreated", "D5OkrPlan", String.valueOf(planId), tenantId, key, body);
        return planCreatedResult(planId, false);
    }

    private Map<String, Object> planCreatedResult(Long planId, boolean idempotent) {
        Map<String, Object> out = D5ActionSupport.map();
        out.put("planId", String.valueOf(planId));
        out.put("created", !idempotent);
        out.put("idempotent", idempotent);
        return out;
    }

    private Long findPlanIdByKey(String tenantId, Long objectiveId, Long krId, String keyJson) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id FROM fe_okr_plan WHERE tenant_id = ? AND objective_id = ? AND kr_id = ? "
                        + "AND attach_json = ? AND del_flag = '0' ORDER BY id DESC LIMIT 1",
                tenantId, objectiveId, krId, keyJson);
        return rows.isEmpty() ? null : ((Number) rows.get(0).get("id")).longValue();
    }

    public Map<String, Object> listOkrPlans(Long objectiveId) {
        String tenantId = support.requirePermission("okr:plan:list");
        Long oid = support.requireId(objectiveId, "objectiveId", "D5_OKR_OBJECTIVE_ID_REQUIRED");
        requireObjective(tenantId, oid);
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT p.id, p.kr_id, p.title, p.description, p.start_date, p.end_date, "
                        + "(SELECT COUNT(1) FROM fe_okr_task_link l JOIN collab_task t ON t.id = l.task_id "
                        + "WHERE l.plan_id = p.id AND l.del_flag = '0' AND t.del_flag = 0) AS task_count, "
                        + "(SELECT COALESCE(AVG(t.progress), 0) FROM fe_okr_task_link l JOIN collab_task t "
                        + "ON t.id = l.task_id WHERE l.plan_id = p.id AND l.del_flag = '0' AND t.del_flag = 0) "
                        + "AS task_progress FROM fe_okr_plan p "
                        + "WHERE p.tenant_id = ? AND p.objective_id = ? AND p.del_flag = '0' ORDER BY p.id",
                tenantId, oid);
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            int count = nvl(r.get("task_count"));
            int avg = (int) Math.round(decimalOf(r.get("task_progress")).doubleValue());
            String status = count == 0 ? "draft" : (avg >= 100 ? "completed" : (avg > 0 ? "active" : "planned"));
            Map<String, Object> item = D5ActionSupport.map();
            item.put("planId", String.valueOf(r.get("id")));
            item.put("krId", stringOf(r.get("kr_id")));
            item.put("title", text(r.get("title")));
            item.put("description", text(r.get("description")));
            item.put("startDate", dateText(r.get("start_date")));
            item.put("endDate", dateText(r.get("end_date")));
            item.put("status", status);
            item.put("progress", avg);
            items.add(item);
        }
        return D5ActionSupport.result(items);
    }

    public Map<String, Object> listOkrReviews(String keyword, Integer limit) {
        String tenantId = support.requirePermission("okr:review:list");
        int size = clamp(limit, 50, 200);
        String kw = keyword == null || keyword.isBlank() ? null : keyword.trim();
        List<FeOkrReview> rows = reviewMapper.selectList(new LambdaQueryWrapper<FeOkrReview>()
                .eq(FeOkrReview::getTenantId, tenantId).eq(FeOkrReview::getDelFlag, "0")
                .and(kw != null, w -> w.like(FeOkrReview::getTitle, kw).or().like(FeOkrReview::getSummary, kw))
                .orderByDesc(FeOkrReview::getCreateTime).last("LIMIT " + size));
        List<Map<String, Object>> items = new ArrayList<>();
        for (FeOkrReview r : rows) {
            Map<String, Object> item = D5ActionSupport.map();
            item.put("reviewId", String.valueOf(r.getId()));
            item.put("cycleId", stringOf(r.getCycleId()));
            item.put("objectiveId", stringOf(r.getObjectiveId()));
            item.put("title", text(r.getTitle()));
            item.put("summary", text(r.getSummary()));
            item.put("goodPoints", text(r.getGoodPoints()));
            item.put("badPoints", text(r.getBadPoints()));
            item.put("status", text(r.getStatus()));
            item.put("isShared", text(r.getIsShared()));
            item.put("createTime", r.getCreateTime() == null ? "" : String.valueOf(r.getCreateTime()));
            items.add(item);
        }
        return D5ActionSupport.result(items);
    }

    public Map<String, Object> updateOkrObjective(Long id, String title, String description, String status,
                                                  Integer progress, String requestKey) {
        return support.guarded("D5_OKR_OBJECTIVE_UPDATE_FAILED", () -> doupdateOkrObjective(id, title, description, status, progress, requestKey));
    }

    @Transactional(rollbackFor = Exception.class)
    private Map<String, Object> doupdateOkrObjective(Long id, String title, String description, String status,
                                                  Integer progress, String requestKey) {
        String tenantId = support.requirePermission("okr:goal:edit");
        Long oid = support.requireId(id, "id", "D5_OKR_OBJECTIVE_ID_REQUIRED");
        String nextStatus = status == null || status.isBlank() ? null : status.trim().toLowerCase();
        if (nextStatus != null && !OBJECTIVE_STATUSES.contains(nextStatus)) {
            throw new ServiceException("[D5_OKR_OBJECTIVE_STATUS_INVALID] 目标状态非法: " + nextStatus);
        }
        if (progress != null && (progress < 0 || progress > 100)) {
            throw new ServiceException("[D5_OKR_PROGRESS_INVALID] 目标进度必须介于 0 与 100 之间");
        }
        if (title == null && description == null && nextStatus == null && progress == null) {
            throw new ServiceException("[D5_OKR_OBJECTIVE_UPDATE_EMPTY] 至少需要更新一个目标字段");
        }
        String key = support.resolveRequestKey(ACTION_OBJECTIVE_UPDATE, requestKey,
                args("id", oid, "title", title, "description", description, "status", nextStatus,
                        "progress", progress));
        FeOkrObjective row = requireObjective(tenantId, oid);
        if (support.alreadyExecuted(ACTION_OBJECTIVE_UPDATE, tenantId, key)) {
            return objectiveUpdateResult(oid, true);
        }
        if (title != null && !title.isBlank()) {
            row.setTitle(title.trim());
        }
        if (description != null) {
            row.setDescription(description);
        }
        if (nextStatus != null) {
            row.setStatus(nextStatus);
        }
        if (progress != null) {
            row.setProgress(progress);
        }
        row.setVersion(row.getVersion() == null ? 1 : row.getVersion() + 1);
        objectiveMapper.updateById(row);
        LocalDateTime now = LocalDateTime.now();
        jdbcTemplate.update("UPDATE fe_okr_objective SET update_by = ?, update_time = ? WHERE id = ? AND tenant_id = ?",
                support.actorId(), now, oid, tenantId);
        support.appendEvent("D5OkrObjectiveUpdated", "D5OkrObjective", String.valueOf(oid), tenantId, key,
                Map.of("objectiveId", oid, "title", text(row.getTitle()), "status", text(row.getStatus()),
                        "progress", nvl(row.getProgress())));
        return objectiveUpdateResult(oid, false);
    }

    private Map<String, Object> objectiveUpdateResult(Long objectiveId, boolean idempotent) {
        Map<String, Object> out = D5ActionSupport.map();
        out.put("objectiveId", String.valueOf(objectiveId));
        out.put("updated", !idempotent);
        out.put("idempotent", idempotent);
        return out;
    }

    private FeOkrObjective requireObjective(String tenantId, Long id) {
        FeOkrObjective row = objectiveMapper.selectById(id);
        if (row == null || !tenantId.equals(row.getTenantId()) || !"0".equals(row.getDelFlag())) {
            throw new ServiceException("[D5_OKR_OBJECTIVE_NOT_FOUND] OKR 目标不存在或跨租户: " + id);
        }
        return row;
    }

    private FeOkrKeyResult requireKr(String tenantId, Long id) {
        FeOkrKeyResult row = krMapper.selectById(id);
        if (row == null || !tenantId.equals(row.getTenantId()) || !"0".equals(row.getDelFlag())) {
            throw new ServiceException("[D5_OKR_KR_NOT_FOUND] OKR 关键结果不存在或跨租户: " + id);
        }
        return row;
    }

    private String queryText(String sql, Object... params) {
        try {
            return text(jdbcTemplate.queryForObject(sql, String.class, params));
        } catch (Exception e) {
            return "";
        }
    }

    private static int progress(BigDecimal start, BigDecimal target, BigDecimal current) {
        if (start == null || target == null || current == null) {
            return 0;
        }
        BigDecimal span = target.subtract(start);
        if (span.compareTo(BigDecimal.ZERO) == 0) {
            return 0;
        }
        BigDecimal ratio = current.subtract(start).divide(span, 0, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100));
        return Math.max(0, Math.min(100, ratio.intValue()));
    }

    private static LocalDate parseDate(String value, String field) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (Exception e) {
            throw new ServiceException("[D5_PARAM_INVALID] 日期格式非法: " + field, e);
        }
    }

    private static int clamp(Integer value, int def, int max) {
        if (value == null || value < 1) {
            return def;
        }
        return Math.min(value, max);
    }

    private static Map<String, Object> args(Object... kv) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            out.put(String.valueOf(kv[i]), kv[i + 1]);
        }
        return out;
    }

    private static String text(Object v) {
        return v == null ? "" : String.valueOf(v);
    }

    private static String dateText(Object v) {
        return v == null ? "" : String.valueOf(v).substring(0, Math.min(10, String.valueOf(v).length()));
    }

    private static String dateTimeText(Object v) {
        return v == null ? "" : String.valueOf(v);
    }

    private static String stringOf(Object v) {
        return v == null ? "" : String.valueOf(v);
    }

    private static Long numOf(Object v) {
        if (v == null || String.valueOf(v).isBlank()) {
            return null;
        }
        if (v instanceof Number n) {
            return n.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            throw new ServiceException("[D5_PARAM_INVALID] 字段必须为数字", e);
        }
    }

    private static BigDecimal decimalOf(Object v) {
        if (v == null) {
            return BigDecimal.ZERO;
        }
        if (v instanceof BigDecimal bd) {
            return bd;
        }
        if (v instanceof Number n) {
            return BigDecimal.valueOf(n.doubleValue());
        }
        return new BigDecimal(String.valueOf(v));
    }

    private static int nvl(Integer v) {
        return v == null ? 0 : v;
    }

    private static int nvl(Object v) {
        return v instanceof Number n ? n.intValue() : 0;
    }
}
