package org.flowengine.workflow.application.portal.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.annotation.CQRSQueryService;
import org.flowengine.workflow.application.portal.dto.SearchHistoryDTO;
import org.flowengine.workflow.application.portal.dto.SearchFavoriteDTO;
import org.flowengine.workflow.application.portal.dto.SearchResultDTO;
import org.flowengine.workflow.domain.model.portal.SearchFavorite;
import org.flowengine.workflow.domain.model.portal.SearchHistory;
import org.flowengine.workflow.domain.repository.SearchFavoriteRepository;
import org.flowengine.workflow.domain.repository.SearchHistoryRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 全局搜索应用服务 —— 基于 PostgreSQL LIKE 查询实现全系统数据搜索
 *
 * 开发时间：2026-09-05
 * 作者：chenweihua
 * 说明：此服务属于 portal 域的跨域搜索服务，使用 CQRS 模式，
 *       标记 @CQRSQueryService 注解以在架构测试中获得豁免
 */
@Service
@RequiredArgsConstructor
@CQRSQueryService(reason = "跨域搜索服务，涉及多个表的 LIKE 查询，不适合简单的Repository端口抽象")
public class GlobalSearchApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(GlobalSearchApplicationService.class);

    private final SearchHistoryRepository historyRepository;
    private final SearchFavoriteRepository favoriteRepository;
    private final JdbcTemplate jdbcTemplate;

    private static final int DEFAULT_HISTORY_LIMIT = 50;
    private static final int MAX_HISTORY_KEEP = 200;
    private static final int DEFAULT_RESULT_LIMIT = 20;
    private static final int MAX_PAGE_SIZE = 100;
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // 20261107-本人参与才可见：仅搜索到「本人新建/参与/写作」的数据，纠正在租户内互看他人合同/日程等隐私泄露。
    // 规则：当前用户是 新建人(create_by/user_id/creator_id) 或 参与人(负责人/指派人/成员关系表/冗余成员列表/被共享人) 或 写作人(作者列) 时才出现在结果。
    // 访问权限仍由原数据的权限体系控制（可搜索 ≠ 可访问）。
    // 各表参与判定表达式，? 全会被填入当前登录用户ID（文本比较）；EXISTS 子查询均按 tenant_id 与父表对齐，防止跨租户串数据。
    private static final String P_CREATOR_BY = "create_by::text = ?";
    private static final String P_USER_ID = "user_id::text = ?";
    private static final String P_CREATOR_ID = "creator_id::text = ?";
    private static final String P_ARTICLE = "(user_id::text = ? OR create_by::text = ?)";
    private static final String P_OA_TASK = "(create_by::text = ? OR EXISTS(SELECT 1 FROM fe_oa_task_member m WHERE m.task_id::text = fe_oa_task.id::text AND m.tenant_id::text = fe_oa_task.tenant_id::text AND m.user_id::text = ? AND m.del_flag::text = '0') OR EXISTS(SELECT 1 FROM fe_oa_task_collaborator mc WHERE mc.task_id::text = fe_oa_task.id::text AND mc.tenant_id::text = fe_oa_task.tenant_id::text AND mc.user_id::text = ? AND mc.del_flag::text = '0'))";
    private static final String P_COLLAB = "(creator_id::text = ? OR owner_id::text = ? OR (','||participant_ids||',')::text LIKE '%,'||?||',%' OR EXISTS(SELECT 1 FROM collab_task_member cm WHERE cm.task_id::text = collab_task.id::text AND cm.tenant_id::text = collab_task.tenant_id::text AND cm.user_id::text = ? AND cm.del_flag::text = '0'))";
    private static final String P_CRM_TASK = "(creator_id::text = ? OR owner_id::text = ?)";
    private static final String P_CONTRACT_TASK = "(assignee_id::text = ? OR create_by::text = ?)";
    private static final String P_OA_MEETING = "(create_by::text = ? OR EXISTS(SELECT 1 FROM fe_oa_meeting_participant mp WHERE mp.meeting_id::text = fe_oa_meeting.id::text AND mp.tenant_id::text = fe_oa_meeting.tenant_id::text AND mp.user_id::text = ? AND mp.del_flag::text = '0'))";
    private static final String P_MEETING_MINUTES = "(host_user_id::text = ? OR create_by::text = ? OR (','||participants||',')::text LIKE '%,'||?||',%')";
    private static final String P_STUDIO = "(create_by::text = ? OR EXISTS(SELECT 1 FROM studio_member sm WHERE sm.project_id::text = studio_project.id::text AND sm.tenant_id::text = studio_project.tenant_id::text AND sm.user_id::text = ? AND sm.del_flag::text = '0'))";
    private static final String P_DESIGN = "(user_id::text = ? OR create_by::text = ? OR users::text LIKE '%\"id\":\"'||?||'\"%')";
    private static final String P_OA_PROJECT = "(create_by::text = ? OR EXISTS(SELECT 1 FROM fe_oa_project_member pm WHERE pm.project_id::text = fe_oa_project.id::text AND pm.tenant_id::text = fe_oa_project.tenant_id::text AND pm.user_id::text = ? AND pm.del_flag::text = '0'))";
    private static final String P_FILE = "(create_by::text = ? OR EXISTS(SELECT 1 FROM fe_file_manager_share s JOIN fe_file_manager_share_user su ON su.share_id::text = s.id::text WHERE s.file_id::text = fe_file_manager.id::text AND s.tenant_id::text = fe_file_manager.tenant_id::text AND s.del_flag::text = '0' AND su.user_id::text = ? AND su.tenant_id::text = fe_file_manager.tenant_id::text) OR EXISTS(SELECT 1 FROM fe_file_manager_auth a WHERE a.file_id::text = fe_file_manager.id::text AND a.tenant_id::text = fe_file_manager.tenant_id::text AND a.auth_obj_id::text = ?))";
    private static final String P_OSS = "create_by::text = ?";
    private static final String P_NOTE = "(user_id::text = ? OR create_by::text = ? OR EXISTS(SELECT 1 FROM fe_note_share ns WHERE ns.note_id::text = fe_note.id::text AND ns.tenant_id::text = fe_note.tenant_id::text AND ns.note_share_people::text = ?) OR EXISTS(SELECT 1 FROM fe_note_auth na WHERE na.note_id::text = fe_note.id::text AND na.tenant_id::text = fe_note.tenant_id::text AND na.auth_user_id::text = ?))";
    private static final String P_CONTRACT_CHANGE = "create_by::text = ?";
    private static final String P_OA_CONTRACT = "(create_by::text = ? OR (','||members||',')::text LIKE '%,'||?||',%' OR (','||responsible_persons||',')::text LIKE '%,'||?||',%' OR EXISTS(SELECT 1 FROM sys_contract_member scm WHERE scm.contract_id::text = fe_oa_contract.id::text AND scm.tenant_id::text = fe_oa_contract.tenant_id::text AND scm.user_id::text = ? AND scm.del_flag::text = '0'))";
    private static final String P_OKR_OBJ = "(owner_id::text = ? OR create_by::text = ? OR EXISTS(SELECT 1 FROM fe_okr_objective_collaborator oc WHERE oc.objective_id::text = fe_okr_objective.id::text AND oc.tenant_id::text = fe_okr_objective.tenant_id::text AND oc.user_id::text = ? AND oc.del_flag::text = '0'))";
    private static final String P_OKR_KR = "(owner_id::text = ? OR create_by::text = ?)";
    private static final String P_OKR_CYCLE = "create_by::text = ?";
    private static final String P_OKR_CHECKIN = "(owner_id::text = ? OR create_by::text = ?)";
    private static final String P_CRM_TARGET = "(owner_id::text = ? OR create_by::text = ?)";
    private static final String P_CAL_EVENT = "(user_id::text = ? OR create_by::text = ? OR EXISTS(SELECT 1 FROM fe_oa_calendar_collaborator cc WHERE cc.event_id::text = fe_oa_calendar_event.id::text AND cc.tenant_id::text = fe_oa_calendar_event.tenant_id::text AND cc.user_id::text = ? AND cc.del_flag::text = '0'))";
    private static final String P_CRM_SCHEDULE = "(creator_id::text = ? OR owner_id::text = ? OR create_by::text = ?)";
    private static final String P_IM_CAL = "(user_id::text = ? OR create_by::text = ?)";
    /** 当前登录用户ID，按请求线程隔离，避免单例并发串数据 */
    private static final ThreadLocal<String> CURRENT_USER = new ThreadLocal<>();

    public SearchResultDTO globalSearch(String keyword, String searchType, String userId, int pageNum, int pageSize) {
        log.info("全局搜索: keyword={}, searchType={}, userId={}, pageNum={}, pageSize={}", keyword, searchType, userId, pageNum, pageSize);
        long startTime = System.currentTimeMillis();

        // 参与人可见：直接以登录用户ID判定（新建人/参与人/写作人），设置到线程局部供各分类查询使用
        CURRENT_USER.set(userId);
        try {
            int limit = (pageSize > 0 && pageSize <= MAX_PAGE_SIZE) ? pageSize : DEFAULT_RESULT_LIMIT;
            int offset = Math.max(0, pageNum - 1) * limit;
            SearchResultDTO result = buildSearchResult(keyword, searchType, limit, offset);

            if (keyword != null && !keyword.isBlank() && userId != null) {
                recordSearchHistory(keyword, searchType, userId, (int) result.getTotalCount());
            }

            long costTime = System.currentTimeMillis() - startTime;
            return SearchResultDTO.builder()
                .keyword(keyword)
                .searchType(searchType)
                .totalCount(result.getTotalCount())
                .categoryTotals(result.getCategoryTotals())
                .workflows(result.getWorkflows())
                .documents(result.getDocuments())
                .tasks(result.getTasks())
                .meetings(result.getMeetings())
                .projects(result.getProjects())
                .files(result.getFiles())
                .users(result.getUsers())
                .forms(result.getForms())
                .notes(result.getNotes())
                .contracts(result.getContracts())
                .notices(result.getNotices())
                .communities(result.getCommunities())
                .objectives(result.getObjectives())
                .schedules(result.getSchedules())
                .others(result.getOthers())
                .costTime(costTime)
                .build();
        } finally {
            CURRENT_USER.remove();
        }
    }

    /** 参与人可见直接用登录用户ID（CURRENT_USER）判定，无需回查部门 */

    public List<SearchHistoryDTO> getSearchHistory(String userId, int limit) {
        log.info("获取搜索历史: userId={}, limit={}", userId, limit);
        int fetchLimit = (limit > 0 && limit <= DEFAULT_HISTORY_LIMIT) ? limit : DEFAULT_HISTORY_LIMIT;
        return historyRepository.findDistinctByUserId(userId, fetchLimit).stream()
            .map(this::toHistoryDTO)
            .collect(Collectors.toList());
    }

    public List<SearchFavoriteDTO> getSearchFavorites(String userId) {
        log.info("获取搜索收藏: userId={}", userId);
        return favoriteRepository.findByUserId(userId).stream()
            .map(this::toFavoriteDTO)
            .collect(Collectors.toList());
    }

    @Transactional(rollbackFor = Exception.class)
    public Long favoriteKeyword(String userId, String keyword, String name, String searchType, String remark) {
        log.info("收藏关键词: userId={}, keyword={}, name={}", userId, keyword, name);
        if (favoriteRepository.countByUserIdAndKeyword(userId, keyword) > 0) {
            throw new IllegalArgumentException("该关键词已在收藏列表中");
        }
        SearchFavorite favorite = new SearchFavorite();
        favorite.setUserId(userId);
        favorite.setKeyword(keyword);
        favorite.setName(name != null && !name.isBlank() ? name : keyword);
        favorite.setSearchType(searchType != null ? searchType : "all");
        favorite.setRemark(remark);
        favorite.setSortOrder(0);
        favorite.setCreateTime(LocalDateTime.now());
        favorite.setUpdateTime(LocalDateTime.now());
        return favoriteRepository.insert(favorite).getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void unfavoriteKeyword(Long id, String userId) {
        log.info("取消收藏: id={}, userId={}", id, userId);
        int deleted = favoriteRepository.deleteByIdAndUserId(id, userId);
        if (deleted == 0) {
            throw new IllegalArgumentException("收藏记录不存在或无权操作");
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteSearchHistory(String userId, String keyword) {
        log.info("删除搜索历史: userId={}, keyword={}", userId, keyword);
        historyRepository.deleteByUserIdAndKeyword(userId, keyword);
    }

    @Transactional(rollbackFor = Exception.class)
    public void clearSearchHistory(String userId) {
        log.info("清空搜索历史: userId={}", userId);
        historyRepository.deleteAllByUserId(userId);
    }

    @Transactional(rollbackFor = Exception.class)
    public void clearSearchFavorites(String userId) {
        log.info("清空搜索收藏: userId={}", userId);
        favoriteRepository.deleteAllByUserId(userId);
    }

    // ==================== 搜索构建 ====================

    private SearchResultDTO buildSearchResult(String keyword, String searchType, int limit, int offset) {
        if (keyword == null || keyword.isBlank()) {
            return emptyResult("", normalizeSearchType(searchType));
        }

        String kw = keyword.trim();
        String type = normalizeSearchType(searchType);
        String like = "%" + kw + "%";

        Map<String, Long> categoryTotals = new HashMap<>(16);

        List<SearchResultDTO.WorkflowSearchItem> workflowsFull = searchWorkflows(type, like);
        List<SearchResultDTO.DocumentSearchItem> documentsFull = searchDocuments(type, like);
        List<SearchResultDTO.TaskSearchItem> tasksFull = searchTasks(type, like);
        List<SearchResultDTO.MeetingSearchItem> meetingsFull = searchMeetings(type, like);
        List<SearchResultDTO.ProjectSearchItem> projectsFull = searchProjects(type, like);
        List<SearchResultDTO.FileSearchItem> filesFull = searchFiles(type, like);
        List<SearchResultDTO.UserSearchItem> usersFull = searchUsers(type, like);
        List<SearchResultDTO.FormSearchItem> formsFull = searchForms(type, like);
        List<SearchResultDTO.NoteSearchItem> notesFull = searchNotes(type, like);
        List<SearchResultDTO.ContractSearchItem> contractsFull = searchContracts(type, like);
        List<SearchResultDTO.NoticeSearchItem> noticesFull = searchNotices(type, like);
        List<SearchResultDTO.CommunitySearchItem> communitiesFull = searchCommunities(type, like);
        List<SearchResultDTO.ObjectiveSearchItem> objectivesFull = searchObjectives(type, like);
        List<SearchResultDTO.ScheduleSearchItem> schedulesFull = searchSchedules(type, like);

        // 真实命中总数：每个分组先取全量计算总数，再按 limit/offset 切片返回当前页
        categoryTotals.put("workflows", (long) workflowsFull.size());
        categoryTotals.put("documents", (long) documentsFull.size());
        categoryTotals.put("tasks", (long) tasksFull.size());
        categoryTotals.put("meetings", (long) meetingsFull.size());
        categoryTotals.put("projects", (long) projectsFull.size());
        categoryTotals.put("files", (long) filesFull.size());
        categoryTotals.put("users", (long) usersFull.size());
        categoryTotals.put("forms", (long) formsFull.size());
        categoryTotals.put("notes", (long) notesFull.size());
        categoryTotals.put("contracts", (long) contractsFull.size());
        categoryTotals.put("notices", (long) noticesFull.size());
        categoryTotals.put("communities", (long) communitiesFull.size());
        categoryTotals.put("objectives", (long) objectivesFull.size());
        categoryTotals.put("schedules", (long) schedulesFull.size());

        long totalCount = categoryTotals.values().stream().mapToLong(Long::longValue).sum();

        return SearchResultDTO.builder()
            .keyword(kw)
            .searchType(type)
            .totalCount(totalCount)
            .categoryTotals(categoryTotals)
            .workflows(pageOf(workflowsFull, limit, offset))
            .documents(pageOf(documentsFull, limit, offset))
            .tasks(pageOf(tasksFull, limit, offset))
            .meetings(pageOf(meetingsFull, limit, offset))
            .projects(pageOf(projectsFull, limit, offset))
            .files(pageOf(filesFull, limit, offset))
            .users(pageOf(usersFull, limit, offset))
            .forms(pageOf(formsFull, limit, offset))
            .notes(pageOf(notesFull, limit, offset))
            .contracts(pageOf(contractsFull, limit, offset))
            .notices(pageOf(noticesFull, limit, offset))
            .communities(pageOf(communitiesFull, limit, offset))
            .objectives(pageOf(objectivesFull, limit, offset))
            .schedules(pageOf(schedulesFull, limit, offset))
            .others(Collections.emptyList())
            .costTime(0L)
            .build();
    }

    /** 取第 offset 起的 limit 条，越界时安全收敛到可用范围（避免 subList 越界） */
    private <T> List<T> pageOf(List<T> src, int limit, int offset) {
        if (src.isEmpty()) {
            return Collections.emptyList();
        }
        int from = Math.min(offset, src.size());
        int to = Math.min(offset + limit, src.size());
        return new ArrayList<>(src.subList(from, to));
    }

    private SearchResultDTO emptyResult(String keyword, String searchType) {
        return SearchResultDTO.builder()
            .keyword(keyword)
            .searchType(searchType)
            .totalCount(0)
            .categoryTotals(Collections.emptyMap())
            .workflows(Collections.emptyList())
            .documents(Collections.emptyList())
            .tasks(Collections.emptyList())
            .meetings(Collections.emptyList())
            .projects(Collections.emptyList())
            .files(Collections.emptyList())
            .users(Collections.emptyList())
            .forms(Collections.emptyList())
            .notes(Collections.emptyList())
            .contracts(Collections.emptyList())
            .notices(Collections.emptyList())
            .communities(Collections.emptyList())
            .objectives(Collections.emptyList())
            .schedules(Collections.emptyList())
            .others(Collections.emptyList())
            .costTime(0L)
            .build();
    }

    // ==================== 流程定义与实例 ====================

    /** 定义与实例来自两套流程表，统一走 ILIKE 以免 MyBatis-Plus 的 LIKE 在 PG 下大小写敏感 */
    private List<SearchResultDTO.WorkflowSearchItem> searchWorkflows(String searchType, String like) {
        if (!"all".equals(searchType) && !"workflow".equals(searchType)) {
            return Collections.emptyList();
        }
        return interleave(Arrays.asList(
            queryWfProcDefs(like),
            queryWfInstances(like),
            queryFlowableProcDefs(like),
            queryFlowableInstances(like)
        ));
    }

    private List<SearchResultDTO.WorkflowSearchItem> queryWfProcDefs(String like) {
        String sql = "SELECT id, proc_id, name, \"key\", cateid, status, create_time " +
            "FROM fe_wf_proc_info WHERE del_flag = 0 AND " +
            "(name ILIKE ? OR \"key\" ILIKE ? OR proc_id ILIKE ? OR description ILIKE ?) " +
            "ORDER BY create_time DESC";
        try {
            return tenantQuery(sql, (rs, rowNum) -> new SearchResultDTO.WorkflowSearchItem(
                safeText(rs.getString("proc_id")),
                safeText(rs.getString("name")),
                safeText(rs.getString("key")),
                "流程定义",
                mapProcStatus(rs.getInt("status")),
                formatTimestamp(rs.getTimestamp("create_time")),
                formatTimestamp(rs.getTimestamp("create_time")),
                "wf_def",
                String.valueOf(rs.getLong("id"))
            ), like, like, like, like);
        } catch (Exception e) {
            log.warn("搜索fe_wf_proc_info失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    private List<SearchResultDTO.WorkflowSearchItem> queryWfInstances(String like) {
        String sql = "SELECT id, inst_id, proc_id, proc_key, name, sn, status, start_time, update_time " +
            "FROM fe_wf_inst_info WHERE del_flag = 0 AND delete_status = 0 AND " +
            "(name ILIKE ? OR sn ILIKE ? OR proc_key ILIKE ?) " +
            "ORDER BY start_time DESC";
        try {
            return tenantQuery(sql, (rs, rowNum) -> new SearchResultDTO.WorkflowSearchItem(
                safeText(rs.getString("proc_id")),
                safeText(rs.getString("name")),
                safeText(rs.getString("proc_key")),
                "流程实例",
                mapInstStatus(rs.getInt("status")),
                formatTimestamp(rs.getTimestamp("start_time")),
                formatTimestamp(rs.getTimestamp("update_time")),
                "wf_inst",
                safeText(rs.getString("inst_id"))
            ), like, like, like);
        } catch (Exception e) {
            log.warn("搜索fe_wf_inst_info失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    private List<SearchResultDTO.WorkflowSearchItem> queryFlowableProcDefs(String like) {
        String sql = "SELECT id_, name_, key_, description_ " +
            "FROM act_re_procdef WHERE " +
            "(name_ ILIKE ? OR key_ ILIKE ? OR description_ ILIKE ?) " +
            "ORDER BY id_";
        try {
            return tenantQuery(sql, (rs, rowNum) -> new SearchResultDTO.WorkflowSearchItem(
                safeText(rs.getString("id_")),
                safeText(rs.getString("name_")),
                safeText(rs.getString("key_")),
                "Flowable 定义",
                "DEPLOYED",
                "",
                "",
                "flowable_def",
                safeText(rs.getString("id_"))
            ), like, like, like);
        } catch (Exception e) {
            log.warn("搜索act_re_procdef失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    private List<SearchResultDTO.WorkflowSearchItem> queryFlowableInstances(String like) {
        String sql = "SELECT proc_inst_id_, name_, business_key_, start_time_, end_time_, state_ " +
            "FROM act_hi_procinst WHERE " +
            "(name_ ILIKE ? OR proc_inst_id_ ILIKE ? OR business_key_ ILIKE ?) " +
            "ORDER BY start_time_ DESC";
        try {
            return tenantQuery(sql, (rs, rowNum) -> new SearchResultDTO.WorkflowSearchItem(
                safeText(rs.getString("proc_inst_id_")),
                safeText(rs.getString("name_")),
                safeText(rs.getString("business_key_")),
                "Flowable 实例",
                safeText(rs.getString("state_")),
                formatTimestamp(rs.getTimestamp("start_time_")),
                formatTimestamp(rs.getTimestamp("end_time_")),
                "flowable_inst",
                safeText(rs.getString("proc_inst_id_"))
            ), like, like, like);
        } catch (Exception e) {
            log.warn("搜索act_hi_procinst失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    // ==================== 文档搜索 ====================

    private List<SearchResultDTO.DocumentSearchItem> searchDocuments(String searchType, String like) {
        if (!"all".equals(searchType) && !"document".equals(searchType)) {
            return Collections.emptyList();
        }
        return interleave(Arrays.asList(queryCmsArticles(like), queryInfoArticles(like)));
    }

    private List<SearchResultDTO.DocumentSearchItem> queryCmsArticles(String like) {
        String sql = "SELECT id, article_title, article_description, article_type, create_by, create_time, view_count " +
            "FROM fe_cms_article WHERE del_flag = '0' AND " +
            "(article_title ILIKE ? OR article_keyword ILIKE ? OR article_description ILIKE ?) " +
            "ORDER BY create_time DESC";
        try {
            return participateQuery(P_CREATOR_BY, sql,  (rs, rowNum) -> new SearchResultDTO.DocumentSearchItem(
                rs.getLong("id"),
                safeText(rs.getString("article_title")),
                safeText(rs.getString("article_description")),
                safeText(rs.getString("article_type")),
                safeText(rs.getString("create_by")),
                formatTimestamp(rs.getTimestamp("create_time")),
                rs.getInt("view_count"),
                "cms"
            ), like, like, like);
        } catch (Exception e) {
            log.warn("搜索fe_cms_article失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    private List<SearchResultDTO.DocumentSearchItem> queryInfoArticles(String like) {
        // 门户口径：仅审核通过或无需审核的文章可对外检索，避免待审/驳回稿被搜出
        String sql = "SELECT id, article_title, article_content, create_by, create_time, read_count " +
            "FROM info_article WHERE del_flag = '0' AND (audit_status = '1' OR need_audit = '0') AND " +
            "(article_title ILIKE ? OR article_content ILIKE ? OR keywords ILIKE ?) " +
            "ORDER BY create_time DESC";
        try {
            return participateQuery(P_ARTICLE, sql,  (rs, rowNum) -> new SearchResultDTO.DocumentSearchItem(
                rs.getLong("id"),
                safeText(rs.getString("article_title")),
                truncate(safeText(rs.getString("article_content")), 200),
                "info",
                safeText(rs.getString("create_by")),
                formatTimestamp(rs.getTimestamp("create_time")),
                rs.getInt("read_count"),
                "info"
            ), like, like, like);
        } catch (Exception e) {
            log.warn("搜索info_article失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    // ==================== 任务搜索 ====================

    private List<SearchResultDTO.TaskSearchItem> searchTasks(String searchType, String like) {
        if (!"all".equals(searchType) && !"task".equals(searchType)) {
            return Collections.emptyList();
        }
        return interleave(Arrays.asList(
            queryOaTasks(like),
            queryCollabTasks(like),
            queryCrmTasks(like),
            queryContractTasks(like)
        ));
    }

    private List<SearchResultDTO.TaskSearchItem> queryOaTasks(String like) {
        String sql = "SELECT id, task_no, title, description, task_type, status, priority, create_by, create_time " +
            "FROM fe_oa_task WHERE del_flag = '0' AND " +
            "(task_no ILIKE ? OR title ILIKE ? OR description ILIKE ?) " +
            "ORDER BY create_time DESC";
        try {
            return participateQuery(P_OA_TASK, sql,  (rs, rowNum) -> new SearchResultDTO.TaskSearchItem(
                rs.getLong("id"),
                safeText(rs.getString("task_no")),
                safeText(rs.getString("title")),
                truncate(safeText(rs.getString("description")), 200),
                safeText(rs.getString("task_type")),
                safeText(rs.getString("status")),
                safeText(rs.getString("priority")),
                safeText(rs.getString("create_by")),
                formatTimestamp(rs.getTimestamp("create_time")),
                "oa"
            ), like, like, like);
        } catch (Exception e) {
            log.warn("搜索fe_oa_task失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    private List<SearchResultDTO.TaskSearchItem> queryCollabTasks(String like) {
        String sql = "SELECT id, task_no, title, description, type, status, priority, create_by, create_time " +
            "FROM collab_task WHERE del_flag = 0 AND " +
            "(task_no ILIKE ? OR title ILIKE ? OR description ILIKE ?) " +
            "ORDER BY create_time DESC";
        try {
            return participateQuery(P_COLLAB, sql,  (rs, rowNum) -> new SearchResultDTO.TaskSearchItem(
                rs.getLong("id"),
                safeText(rs.getString("task_no")),
                safeText(rs.getString("title")),
                truncate(safeText(rs.getString("description")), 200),
                safeText(rs.getString("type")),
                safeText(rs.getString("status")),
                rs.getInt("priority") != 0 ? String.valueOf(rs.getInt("priority")) : "",
                safeText(rs.getString("create_by")),
                formatTimestamp(rs.getTimestamp("create_time")),
                "collab"
            ), like, like, like);
        } catch (Exception e) {
            log.warn("搜索collab_task失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    private List<SearchResultDTO.TaskSearchItem> queryCrmTasks(String like) {
        String sql = "SELECT id, task_no, title, content, task_type, status, creator_name, create_time, remark " +
            "FROM fe_crm_task WHERE del_flag = '0' AND " +
            "(task_no ILIKE ? OR title ILIKE ? OR content ILIKE ? OR remark ILIKE ?) " +
            "ORDER BY create_time DESC";
        try {
            return participateQuery(P_CRM_TASK, sql,  (rs, rowNum) -> new SearchResultDTO.TaskSearchItem(
                rs.getLong("id"),
                safeText(rs.getString("task_no")),
                safeText(rs.getString("title")),
                truncate(safeText(rs.getString("content")), 200),
                safeText(rs.getString("task_type")),
                safeText(rs.getString("status")),
                "",
                safeText(rs.getString("creator_name")),
                formatTimestamp(rs.getTimestamp("create_time")),
                "crm"
            ), like, like, like, like);
        } catch (Exception e) {
            log.warn("搜索fe_crm_task失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    private List<SearchResultDTO.TaskSearchItem> queryContractTasks(String like) {
        String sql = "SELECT id, contract_id, title, description, status, priority, create_by, create_time " +
            "FROM sys_contract_task WHERE del_flag = '0' AND " +
            "(title ILIKE ? OR description ILIKE ?) " +
            "ORDER BY create_time DESC";
        try {
            return participateQuery(P_CONTRACT_TASK, sql,  (rs, rowNum) -> new SearchResultDTO.TaskSearchItem(
                rs.getLong("id"),
                String.valueOf(rs.getLong("contract_id")),
                safeText(rs.getString("title")),
                truncate(safeText(rs.getString("description")), 200),
                "合同任务",
                safeText(rs.getString("status")),
                safeText(rs.getString("priority")),
                safeText(rs.getString("create_by")),
                formatTimestamp(rs.getTimestamp("create_time")),
                "contract_task"
            ), like, like);
        } catch (Exception e) {
            log.warn("搜索sys_contract_task失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    // ==================== 会议搜索 ====================

    private List<SearchResultDTO.MeetingSearchItem> searchMeetings(String searchType, String like) {
        if (!"all".equals(searchType) && !"meeting".equals(searchType)) {
            return Collections.emptyList();
        }
        return interleave(Arrays.asList(
            queryOaMeetings(like),
            queryMeetingMinutes(like),
            queryMeetingRooms(like)
        ));
    }

    private List<SearchResultDTO.MeetingSearchItem> queryOaMeetings(String like) {
        String sql = "SELECT id, meeting_no, meeting_title, content, meeting_type, host_name, status, start_time, create_time " +
            "FROM fe_oa_meeting WHERE del_flag = '0' AND " +
            "(meeting_no ILIKE ? OR meeting_title ILIKE ? OR content ILIKE ?) " +
            "ORDER BY create_time DESC";
        try {
            return participateQuery(P_OA_MEETING, sql,  (rs, rowNum) -> new SearchResultDTO.MeetingSearchItem(
                rs.getLong("id"),
                safeText(rs.getString("meeting_no")),
                safeText(rs.getString("meeting_title")),
                truncate(safeText(rs.getString("content")), 200),
                safeText(rs.getString("meeting_type")),
                safeText(rs.getString("host_name")),
                safeText(rs.getString("status")),
                formatTimestamp(rs.getTimestamp("start_time")),
                formatTimestamp(rs.getTimestamp("create_time")),
                "oa"
            ), like, like, like);
        } catch (Exception e) {
            log.warn("搜索fe_oa_meeting失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    private List<SearchResultDTO.MeetingSearchItem> queryMeetingMinutes(String like) {
        String sql = "SELECT id, meeting_title, content, host_user_name, status, meeting_time, create_time " +
            "FROM fe_oa_meeting_minutes WHERE del_flag = '0' AND " +
            "(meeting_title ILIKE ? OR content ILIKE ?) " +
            "ORDER BY create_time DESC";
        try {
            return participateQuery(P_MEETING_MINUTES, sql,  (rs, rowNum) -> new SearchResultDTO.MeetingSearchItem(
                rs.getLong("id"),
                "",
                safeText(rs.getString("meeting_title")),
                truncate(safeText(rs.getString("content")), 200),
                "minutes",
                safeText(rs.getString("host_user_name")),
                safeText(rs.getString("status")),
                formatTimestamp(rs.getTimestamp("meeting_time")),
                formatTimestamp(rs.getTimestamp("create_time")),
                "minutes"
            ), like, like);
        } catch (Exception e) {
            log.warn("搜索fe_oa_meeting_minutes失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    private List<SearchResultDTO.MeetingSearchItem> queryMeetingRooms(String like) {
        String sql = "SELECT id, name, location, capacity, status, remark, create_time " +
            "FROM oa_meeting_room WHERE del_flag = 0 AND " +
            "(name ILIKE ? OR location ILIKE ? OR remark ILIKE ?) " +
            "ORDER BY create_time DESC";
        try {
            return tenantQuery(sql, (rs, rowNum) -> new SearchResultDTO.MeetingSearchItem(
                rs.getLong("id"),
                "",
                safeText(rs.getString("name")),
                truncate(safeText(rs.getString("remark")), 200),
                "会议室",
                safeText(rs.getString("location")),
                String.valueOf(rs.getInt("status")),
                "",
                formatTimestamp(rs.getTimestamp("create_time")),
                "room"
            ), like, like, like);
        } catch (Exception e) {
            log.warn("搜索oa_meeting_room失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    // ==================== 项目搜索 ====================

    private List<SearchResultDTO.ProjectSearchItem> searchProjects(String searchType, String like) {
        if (!"all".equals(searchType) && !"project".equals(searchType)) {
            return Collections.emptyList();
        }
        return interleave(Arrays.asList(
            queryStudioProjects(like),
            queryDesignProjects(like),
            queryOaProjects(like)
        ));
    }

    private List<SearchResultDTO.ProjectSearchItem> queryStudioProjects(String like) {
        String sql = "SELECT id, project_name, description, project_type, status, create_by, create_time " +
            "FROM studio_project WHERE del_flag = '0' AND " +
            "(project_name ILIKE ? OR description ILIKE ?) " +
            "ORDER BY create_time DESC";
        try {
            return participateQuery(P_STUDIO, sql,  (rs, rowNum) -> new SearchResultDTO.ProjectSearchItem(
                String.valueOf(rs.getLong("id")),
                "",
                safeText(rs.getString("project_name")),
                truncate(safeText(rs.getString("description")), 200),
                safeText(rs.getString("project_type")),
                safeText(rs.getString("status")),
                safeText(rs.getString("create_by")),
                0,
                formatTimestamp(rs.getTimestamp("create_time")),
                "studio"
            ), like, like);
        } catch (Exception e) {
            log.warn("搜索studio_project失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    private List<SearchResultDTO.ProjectSearchItem> queryDesignProjects(String like) {
        String sql = "SELECT id, name, description, status, create_by, create_time " +
            "FROM sys_design_project WHERE del_flag = '0' AND " +
            "(name ILIKE ? OR description ILIKE ?) " +
            "ORDER BY create_time DESC";
        try {
            return participateQuery(P_DESIGN, sql,  (rs, rowNum) -> new SearchResultDTO.ProjectSearchItem(
                safeText(rs.getString("id")),
                "",
                safeText(rs.getString("name")),
                truncate(safeText(rs.getString("description")), 200),
                "设计项目",
                safeText(rs.getString("status")),
                safeText(rs.getString("create_by")),
                0,
                formatTimestamp(rs.getTimestamp("create_time")),
                "design"
            ), like, like);
        } catch (Exception e) {
            log.warn("搜索sys_design_project失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    private List<SearchResultDTO.ProjectSearchItem> queryOaProjects(String like) {
        String sql = "SELECT id, project_no, project_name, description, project_type, status, manager_id, progress, create_time " +
            "FROM fe_oa_project WHERE del_flag = '0' AND " +
            "(project_no ILIKE ? OR project_name ILIKE ? OR description ILIKE ?) " +
            "ORDER BY create_time DESC";
        try {
            return participateQuery(P_OA_PROJECT, sql,  (rs, rowNum) -> new SearchResultDTO.ProjectSearchItem(
                String.valueOf(rs.getLong("id")),
                safeText(rs.getString("project_no")),
                safeText(rs.getString("project_name")),
                truncate(safeText(rs.getString("description")), 200),
                safeText(rs.getString("project_type")),
                safeText(rs.getString("status")),
                safeText(rs.getString("manager_id")),
                rs.getInt("progress"),
                formatTimestamp(rs.getTimestamp("create_time")),
                "oa"
            ), like, like, like);
        } catch (Exception e) {
            log.warn("搜索fe_oa_project失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    // ==================== 文件搜索 ====================

    private List<SearchResultDTO.FileSearchItem> searchFiles(String searchType, String like) {
        if (!"all".equals(searchType) && !"file".equals(searchType)) {
            return Collections.emptyList();
        }
        return interleave(Arrays.asList(queryFileManager(like), querySysOss(like)));
    }

    private List<SearchResultDTO.FileSearchItem> queryFileManager(String like) {
        String sql = "SELECT id, file_name, file_path, file_type, file_suffix, file_size, description, create_by, create_time " +
            "FROM fe_file_manager WHERE del_flag = '0' AND " +
            "(file_name ILIKE ? OR description ILIKE ?) " +
            "ORDER BY create_time DESC";
        try {
            return participateQuery(P_FILE, sql,  (rs, rowNum) -> new SearchResultDTO.FileSearchItem(
                rs.getLong("id"),
                safeText(rs.getString("file_name")),
                safeText(rs.getString("file_path")),
                safeText(rs.getString("file_type")),
                safeText(rs.getString("file_suffix")),
                rs.getLong("file_size"),
                safeText(rs.getString("description")),
                safeText(rs.getString("create_by")),
                formatTimestamp(rs.getTimestamp("create_time")),
                "file_manager"
            ), like, like);
        } catch (Exception e) {
            log.warn("搜索fe_file_manager失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    private List<SearchResultDTO.FileSearchItem> querySysOss(String like) {
        String sql = "SELECT oss_id, file_name, original_name, file_suffix, file_size, url, service, create_by, create_time " +
            "FROM sys_oss WHERE del_flag = '0' AND " +
            "(file_name ILIKE ? OR original_name ILIKE ?) " +
            "ORDER BY create_time DESC";
        try {
            return participateQuery(P_OSS, sql,  (rs, rowNum) -> new SearchResultDTO.FileSearchItem(
                rs.getLong("oss_id"),
                safeText(rs.getString("original_name")),
                safeText(rs.getString("url")),
                safeText(rs.getString("service")),
                safeText(rs.getString("file_suffix")),
                rs.getLong("file_size"),
                "",
                safeText(rs.getString("create_by")),
                formatTimestamp(rs.getTimestamp("create_time")),
                "oss"
            ), like, like);
        } catch (Exception e) {
            log.warn("搜索sys_oss失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    // ==================== 用户搜索 ====================

    private List<SearchResultDTO.UserSearchItem> searchUsers(String searchType, String like) {
        if (!"all".equals(searchType) && !"user".equals(searchType)) {
            return Collections.emptyList();
        }

        String sql = "SELECT user_id, user_name, nick_name, email, phonenumber, dept_id, status " +
            "FROM sys_user WHERE del_flag = '0' AND " +
            "(user_name ILIKE ? OR nick_name ILIKE ? OR email ILIKE ? OR phonenumber ILIKE ?) " +
            "ORDER BY user_id";
        try {
            return tenantQuery(sql, (rs, rowNum) -> new SearchResultDTO.UserSearchItem(
                rs.getLong("user_id"),
                safeText(rs.getString("user_name")),
                safeText(rs.getString("nick_name")),
                safeText(rs.getString("email")),
                safeText(rs.getString("phonenumber")),
                rs.getLong("dept_id") != 0 ? String.valueOf(rs.getLong("dept_id")) : "",
                safeText(rs.getString("status"))
            ), like, like, like, like);
        } catch (Exception e) {
            log.warn("搜索sys_user失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    // ==================== 表单搜索 ====================

    private List<SearchResultDTO.FormSearchItem> searchForms(String searchType, String like) {
        if (!"all".equals(searchType) && !"form".equals(searchType)) {
            return Collections.emptyList();
        }

        // 表单市场的 tenant_id 未回填且已被 yml 列为租户排除表，按全局共享数据检索
        String sql = "SELECT id, form_id, form_name, description, category_id, market_status, create_by, create_time " +
            "FROM fe_form_market WHERE del_flag = 0 AND " +
            "(form_name ILIKE ? OR description ILIKE ? OR introduce ILIKE ?) " +
            "ORDER BY create_time DESC";
        try {
            return sharedQuery(sql, (rs, rowNum) -> new SearchResultDTO.FormSearchItem(
                rs.getLong("id"),
                safeText(rs.getString("form_id")),
                safeText(rs.getString("form_name")),
                truncate(safeText(rs.getString("description")), 200),
                safeText(rs.getString("category_id")),
                safeText(rs.getString("market_status")),
                safeText(rs.getString("create_by")),
                formatTimestamp(rs.getTimestamp("create_time"))
            ), like, like, like);
        } catch (Exception e) {
            log.warn("搜索fe_form_market失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    // ==================== 笔记搜索 ====================

    private List<SearchResultDTO.NoteSearchItem> searchNotes(String searchType, String like) {
        if (!"all".equals(searchType) && !"note".equals(searchType)) {
            return Collections.emptyList();
        }

        String sql = "SELECT id, title, content, summary, category, create_by, create_time " +
            "FROM fe_note WHERE del_flag = 0 AND " +
            "(title ILIKE ? OR content ILIKE ? OR summary ILIKE ?) " +
            "ORDER BY create_time DESC";
        try {
            return participateQuery(P_NOTE, sql,  (rs, rowNum) -> new SearchResultDTO.NoteSearchItem(
                rs.getLong("id"),
                safeText(rs.getString("title")),
                truncate(safeText(rs.getString("content")), 200),
                safeText(rs.getString("summary")),
                safeText(rs.getString("category")),
                safeText(rs.getString("create_by")),
                formatTimestamp(rs.getTimestamp("create_time"))
            ), like, like, like);
        } catch (Exception e) {
            log.warn("搜索fe_note失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    // ==================== 合同搜索 ====================

    private List<SearchResultDTO.ContractSearchItem> searchContracts(String searchType, String like) {
        if (!"all".equals(searchType) && !"contract".equals(searchType)) {
            return Collections.emptyList();
        }
        return interleave(Arrays.asList(
            querySysContracts(like),
            queryContractChanges(like),
            queryOaContracts(like)
        ));
    }

    private List<SearchResultDTO.ContractSearchItem> querySysContracts(String like) {
        String sql = "SELECT id, \"no\", name, type, party_a, party_b, status, content, create_time " +
            "FROM sys_contract_info WHERE del_flag = '0' AND " +
            "(\"no\" ILIKE ? OR name ILIKE ? OR party_a ILIKE ? OR party_b ILIKE ? OR content ILIKE ?) " +
            "ORDER BY create_time DESC";
        try {
            return tenantQuery(sql, (rs, rowNum) -> new SearchResultDTO.ContractSearchItem(
                rs.getLong("id"),
                safeText(rs.getString("no")),
                safeText(rs.getString("name")),
                safeText(rs.getString("type")),
                safeText(rs.getString("party_a")),
                safeText(rs.getString("party_b")),
                safeText(rs.getString("status")),
                formatTimestamp(rs.getTimestamp("create_time")),
                "sys"
            ), like, like, like, like, like);
        } catch (Exception e) {
            log.warn("搜索sys_contract_info失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    private List<SearchResultDTO.ContractSearchItem> queryContractChanges(String like) {
        String sql = "SELECT id, change_no, title, reason, status, create_time " +
            "FROM sys_contract_change WHERE del_flag = '0' AND " +
            "(change_no ILIKE ? OR title ILIKE ? OR reason ILIKE ?) " +
            "ORDER BY create_time DESC";
        try {
            return participateQuery(P_CONTRACT_CHANGE, sql,  (rs, rowNum) -> new SearchResultDTO.ContractSearchItem(
                rs.getLong("id"),
                safeText(rs.getString("change_no")),
                safeText(rs.getString("title")),
                "合同变更",
                safeText(rs.getString("reason")),
                "",
                safeText(rs.getString("status")),
                formatTimestamp(rs.getTimestamp("create_time")),
                "change"
            ), like, like, like);
        } catch (Exception e) {
            log.warn("搜索sys_contract_change失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    private List<SearchResultDTO.ContractSearchItem> queryOaContracts(String like) {
        String sql = "SELECT id, contract_no, contract_name, contract_type, party_a, party_b, status, create_time " +
            "FROM fe_oa_contract WHERE del_flag = '0' AND " +
            "(contract_no ILIKE ? OR contract_name ILIKE ? OR party_a ILIKE ? OR party_b ILIKE ?) " +
            "ORDER BY create_time DESC";
        try {
            return participateQuery(P_OA_CONTRACT, sql,  (rs, rowNum) -> new SearchResultDTO.ContractSearchItem(
                rs.getLong("id"),
                safeText(rs.getString("contract_no")),
                safeText(rs.getString("contract_name")),
                safeText(rs.getString("contract_type")),
                safeText(rs.getString("party_a")),
                safeText(rs.getString("party_b")),
                safeText(rs.getString("status")),
                formatTimestamp(rs.getTimestamp("create_time")),
                "oa"
            ), like, like, like, like);
        } catch (Exception e) {
            log.warn("搜索fe_oa_contract失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    // ==================== 公告/通知搜索 ====================

    private List<SearchResultDTO.NoticeSearchItem> searchNotices(String searchType, String like) {
        if (!"all".equals(searchType) && !"notice".equals(searchType)) {
            return Collections.emptyList();
        }
        List<SearchResultDTO.NoticeSearchItem> result = new ArrayList<>();

        String sql = "SELECT id, content, create_by, create_time " +
            "FROM fe_oa_notice WHERE del_flag = '0' AND content ILIKE ? " +
            "ORDER BY create_time DESC";
        try {
            result.addAll(tenantQuery(sql, (rs, rowNum) -> new SearchResultDTO.NoticeSearchItem(
                rs.getLong("id"),
                "通知消息",
                truncate(safeText(rs.getString("content")), 200),
                "oa_notice",
                "",
                safeText(rs.getString("create_by")),
                formatTimestamp(rs.getTimestamp("create_time"))
            ), like));
        } catch (Exception e) {
            log.warn("搜索fe_oa_notice失败: {}", e.getMessage());
        }

        String sql2 = "SELECT id, title, content, type, create_by, create_time " +
            "FROM info_notice WHERE del_flag = '0' AND " +
            "(title ILIKE ? OR content ILIKE ?) " +
            "ORDER BY create_time DESC";
        try {
            result.addAll(tenantQuery(sql2, (rs, rowNum) -> new SearchResultDTO.NoticeSearchItem(
                rs.getLong("id"),
                safeText(rs.getString("title")),
                truncate(safeText(rs.getString("content")), 200),
                safeText(rs.getString("type")),
                "",
                safeText(rs.getString("create_by")),
                formatTimestamp(rs.getTimestamp("create_time"))
            ), like, like));
        } catch (Exception e) {
            log.warn("搜索info_notice失败: {}", e.getMessage());
        }

        String sql3 = "SELECT notice_id, notice_title, notice_content, notice_type, status, create_by, create_time " +
            "FROM sys_notice WHERE " +
            "(notice_title ILIKE ? OR notice_content ILIKE ?) " +
            "ORDER BY create_time DESC";
        try {
            result.addAll(tenantQuery(sql3, (rs, rowNum) -> new SearchResultDTO.NoticeSearchItem(
                rs.getLong("notice_id"),
                safeText(rs.getString("notice_title")),
                truncate(safeText(rs.getString("notice_content")), 200),
                safeText(rs.getString("notice_type")),
                safeText(rs.getString("status")),
                rs.getLong("create_by") != 0 ? String.valueOf(rs.getLong("create_by")) : "",
                formatTimestamp(rs.getTimestamp("create_time"))
            ), like, like));
        } catch (Exception e) {
            log.warn("搜索sys_notice失败: {}", e.getMessage());
        }

        return result;
    }

    // ==================== 社区搜索 ====================

    private List<SearchResultDTO.CommunitySearchItem> searchCommunities(String searchType, String like) {
        if (!"all".equals(searchType) && !"community".equals(searchType)) {
            return Collections.emptyList();
        }
        List<SearchResultDTO.CommunitySearchItem> result = new ArrayList<>();

        String sql = "SELECT id, title, content, user_name, view_count, create_time " +
            "FROM community_question WHERE del_flag = '0' AND " +
            "(title ILIKE ? OR content ILIKE ?) " +
            "ORDER BY create_time DESC";
        try {
            result.addAll(tenantQuery(sql, (rs, rowNum) -> new SearchResultDTO.CommunitySearchItem(
                rs.getLong("id"),
                safeText(rs.getString("title")),
                truncate(safeText(rs.getString("content")), 200),
                "question",
                safeText(rs.getString("user_name")),
                rs.getInt("view_count"),
                formatTimestamp(rs.getTimestamp("create_time"))
            ), like, like));
        } catch (Exception e) {
            log.warn("搜索community_question失败: {}", e.getMessage());
        }

        String sql2 = "SELECT id, content, user_name, read_count, create_time " +
            "FROM community_weibo WHERE del_flag = '0' AND content ILIKE ? " +
            "ORDER BY create_time DESC";
        try {
            result.addAll(tenantQuery(sql2, (rs, rowNum) -> new SearchResultDTO.CommunitySearchItem(
                rs.getLong("id"),
                truncate(safeText(rs.getString("content")), 100),
                truncate(safeText(rs.getString("content")), 200),
                "weibo",
                safeText(rs.getString("user_name")),
                rs.getInt("read_count"),
                formatTimestamp(rs.getTimestamp("create_time"))
            ), like));
        } catch (Exception e) {
            log.warn("搜索community_weibo失败: {}", e.getMessage());
        }

        return result;
    }

    // ==================== 目标 / OKR 搜索 ====================

    private List<SearchResultDTO.ObjectiveSearchItem> searchObjectives(String searchType, String like) {
        if (!"all".equals(searchType) && !"objective".equals(searchType)) {
            return Collections.emptyList();
        }
        return interleave(Arrays.asList(
            queryOkrObjectives(like),
            queryOkrKeyResults(like),
            queryOkrCycles(like),
            queryOkrCheckins(like),
            queryCrmTargets(like)
        ));
    }

    private List<SearchResultDTO.ObjectiveSearchItem> queryOkrObjectives(String like) {
        String sql = "SELECT id, objective_no, title, description, status, progress, create_time " +
            "FROM fe_okr_objective WHERE del_flag = '0' AND " +
            "(objective_no ILIKE ? OR title ILIKE ? OR description ILIKE ?) " +
            "ORDER BY create_time DESC";
        try {
            return participateQuery(P_OKR_OBJ, sql,  (rs, rowNum) -> new SearchResultDTO.ObjectiveSearchItem(
                rs.getLong("id"),
                safeText(rs.getString("title")),
                safeText(rs.getString("objective_no")),
                "目标 O",
                safeText(rs.getString("status")),
                rs.getInt("progress"),
                "",
                formatTimestamp(rs.getTimestamp("create_time")),
                "okr_objective",
                rs.getLong("id")
            ), like, like, like);
        } catch (Exception e) {
            log.warn("搜索fe_okr_objective失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    private List<SearchResultDTO.ObjectiveSearchItem> queryOkrKeyResults(String like) {
        String sql = "SELECT id, kr_no, title, description, status, progress, create_time " +
            "FROM fe_okr_key_result WHERE del_flag = '0' AND " +
            "(kr_no ILIKE ? OR title ILIKE ? OR description ILIKE ?) " +
            "ORDER BY create_time DESC";
        try {
            return participateQuery(P_OKR_KR, sql,  (rs, rowNum) -> new SearchResultDTO.ObjectiveSearchItem(
                rs.getLong("id"),
                safeText(rs.getString("title")),
                safeText(rs.getString("kr_no")),
                "关键结果 KR",
                safeText(rs.getString("status")),
                rs.getInt("progress"),
                "",
                formatTimestamp(rs.getTimestamp("create_time")),
                "okr_kr",
                rs.getLong("id")
            ), like, like, like);
        } catch (Exception e) {
            log.warn("搜索fe_okr_key_result失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    private List<SearchResultDTO.ObjectiveSearchItem> queryOkrCycles(String like) {
        String sql = "SELECT id, cycle_name, cycle_code, status, create_time " +
            "FROM fe_okr_cycle WHERE del_flag = '0' AND " +
            "(cycle_name ILIKE ? OR cycle_code ILIKE ?) " +
            "ORDER BY create_time DESC";
        try {
            return participateQuery(P_OKR_CYCLE, sql,  (rs, rowNum) -> new SearchResultDTO.ObjectiveSearchItem(
                rs.getLong("id"),
                safeText(rs.getString("cycle_name")),
                safeText(rs.getString("cycle_code")),
                "OKR 周期",
                safeText(rs.getString("status")),
                0,
                "",
                formatTimestamp(rs.getTimestamp("create_time")),
                "okr_cycle",
                rs.getLong("id")
            ), like, like);
        } catch (Exception e) {
            log.warn("搜索fe_okr_cycle失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    private List<SearchResultDTO.ObjectiveSearchItem> queryOkrCheckins(String like) {
        String sql = "SELECT id, objective_id, progress_desc, confidence, create_time " +
            "FROM fe_okr_checkin WHERE del_flag = '0' AND progress_desc ILIKE ? " +
            "ORDER BY create_time DESC";
        try {
            return participateQuery(P_OKR_CHECKIN, sql,  (rs, rowNum) -> new SearchResultDTO.ObjectiveSearchItem(
                rs.getLong("id"),
                truncate(safeText(rs.getString("progress_desc")), 200),
                "",
                "目标签到",
                safeText(rs.getString("confidence")),
                0,
                "",
                formatTimestamp(rs.getTimestamp("create_time")),
                "okr_checkin",
                rs.getLong("objective_id")
            ), like);
        } catch (Exception e) {
            log.warn("搜索fe_okr_checkin失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    private List<SearchResultDTO.ObjectiveSearchItem> queryCrmTargets(String like) {
        String sql = "SELECT id, target_no, target_name, remark, owner_name, create_time " +
            "FROM fe_crm_target WHERE del_flag = '0' AND " +
            "(target_no ILIKE ? OR target_name ILIKE ? OR remark ILIKE ?) " +
            "ORDER BY create_time DESC";
        try {
            return participateQuery(P_CRM_TARGET, sql,  (rs, rowNum) -> new SearchResultDTO.ObjectiveSearchItem(
                rs.getLong("id"),
                safeText(rs.getString("target_name")),
                safeText(rs.getString("target_no")),
                "业绩目标",
                "",
                0,
                safeText(rs.getString("owner_name")),
                formatTimestamp(rs.getTimestamp("create_time")),
                "crm_target",
                rs.getLong("id")
            ), like, like, like);
        } catch (Exception e) {
            log.warn("搜索fe_crm_target失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    // ==================== 日程搜索 ====================

    private List<SearchResultDTO.ScheduleSearchItem> searchSchedules(String searchType, String like) {
        if (!"all".equals(searchType) && !"schedule".equals(searchType)) {
            return Collections.emptyList();
        }
        return interleave(Arrays.asList(
            queryOaCalendarEvents(like),
            queryCrmSchedules(like),
            queryImCalendar(like)
        ));
    }

    private List<SearchResultDTO.ScheduleSearchItem> queryOaCalendarEvents(String like) {
        String sql = "SELECT id, title, content, event_type, start_time, end_time, location, create_time " +
            "FROM fe_oa_calendar_event WHERE del_flag = '0' AND " +
            "(title ILIKE ? OR content ILIKE ? OR location ILIKE ?) " +
            "ORDER BY start_time DESC";
        try {
            return participateQuery(P_CAL_EVENT, sql,  (rs, rowNum) -> new SearchResultDTO.ScheduleSearchItem(
                rs.getLong("id"),
                safeText(rs.getString("title")),
                safeText(rs.getString("event_type")),
                formatTimestamp(rs.getTimestamp("start_time")),
                formatTimestamp(rs.getTimestamp("end_time")),
                safeText(rs.getString("location")),
                formatTimestamp(rs.getTimestamp("create_time")),
                "oa_calendar"
            ), like, like, like);
        } catch (Exception e) {
            log.warn("搜索fe_oa_calendar_event失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    private List<SearchResultDTO.ScheduleSearchItem> queryCrmSchedules(String like) {
        String sql = "SELECT id, title, schedule_type, content, location, start_time, end_time, create_time " +
            "FROM fe_crm_schedule WHERE del_flag = '0' AND " +
            "(title ILIKE ? OR content ILIKE ? OR location ILIKE ?) " +
            "ORDER BY start_time DESC";
        try {
            return participateQuery(P_CRM_SCHEDULE, sql,  (rs, rowNum) -> new SearchResultDTO.ScheduleSearchItem(
                rs.getLong("id"),
                safeText(rs.getString("title")),
                safeText(rs.getString("schedule_type")),
                formatTimestamp(rs.getTimestamp("start_time")),
                formatTimestamp(rs.getTimestamp("end_time")),
                safeText(rs.getString("location")),
                formatTimestamp(rs.getTimestamp("create_time")),
                "crm_schedule"
            ), like, like, like);
        } catch (Exception e) {
            log.warn("搜索fe_crm_schedule失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    private List<SearchResultDTO.ScheduleSearchItem> queryImCalendar(String like) {
        // im_calendar 的时间列是字符串，按文本原样回传，避免 getTimestamp 转换失败
        String sql = "SELECT id, title, status, start_time, end_time, create_time " +
            "FROM im_calendar WHERE del_flag = '0' AND title ILIKE ? " +
            "ORDER BY create_time DESC";
        try {
            return participateQuery(P_IM_CAL, sql,  (rs, rowNum) -> new SearchResultDTO.ScheduleSearchItem(
                rs.getLong("id"),
                safeText(rs.getString("title")),
                safeText(rs.getString("status")),
                safeText(rs.getString("start_time")),
                safeText(rs.getString("end_time")),
                "",
                formatTimestamp(rs.getTimestamp("create_time")),
                "im_calendar"
            ), like);
        } catch (Exception e) {
            log.warn("搜索im_calendar失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    // ==================== 工具方法 ====================

    /**
     * 20261018-chenweihua-安全整改（H-7）：本类全部搜索查询走 JdbcTemplate，
     * 而 TenantLineInnerInterceptor 只改写 SqlSession 语句，两者互不相干 —— 修复前
     * 查询全无租户谓词，任意登录用户可跨租户检索项目、会议纪要、合同、用户等。
     *
     * <p>流程实例、流程待办等历史表把默认租户存成数值 0，其余表存字符串 '000000'，
     * 二者是同一默认租户的不同表示，这里统一转成文本比较，避免 bigint 与 varchar 直接比较报错。</p>
     */
    private static final Pattern WHERE_PATTERN = Pattern.compile("(?i)\\bWHERE\\b");

    private <T> List<T> tenantQuery(String sql, RowMapper<T> rowMapper, Object... args) {
        if (!WHERE_PATTERN.matcher(sql).find()) {
            throw new ServiceException("搜索查询缺少 WHERE 条件，无法施加租户隔离");
        }
        String scopedSql = WHERE_PATTERN.matcher(sql)
            .replaceFirst("WHERE (tenant_id::text = ? OR tenant_id::text = '0') AND ");
        Object[] scopedArgs = new Object[args.length + 1];
        scopedArgs[0] = TenantHelper.getTenantIdOrDefault();
        System.arraycopy(args, 0, scopedArgs, 1, args.length);
        return jdbcTemplate.query(scopedSql, rowMapper, scopedArgs);
    }

    /** 仅用于租户字段未回填、且已被 yml 列为租户排除表的全局共享表 */
    private <T> List<T> sharedQuery(String sql, RowMapper<T> rowMapper, Object... args) {
        if (!WHERE_PATTERN.matcher(sql).find()) {
            throw new ServiceException("搜索查询缺少 WHERE 条件，无法施加共享表隔离");
        }
        String scopedSql = WHERE_PATTERN.matcher(sql).replaceFirst("WHERE tenant_id IS NULL AND ");
        return jdbcTemplate.query(scopedSql, rowMapper, args);
    }

    /**
     * 租户隔离 + 本人参与才可见。partExpr 为参与判定表达式（可含 0~N 个 ? 占位，全部填入当前登录用户ID）；
     * 当无用户上下文（userId 为空或无 partExpr）时退化为仅租户隔离，避免误隐藏数据。
     * 参与判定表达式见顶部 P_* 常量。
     */
    private <T> List<T> participateQuery(String sql, String partExpr, RowMapper<T> rowMapper, Object... args) {
        if (!WHERE_PATTERN.matcher(sql).find()) {
            throw new ServiceException("搜索查询缺少 WHERE 条件，无法施加租户/参与人隔离");
        }
        String userId = CURRENT_USER.get();
        String tenantPart = "(tenant_id::text = ? OR tenant_id::text = '0')";
        if (userId == null || userId.isBlank() || partExpr == null || partExpr.isBlank()) {
            String scopedSql = WHERE_PATTERN.matcher(sql).replaceFirst("WHERE " + tenantPart + " AND ");
            Object[] scopedArgs = new Object[args.length + 1];
            scopedArgs[0] = TenantHelper.getTenantIdOrDefault();
            System.arraycopy(args, 0, scopedArgs, 1, args.length);
            return jdbcTemplate.query(scopedSql, rowMapper, scopedArgs);
        }
        int k = countPlaceholders(partExpr);
        String scopedSql = WHERE_PATTERN.matcher(sql).replaceFirst("WHERE " + tenantPart + " AND (" + partExpr + ") AND ");
        Object[] scopedArgs = new Object[args.length + 1 + k];
        scopedArgs[0] = TenantHelper.getTenantIdOrDefault();
        for (int i = 0; i < k; i++) {
            scopedArgs[1 + i] = userId;
        }
        System.arraycopy(args, 0, scopedArgs, 1 + k, args.length);
        return jdbcTemplate.query(scopedSql, rowMapper, scopedArgs);
    }

    private static int countPlaceholders(String s) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) == '?') {
                n++;
            }
        }
        return n;
    }

    /** 多来源分组按来源交错取数，避免第一张表占满上限后其余来源永远不出现 */
    private <T> List<T> interleave(List<List<T>> groups) {
        List<T> merged = new ArrayList<>();
        int max = groups.stream().mapToInt(List::size).max().orElse(0);
        for (int i = 0; i < max; i++) {
            for (List<T> group : groups) {
                if (i < group.size()) {
                    merged.add(group.get(i));
                }
            }
        }
        return merged;
    }

    private String normalizeSearchType(String searchType) {
        if (searchType == null || searchType.isBlank()) {
            return "all";
        }
        String normalized = searchType.trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "workflow", "document", "task", "meeting", "project",
                 "file", "user", "form", "note", "contract", "notice",
                 "community", "objective", "schedule", "all" -> normalized;
            default -> "all";
        };
    }

    private String safeText(String value) {
        return value == null ? "" : value;
    }

    private String truncate(String text, int maxLen) {
        if (text == null) {
            return "";
        }
        return text.length() > maxLen ? text.substring(0, maxLen) + "..." : text;
    }

    private String formatTimestamp(Timestamp value) {
        return value == null ? "" : value.toLocalDateTime().format(DATE_TIME_FORMATTER);
    }

    private String mapProcStatus(Integer status) {
        if (status == null) {
            return "UNKNOWN";
        }
        return status == 1 ? "ENABLED" : "DISABLED";
    }

    private String mapInstStatus(Integer status) {
        if (status == null) {
            return "UNKNOWN";
        }
        return switch (status) {
            case 1 -> "APPLY";
            case 2 -> "RUNNING";
            case 3 -> "FINISHED";
            case 9 -> "TERMINATED";
            default -> "UNKNOWN";
        };
    }

    private void recordSearchHistory(String keyword, String searchType, String userId, int resultCount) {
        try {
            if (historyRepository.countByUserIdAndKeyword(userId, keyword) > 0) {
                historyRepository.deleteByUserIdAndKeyword(userId, keyword);
            }
            SearchHistory history = new SearchHistory();
            history.setUserId(userId);
            history.setKeyword(keyword.trim());
            history.setSearchType(searchType != null ? searchType : "all");
            history.setSourceModule("global_search");
            history.setResultCount(resultCount);
            history.setClickCount(0);
            history.setCreateTime(LocalDateTime.now());
            historyRepository.insert(history);
            historyRepository.deleteOldRecords(userId, MAX_HISTORY_KEEP);
        } catch (Exception e) {
            log.warn("记录搜索历史失败: {}", e.getMessage());
        }
    }

    private SearchHistoryDTO toHistoryDTO(SearchHistory history) {
        return SearchHistoryDTO.builder()
            .id(history.getId())
            .userId(history.getUserId())
            .keyword(history.getKeyword())
            .searchType(history.getSearchType())
            .sourceModule(history.getSourceModule())
            .resultCount(history.getResultCount())
            .clickCount(history.getClickCount())
            .createTime(history.getCreateTime())
            .build();
    }

    private SearchFavoriteDTO toFavoriteDTO(SearchFavorite favorite) {
        return SearchFavoriteDTO.builder()
            .id(favorite.getId())
            .userId(favorite.getUserId())
            .keyword(favorite.getKeyword())
            .name(favorite.getName())
            .searchType(favorite.getSearchType())
            .filterParams(favorite.getFilterParams())
            .remark(favorite.getRemark())
            .sortOrder(favorite.getSortOrder())
            .createTime(favorite.getCreateTime())
            .updateTime(favorite.getUpdateTime())
            .build();
    }
}
