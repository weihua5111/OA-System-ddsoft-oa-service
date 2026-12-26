package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.PmIssue;
import org.flowengine.system.domain.PmProject;
import org.flowengine.system.domain.PmRisk;
import org.flowengine.system.mapper.PmIssueMapper;
import org.flowengine.system.mapper.PmProjectMapper;
import org.flowengine.system.mapper.PmRiskMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 26 条 project.* 与 okr.* 能力中的 project.* 部分：真实 PostgreSQL 读写。
 *
 * <p>Pm* Mapper/Entity 覆盖项目、问题、风险主表；pm_member/pm_milestone/pm_stage/
 * pm_project_type/fe_form_template 等无实体映射的表由 JdbcTemplate 读写。
 * 所有写操作校验权限、状态与幂等键，并在同一事务内写 Outbox 标准事件。
 */
@Service
@RequiredArgsConstructor
public class D5ProjectActionService {

    private static final String ACTION_CREATE = "project.create";
    private static final String ACTION_ISSUE_CREATE = "project.issue.create";
    private static final String ACTION_MEMBER_ADD = "project.member.add";
    private static final String ACTION_UPDATE = "project.update";
    private static final Set<String> VISIBILITIES = Set.of("public", "private");
    private static final Set<String> ISSUE_TYPES = Set.of("general", "nonconformity", "risk", "change", "defect");
    private static final Set<String> PRIORITIES = Set.of("P0", "P1", "P2", "P3");
    private static final Set<String> MEMBER_ROLES = Set.of("owner", "admin", "member", "guest");

    private final D5ActionSupport support;
    private final PmProjectMapper projectMapper;
    private final PmIssueMapper issueMapper;
    private final PmRiskMapper riskMapper;
    private final JdbcTemplate jdbcTemplate;

    public Map<String, Object> createProject(String name, String description, String plannedStart, String plannedEnd,
                                             String visibility, Long typeId, String requestKey) {
        return support.guarded("D5_PROJECT_CREATE_FAILED", () -> docreateProject(name, description, plannedStart, plannedEnd, visibility, typeId, requestKey));
    }

    @Transactional(rollbackFor = Exception.class)
    private Map<String, Object> docreateProject(String name, String description, String plannedStart, String plannedEnd,
                                             String visibility, Long typeId, String requestKey) {
        String tenantId = support.requirePermission("pm:project:add");
        String title = support.requireText(name, "name", "D5_PROJECT_NAME_REQUIRED");
        Long type = support.requireId(typeId, "typeId", "D5_PROJECT_TYPE_REQUIRED");
        String vis = visibility == null || visibility.isBlank() ? "public" : visibility.trim();
        if (!VISIBILITIES.contains(vis)) {
            throw new ServiceException("[D5_PROJECT_VISIBILITY_INVALID] 项目可见性非法: " + vis);
        }
        LocalDate start = parseDate(plannedStart, "plannedStart");
        LocalDate end = parseDate(plannedEnd, "plannedEnd");
        if (start != null && end != null && end.isBefore(start)) {
            throw new ServiceException("[D5_PROJECT_DATE_INVALID] plannedEnd 不能早于 plannedStart");
        }
        Integer typeCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(1) FROM pm_project_type WHERE id = ? AND tenant_id = ? AND del_flag = '0'",
                Integer.class, type, tenantId);
        if (typeCount == null || typeCount == 0) {
            throw new ServiceException("[D5_PROJECT_TYPE_NOT_FOUND] 项目类型不存在或跨租户: " + type);
        }
        String key = support.resolveRequestKey(ACTION_CREATE, requestKey,
                args("name", title, "description", description, "plannedStart", plannedStart,
                        "plannedEnd", plannedEnd, "visibility", vis, "typeId", type));
        String code = "PRJ-" + support.shortCode(tenantId, key);
        if (support.alreadyExecuted(ACTION_CREATE, tenantId, key)) {
            return projectCreatedResult(findByCode(tenantId, code), true);
        }
        PmProject existing = findByCode(tenantId, code);
        if (existing != null) {
            return projectCreatedResult(existing, true);
        }
        Long actor = support.actorId();
        LocalDateTime now = LocalDateTime.now();
        PmProject row = new PmProject();
        row.setId(IdWorker.getId());
        row.setProjectCode(code);
        row.setProjectKey(code);
        row.setName(title);
        row.setStatus("draft");
        row.setManagerId(actor);
        row.setManagerName(userName(tenantId, actor));
        row.setDescription(description);
        row.setProgress(0);
        row.setBudgetTotal(BigDecimal.ZERO);
        row.setPlannedStart(start);
        row.setPlannedEnd(end);
        row.setVersion(0);
        row.setTenantId(tenantId);
        row.setCreateBy(String.valueOf(actor));
        row.setCreateTime(now);
        row.setUpdateBy(String.valueOf(actor));
        row.setUpdateTime(now);
        row.setDelFlag("0");
        projectMapper.insert(row);
        jdbcTemplate.update("UPDATE pm_project SET type_id = ?, visibility = ? WHERE id = ? AND tenant_id = ?",
                type, vis, row.getId(), tenantId);
        jdbcTemplate.update("INSERT INTO pm_member (id, project_id, user_id, user_name, role_code, allocation, "
                        + "joined_at, tenant_id, create_by, create_time, del_flag) "
                        + "VALUES (?, ?, ?, ?, 'owner', 100, ?, ?, ?, ?, '0')",
                IdWorker.getId(), row.getId(), actor, userName(tenantId, actor), now, tenantId,
                String.valueOf(actor), now);
        support.appendEvent("D5ProjectCreated", "D5PmProject", String.valueOf(row.getId()), tenantId, key,
                Map.of("projectId", row.getId(), "code", code, "name", title, "typeId", type));
        return projectCreatedResult(row, false);
    }

    private Map<String, Object> projectCreatedResult(PmProject row, boolean idempotent) {
        if (row == null) {
            throw new ServiceException("[D5_PROJECT_NOT_FOUND] 幂等重放未定位到已创建项目");
        }
        Map<String, Object> out = D5ActionSupport.map();
        out.put("projectId", String.valueOf(row.getId()));
        out.put("code", text(row.getProjectCode()));
        out.put("name", text(row.getName()));
        out.put("created", !idempotent);
        out.put("idempotent", idempotent);
        return out;
    }

    private PmProject findByCode(String tenantId, String code) {
        return projectMapper.selectOne(new LambdaQueryWrapper<PmProject>()
                .eq(PmProject::getTenantId, tenantId).eq(PmProject::getProjectCode, code)
                .eq(PmProject::getDelFlag, "0").last("LIMIT 1"));
    }

    public Map<String, Object> getProjectDetail(Long id) {
        String tenantId = support.requirePermission("pm:project:query");
        PmProject row = requireProject(tenantId, support.requireId(id, "id", "D5_PROJECT_ID_REQUIRED"));
        Map<String, Object> extra = jdbcTemplate.queryForMap(
                "SELECT priority, visibility, health, objectives, scope, sponsor_id, sponsor_name, type_id "
                        + "FROM pm_project WHERE id = ? AND tenant_id = ?", row.getId(), tenantId);
        Map<String, Object> out = D5ActionSupport.map();
        out.put("projectId", String.valueOf(row.getId()));
        out.put("code", text(row.getProjectCode()));
        out.put("key", text(row.getProjectKey()));
        out.put("name", text(row.getName()));
        out.put("status", text(row.getStatus()));
        out.put("priority", text(extra.get("priority")));
        out.put("visibility", text(extra.get("visibility")));
        out.put("health", text(extra.get("health")));
        out.put("description", text(row.getDescription()));
        out.put("objectives", text(extra.get("objectives")));
        out.put("scope", text(extra.get("scope")));
        out.put("plannedStart", dateText(row.getPlannedStart()));
        out.put("plannedEnd", dateText(row.getPlannedEnd()));
        out.put("progress", nvl(row.getProgress()));
        out.put("version", nvl(row.getVersion()));
        out.put("budgetTotal", row.getBudgetTotal() == null ? BigDecimal.ZERO : row.getBudgetTotal());
        out.put("managerName", text(row.getManagerName()));
        out.put("sponsorName", text(extra.get("sponsor_name")));
        out.put("createTime", dateTimeText(row.getCreateTime()));
        return out;
    }

    public Map<String, Object> listProjectFormTemplates(String keyword, Integer limit) {
        String tenantId = support.requirePermission("oa:formTemplate:list");
        int size = clamp(limit, 50, 200);
        String kw = keyword == null || keyword.isBlank() ? null : keyword.trim();
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, name, description, publish_status, status, use_count, create_time "
                        + "FROM fe_form_template WHERE tenant_id = ? AND del_flag = 0 "
                        + "AND (CAST(? AS VARCHAR) IS NULL OR name ILIKE '%' || ? || '%' OR description ILIKE '%' || ? || '%') "
                        + "ORDER BY create_time DESC, id DESC LIMIT ?",
                tenantId, kw, kw, kw, size);
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> item = D5ActionSupport.map();
            item.put("templateId", String.valueOf(r.get("id")));
            item.put("name", text(r.get("name")));
            item.put("description", text(r.get("description")));
            item.put("publishStatus", text(r.get("publish_status")));
            item.put("status", text(r.get("status")));
            item.put("useCount", nvl(r.get("use_count")));
            item.put("createTime", dateTimeText(r.get("create_time")));
            items.add(item);
        }
        return D5ActionSupport.result(items);
    }

    public Map<String, Object> createProjectIssue(Long projectId, String title, String description,
                                                  String issueType, String priority, String targetDate,
                                                  String requestKey) {
        return support.guarded("D5_ISSUE_CREATE_FAILED", () -> docreateProjectIssue(projectId, title, description, issueType, priority, targetDate, requestKey));
    }

    @Transactional(rollbackFor = Exception.class)
    private Map<String, Object> docreateProjectIssue(Long projectId, String title, String description,
                                                  String issueType, String priority, String targetDate,
                                                  String requestKey) {
        String tenantId = support.requirePermission("pm:project:edit");
        Long pid = support.requireId(projectId, "projectId", "D5_PROJECT_ID_REQUIRED");
        String subject = support.requireText(title, "title", "D5_ISSUE_TITLE_REQUIRED");
        LocalDate due = parseDate(support.requireText(targetDate, "targetDate", "D5_ISSUE_TARGET_DATE_REQUIRED"),
                "targetDate");
        String type = issueType == null || issueType.isBlank() ? "general" : issueType.trim();
        if (!ISSUE_TYPES.contains(type)) {
            throw new ServiceException("[D5_ISSUE_TYPE_INVALID] 问题类型非法: " + type);
        }
        String pri = priority == null || priority.isBlank() ? "P2" : priority.trim().toUpperCase();
        if (!PRIORITIES.contains(pri)) {
            throw new ServiceException("[D5_ISSUE_PRIORITY_INVALID] 问题优先级非法: " + pri);
        }
        requireProject(tenantId, pid);
        String key = support.resolveRequestKey(ACTION_ISSUE_CREATE, requestKey,
                args("projectId", pid, "title", subject, "description", description, "issueType", type,
                        "priority", pri, "targetDate", dateText(due)));
        String code = "ISS-" + support.shortCode(tenantId, key);
        if (support.alreadyExecuted(ACTION_ISSUE_CREATE, tenantId, key)) {
            PmIssue exists = findIssueByCode(tenantId, code);
            if (exists != null) {
                return issueCreatedResult(exists, true);
            }
        }
        PmIssue duplicate = findIssueByCode(tenantId, code);
        if (duplicate != null) {
            return issueCreatedResult(duplicate, true);
        }
        Long actor = support.actorId();
        LocalDateTime now = LocalDateTime.now();
        PmIssue row = new PmIssue();
        row.setId(IdWorker.getId());
        row.setProjectId(pid);
        row.setIssueCode(code);
        row.setTitle(subject);
        row.setDescription(description);
        row.setIssueType(type);
        row.setPriority(pri);
        row.setStatus("open");
        row.setVersion(0);
        row.setTenantId(tenantId);
        row.setDelFlag("0");
        issueMapper.insert(row);
        jdbcTemplate.update("UPDATE pm_issue SET reporter_id = ?, reporter_name = ?, owner_id = ?, "
                        + "owner_name = ?, target_date = ?, create_by = ?, create_time = ? WHERE id = ? AND tenant_id = ?",
                actor, userName(tenantId, actor), actor, userName(tenantId, actor), due,
                String.valueOf(actor), now, row.getId(), tenantId);
        jdbcTemplate.update("UPDATE pm_project SET issue_seq = COALESCE(issue_seq, 0) + 1 WHERE id = ? AND tenant_id = ?",
                pid, tenantId);
        support.appendEvent("D5ProjectIssueCreated", "D5PmIssue", String.valueOf(row.getId()), tenantId, key,
                Map.of("projectId", pid, "issueId", row.getId(), "issueCode", code, "title", subject));
        return issueCreatedResult(row, false);
    }

    private Map<String, Object> issueCreatedResult(PmIssue row, boolean idempotent) {
        Map<String, Object> out = D5ActionSupport.map();
        out.put("issueId", String.valueOf(row.getId()));
        out.put("issueCode", text(row.getIssueCode()));
        out.put("created", !idempotent);
        out.put("idempotent", idempotent);
        return out;
    }

    private PmIssue findIssueByCode(String tenantId, String code) {
        return issueMapper.selectOne(new LambdaQueryWrapper<PmIssue>()
                .eq(PmIssue::getTenantId, tenantId).eq(PmIssue::getIssueCode, code)
                .eq(PmIssue::getDelFlag, "0").last("LIMIT 1"));
    }

    public Map<String, Object> listProjectIssues(Long projectId, String keyword, Integer limit) {
        String tenantId = support.requirePermission("pm:project:query");
        Long pid = support.requireId(projectId, "projectId", "D5_PROJECT_ID_REQUIRED");
        requireProject(tenantId, pid);
        int size = clamp(limit, 50, 200);
        String kw = keyword == null || keyword.isBlank() ? null : keyword.trim();
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT i.id, i.issue_code, i.title, i.issue_type, i.priority, i.owner_name, i.status, "
                        + "i.target_date, i.create_time FROM pm_issue i "
                        + "WHERE i.tenant_id = ? AND i.del_flag = '0' AND i.project_id = ? "
                        + "AND (CAST(? AS VARCHAR) IS NULL OR i.title ILIKE '%' || ? || '%' OR i.issue_code ILIKE '%' || ? || '%') "
                        + "ORDER BY i.create_time DESC, i.id DESC LIMIT ?",
                tenantId, pid, kw, kw, kw, size);
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> item = D5ActionSupport.map();
            item.put("issueId", String.valueOf(r.get("id")));
            item.put("issueCode", text(r.get("issue_code")));
            item.put("title", text(r.get("title")));
            item.put("type", text(r.get("issue_type")));
            item.put("priority", text(r.get("priority")));
            item.put("ownerName", text(r.get("owner_name")));
            item.put("status", text(r.get("status")));
            item.put("targetDate", dateText(r.get("target_date")));
            item.put("createTime", dateTimeText(r.get("create_time")));
            items.add(item);
        }
        return D5ActionSupport.result(items);
    }

    public Map<String, Object> listProjects(String keyword, Integer limit) {
        String tenantId = support.requirePermission("pm:project:query");
        int size = clamp(limit, 50, 200);
        String kw = keyword == null || keyword.isBlank() ? null : keyword.trim();
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, project_code, project_key, name, status, progress, planned_start, planned_end, "
                        + "manager_name FROM pm_project WHERE tenant_id = ? AND del_flag = '0' "
                        + "AND (CAST(? AS VARCHAR) IS NULL OR name ILIKE '%' || ? || '%' OR project_code ILIKE '%' || ? || '%') "
                        + "ORDER BY create_time DESC, id DESC LIMIT ?",
                tenantId, kw, kw, kw, size);
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> item = D5ActionSupport.map();
            item.put("projectId", String.valueOf(r.get("id")));
            item.put("projectCode", text(r.get("project_code")));
            item.put("projectKey", text(r.get("project_key")));
            item.put("name", text(r.get("name")));
            item.put("status", text(r.get("status")));
            item.put("progress", nvl(r.get("progress")));
            item.put("plannedStart", dateText(r.get("planned_start")));
            item.put("plannedEnd", dateText(r.get("planned_end")));
            item.put("managerName", text(r.get("manager_name")));
            items.add(item);
        }
        return D5ActionSupport.result(items);
    }

    public Map<String, Object> addProjectMember(Long projectId, Long userId, String roleCode, String requestKey) {
        return support.guarded("D5_MEMBER_ADD_FAILED", () -> doaddProjectMember(projectId, userId, roleCode, requestKey));
    }

    @Transactional(rollbackFor = Exception.class)
    private Map<String, Object> doaddProjectMember(Long projectId, Long userId, String roleCode, String requestKey) {
        String tenantId = support.requirePermission("pm:project:edit");
        Long pid = support.requireId(projectId, "projectId", "D5_PROJECT_ID_REQUIRED");
        Long uid = support.requireId(userId, "userId", "D5_USER_ID_REQUIRED");
        String role = roleCode == null || roleCode.isBlank() ? "member" : roleCode.trim().toLowerCase();
        if (!MEMBER_ROLES.contains(role)) {
            throw new ServiceException("[D5_MEMBER_ROLE_INVALID] 项目成员角色非法: " + role);
        }
        requireProject(tenantId, pid);
        String key = support.resolveRequestKey(ACTION_MEMBER_ADD, requestKey,
                args("projectId", pid, "userId", uid, "roleCode", role));
        if (support.alreadyExecuted(ACTION_MEMBER_ADD, tenantId, key)) {
            return memberResult(pid, uid, true);
        }
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(1) FROM pm_member WHERE tenant_id = ? AND project_id = ? AND user_id = ? AND del_flag = '0'",
                Integer.class, tenantId, pid, uid);
        if (count != null && count > 0) {
            return memberResult(pid, uid, false);
        }
        LocalDateTime now = LocalDateTime.now();
        String name = userName(tenantId, uid);
        jdbcTemplate.update("INSERT INTO pm_member (id, project_id, user_id, user_name, role_code, allocation, "
                        + "joined_at, tenant_id, create_by, create_time, del_flag) "
                        + "VALUES (?, ?, ?, ?, ?, 0, ?, ?, ?, ?, '0')",
                IdWorker.getId(), pid, uid, name, role, now, tenantId, String.valueOf(support.actorId()), now);
        support.appendEvent("D5ProjectMemberAdded", "D5PmProjectMember", pid + ":" + uid, tenantId, key,
                Map.of("projectId", pid, "userId", uid, "roleCode", role));
        return memberResult(pid, uid, false);
    }

    private Map<String, Object> memberResult(Long projectId, Long userId, boolean idempotent) {
        Map<String, Object> out = D5ActionSupport.map();
        out.put("projectId", String.valueOf(projectId));
        out.put("userId", String.valueOf(userId));
        out.put("added", !idempotent);
        out.put("idempotent", idempotent);
        return out;
    }

    public Map<String, Object> listProjectMembers(Long id) {
        String tenantId = support.requirePermission("pm:project:query");
        Long pid = support.requireId(id, "id", "D5_PROJECT_ID_REQUIRED");
        requireProject(tenantId, pid);
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT user_id, user_name, role_code, allocation, joined_at FROM pm_member "
                        + "WHERE tenant_id = ? AND project_id = ? AND del_flag = '0' ORDER BY joined_at, id",
                tenantId, pid);
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> item = D5ActionSupport.map();
            item.put("userId", String.valueOf(r.get("user_id")));
            item.put("userName", text(r.get("user_name")));
            item.put("roleCode", text(r.get("role_code")));
            item.put("allocation", nvl(r.get("allocation")));
            item.put("joinedAt", dateTimeText(r.get("joined_at")));
            items.add(item);
        }
        return D5ActionSupport.result(items);
    }

    public Map<String, Object> listProjectMilestones(Long id) {
        String tenantId = support.requirePermission("pm:project:query");
        Long pid = support.requireId(id, "id", "D5_PROJECT_ID_REQUIRED");
        requireProject(tenantId, pid);
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, name, planned_date, actual_date, owner_name, deliverable, acceptance_status, description "
                        + "FROM pm_milestone WHERE tenant_id = ? AND project_id = ? AND del_flag = '0' "
                        + "ORDER BY planned_date, id",
                tenantId, pid);
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> item = D5ActionSupport.map();
            item.put("milestoneId", String.valueOf(r.get("id")));
            item.put("name", text(r.get("name")));
            item.put("plannedDate", dateText(r.get("planned_date")));
            item.put("actualDate", dateText(r.get("actual_date")));
            item.put("ownerName", text(r.get("owner_name")));
            item.put("deliverable", text(r.get("deliverable")));
            item.put("acceptanceStatus", text(r.get("acceptance_status")));
            item.put("description", text(r.get("description")));
            items.add(item);
        }
        return D5ActionSupport.result(items);
    }

    public Map<String, Object> listProjectRisks(Long id) {
        String tenantId = support.requirePermission("pm:project:query");
        Long pid = support.requireId(id, "id", "D5_PROJECT_ID_REQUIRED");
        requireProject(tenantId, pid);
        List<PmRisk> rows = riskMapper.selectList(new LambdaQueryWrapper<PmRisk>()
                .eq(PmRisk::getTenantId, tenantId).eq(PmRisk::getProjectId, pid)
                .eq(PmRisk::getDelFlag, "0").orderByAsc(PmRisk::getRiskCode));
        List<Map<String, Object>> items = new ArrayList<>();
        for (PmRisk r : rows) {
            Map<String, Object> item = D5ActionSupport.map();
            item.put("riskId", String.valueOf(r.getId()));
            item.put("riskCode", text(r.getRiskCode()));
            item.put("description", text(r.getDescription()));
            item.put("category", text(r.getCategory()));
            item.put("probability", nvl(r.getProbability()));
            item.put("impact", nvl(r.getImpact()));
            item.put("score", nvl(r.getScore()));
            item.put("level", text(r.getLevel()));
            item.put("strategy", text(r.getStrategy()));
            item.put("ownerName", text(r.getOwnerName()));
            item.put("status", text(r.getStatus()));
            items.add(item);
        }
        return D5ActionSupport.result(items);
    }

    public Map<String, Object> listProjectStages(Long id) {
        String tenantId = support.requirePermission("pm:project:query");
        Long pid = support.requireId(id, "id", "D5_PROJECT_ID_REQUIRED");
        requireProject(tenantId, pid);
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, name, sort_no, planned_start, planned_end, actual_start, actual_end, status "
                        + "FROM pm_stage WHERE tenant_id = ? AND project_id = ? AND del_flag = '0' ORDER BY sort_no, id",
                tenantId, pid);
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> item = D5ActionSupport.map();
            item.put("stageId", String.valueOf(r.get("id")));
            item.put("name", text(r.get("name")));
            item.put("sortNo", nvl(r.get("sort_no")));
            item.put("plannedStart", dateText(r.get("planned_start")));
            item.put("plannedEnd", dateText(r.get("planned_end")));
            item.put("actualStart", dateText(r.get("actual_start")));
            item.put("actualEnd", dateText(r.get("actual_end")));
            item.put("status", text(r.get("status")));
            items.add(item);
        }
        return D5ActionSupport.result(items);
    }

    public Map<String, Object> updateProject(Long id, String name, String description, Integer version,
                                             String requestKey) {
        return support.guarded("D5_PROJECT_UPDATE_FAILED", () -> doupdateProject(id, name, description, version, requestKey));
    }

    @Transactional(rollbackFor = Exception.class)
    private Map<String, Object> doupdateProject(Long id, String name, String description, Integer version,
                                             String requestKey) {
        String tenantId = support.requirePermission("pm:project:edit");
        Long pid = support.requireId(id, "id", "D5_PROJECT_ID_REQUIRED");
        Integer ver = support.requireValue(version, "version", "D5_PROJECT_VERSION_REQUIRED");
        if (ver < 0) {
            throw new ServiceException("[D5_PROJECT_VERSION_INVALID] version 不能为负数");
        }
        if ((name == null || name.isBlank()) && (description == null || description.isBlank())) {
            throw new ServiceException("[D5_PROJECT_UPDATE_EMPTY] 至少需要更新 name 或 description");
        }
        String key = support.resolveRequestKey(ACTION_UPDATE, requestKey,
                args("id", pid, "name", name, "description", description, "version", ver));
        PmProject row = requireProject(tenantId, pid);
        if (support.alreadyExecuted(ACTION_UPDATE, tenantId, key)) {
            return updateResult(pid, true);
        }
        if (!ver.equals(row.getVersion())) {
            throw new ServiceException("[D5_PROJECT_VERSION_CONFLICT] 乐观锁版本不一致: 期望 "
                    + ver + "，当前 " + row.getVersion());
        }
        String newName = name == null || name.isBlank() ? row.getName() : name.trim();
        String newDesc = description == null || description.isBlank() ? row.getDescription() : description.trim();
        LocalDateTime now = LocalDateTime.now();
        int updated = projectMapper.update(null, new LambdaUpdateWrapper<PmProject>()
                .eq(PmProject::getId, pid).eq(PmProject::getTenantId, tenantId)
                .eq(PmProject::getDelFlag, "0").eq(PmProject::getVersion, ver)
                .set(PmProject::getName, newName)
                .set(PmProject::getDescription, newDesc)
                .set(PmProject::getVersion, ver + 1)
                .set(PmProject::getUpdateBy, String.valueOf(support.actorId()))
                .set(PmProject::getUpdateTime, now));
        if (updated <= 0) {
            throw new ServiceException("[D5_PROJECT_VERSION_CONFLICT] 乐观锁更新失败，请刷新版本号重试");
        }
        support.appendEvent("D5ProjectUpdated", "D5PmProject", String.valueOf(pid), tenantId, key,
                Map.of("projectId", pid, "fromVersion", ver, "toVersion", ver + 1, "name", newName));
        return updateResult(pid, false);
    }

    private Map<String, Object> updateResult(Long projectId, boolean idempotent) {
        Map<String, Object> out = D5ActionSupport.map();
        out.put("projectId", String.valueOf(projectId));
        out.put("updated", !idempotent);
        out.put("idempotent", idempotent);
        return out;
    }

    private PmProject requireProject(String tenantId, Long id) {
        PmProject row = projectMapper.selectById(id);
        if (row == null || !tenantId.equals(row.getTenantId()) || !"0".equals(row.getDelFlag())) {
            throw new ServiceException("[D5_PROJECT_NOT_FOUND] 项目不存在或跨租户: " + id);
        }
        return row;
    }

    private String userName(String tenantId, Long userId) {
        if (userId == null || userId <= 0) {
            return "";
        }
        try {
            return text(jdbcTemplate.queryForObject(
                    "SELECT nick_name FROM sys_user WHERE user_id = ? AND tenant_id = ?",
                    String.class, userId, tenantId));
        } catch (Exception e) {
            return "";
        }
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

    private static int nvl(Integer v) {
        return v == null ? 0 : v;
    }

    private static int nvl(Object v) {
        return v instanceof Number n ? n.intValue() : 0;
    }
}
