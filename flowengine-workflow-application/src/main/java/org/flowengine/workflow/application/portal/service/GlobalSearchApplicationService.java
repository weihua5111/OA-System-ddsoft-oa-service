package org.flowengine.workflow.application.portal.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.annotation.CQRSQueryService;
import org.flowengine.workflow.application.portal.dto.SearchHistoryDTO;
import org.flowengine.workflow.application.portal.dto.SearchFavoriteDTO;
import org.flowengine.workflow.application.portal.dto.SearchResultDTO;
import org.flowengine.workflow.domain.model.definition.ProcInfo;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.portal.SearchFavorite;
import org.flowengine.workflow.domain.model.portal.SearchHistory;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.ProcInfoRepository;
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
import java.util.Collections;
import java.util.List;
import java.util.Locale;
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
    private final ProcInfoRepository procInfoRepository;
    private final InstInfoRepository instInfoRepository;
    private final JdbcTemplate jdbcTemplate;

    private static final int DEFAULT_HISTORY_LIMIT = 50;
    private static final int MAX_HISTORY_KEEP = 200;
    private static final int DEFAULT_RESULT_LIMIT = 20;
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public SearchResultDTO globalSearch(String keyword, String searchType, String userId) {
        log.info("全局搜索: keyword={}, searchType={}, userId={}", keyword, searchType, userId);
        long startTime = System.currentTimeMillis();

        SearchResultDTO result = buildSearchResult(keyword, searchType);

        if (keyword != null && !keyword.isBlank() && userId != null) {
            recordSearchHistory(keyword, searchType, userId, (int) result.getTotalCount());
        }

        long costTime = System.currentTimeMillis() - startTime;
        return SearchResultDTO.builder()
            .keyword(keyword)
            .searchType(searchType)
            .totalCount(result.getTotalCount())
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
            .others(result.getOthers())
            .costTime(costTime)
            .build();
    }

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

    private SearchResultDTO buildSearchResult(String keyword, String searchType) {
        if (keyword == null || keyword.isBlank()) {
            return emptyResult("", normalizeSearchType(searchType));
        }

        String kw = keyword.trim();
        String type = normalizeSearchType(searchType);
        String like = "%" + kw + "%";

        List<SearchResultDTO.WorkflowSearchItem> workflows = searchWorkflows(kw, type, like);
        List<SearchResultDTO.DocumentSearchItem> documents = searchDocuments(type, like);
        List<SearchResultDTO.TaskSearchItem> tasks = searchTasks(type, like);
        List<SearchResultDTO.MeetingSearchItem> meetings = searchMeetings(type, like);
        List<SearchResultDTO.ProjectSearchItem> projects = searchProjects(type, like);
        List<SearchResultDTO.FileSearchItem> files = searchFiles(type, like);
        List<SearchResultDTO.UserSearchItem> users = searchUsers(type, like);
        List<SearchResultDTO.FormSearchItem> forms = searchForms(type, like);
        List<SearchResultDTO.NoteSearchItem> notes = searchNotes(type, like);
        List<SearchResultDTO.ContractSearchItem> contracts = searchContracts(type, like);
        List<SearchResultDTO.NoticeSearchItem> notices = searchNotices(type, like);
        List<SearchResultDTO.CommunitySearchItem> communities = searchCommunities(type, like);

        long total = workflows.size() + documents.size() + tasks.size() + meetings.size()
            + projects.size() + files.size() + users.size() + forms.size()
            + notes.size() + contracts.size() + notices.size() + communities.size();

        return SearchResultDTO.builder()
            .keyword(kw)
            .searchType(type)
            .totalCount(total)
            .workflows(workflows)
            .documents(documents)
            .tasks(tasks)
            .meetings(meetings)
            .projects(projects)
            .files(files)
            .users(users)
            .forms(forms)
            .notes(notes)
            .contracts(contracts)
            .notices(notices)
            .communities(communities)
            .others(Collections.emptyList())
            .costTime(0L)
            .build();
    }

    private SearchResultDTO emptyResult(String keyword, String searchType) {
        return SearchResultDTO.builder()
            .keyword(keyword)
            .searchType(searchType)
            .totalCount(0)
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
            .others(Collections.emptyList())
            .costTime(0L)
            .build();
    }

    // ==================== 工作流搜索 ====================

    /**
     * 搜索工作流
     * 开发时间：2026-09-05
     * 作者：chenweihua
     * 优化：使用参数化查询避免 SQL 注入风险，添加关键词长度验证
     * @param keyword 搜索关键词
     * @param searchType 搜索类型
     * @param like 模糊匹配模式
     * @return 搜索结果
     */
    private List<SearchResultDTO.WorkflowSearchItem> searchWorkflows(String keyword, String searchType, String like) {
        if (!"all".equals(searchType) && !"workflow".equals(searchType)) {
            return Collections.emptyList();
        }

        // 关键词长度验证（防止无效查询）
        if (keyword == null || keyword.length() < 2 || keyword.length() > 50) {
            log.warn("工作流搜索关键词长度不合法: length={}", keyword != null ? keyword.length() : 0);
            return Collections.emptyList();
        }

        List<SearchResultDTO.WorkflowSearchItem> result = new ArrayList<>();

        List<ProcInfo> procInfos = procInfoRepository.searchByKeyword(keyword, DEFAULT_RESULT_LIMIT);
        for (ProcInfo proc : procInfos) {
            result.add(new SearchResultDTO.WorkflowSearchItem(
                proc.getProcId(),
                safeText(proc.getName()),
                safeText(proc.getProcKey()),
                proc.getCateid() != null ? String.valueOf(proc.getCateid()) : "",
                mapProcStatus(proc.getStatus()),
                formatDateTime(proc.getCreatime()),
                formatDateTime(proc.getCreatime())
            ));
            if (result.size() >= DEFAULT_RESULT_LIMIT) {
                return result;
            }
        }

        int remain = DEFAULT_RESULT_LIMIT - result.size();
        if (remain <= 0) {
            return result;
        }

        List<InstInfo> instInfos = instInfoRepository.searchByKeyword(keyword, remain);
        for (InstInfo inst : instInfos) {
            result.add(new SearchResultDTO.WorkflowSearchItem(
                inst.getProcId(),
                safeText(inst.getName()),
                safeText(inst.getProcKey()),
                "",
                mapInstStatus(inst.getStatus()),
                formatDateTime(inst.getStartime()),
                formatDateTime(inst.getUpdateTime())
            ));
        }
        return result;
    }

    // ==================== 文档搜索 ====================

    private List<SearchResultDTO.DocumentSearchItem> searchDocuments(String searchType, String like) {
        if (!"all".equals(searchType) && !"document".equals(searchType)) {
            return Collections.emptyList();
        }
        List<SearchResultDTO.DocumentSearchItem> result = new ArrayList<>();
        result.addAll(queryCmsArticles(like));
        result.addAll(queryInfoArticles(like));
        return result.size() > DEFAULT_RESULT_LIMIT ? result.subList(0, DEFAULT_RESULT_LIMIT) : result;
    }

    private List<SearchResultDTO.DocumentSearchItem> queryCmsArticles(String like) {
        String sql = "SELECT id, article_title, article_description, article_type, create_by, create_time, view_count " +
            "FROM fe_cms_article WHERE del_flag = '0' AND " +
            "(article_title ILIKE ? OR article_keyword ILIKE ? OR article_description ILIKE ?) " +
            "ORDER BY create_time DESC LIMIT ?";
        try {
            return tenantQuery(sql,
                (rs, rowNum) -> new SearchResultDTO.DocumentSearchItem(
                    rs.getLong("id"),
                    safeText(rs.getString("article_title")),
                    safeText(rs.getString("article_description")),
                    safeText(rs.getString("article_type")),
                    safeText(rs.getString("create_by")),
                    formatTimestamp(rs.getTimestamp("create_time")),
                    rs.getInt("view_count")
                ), like, like, like, DEFAULT_RESULT_LIMIT);
        } catch (Exception e) {
            log.warn("搜索fe_cms_article失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    private List<SearchResultDTO.DocumentSearchItem> queryInfoArticles(String like) {
        String sql = "SELECT id, article_title, article_content, create_by, create_time, read_count " +
            "FROM info_article WHERE del_flag = '0' AND " +
            "(article_title ILIKE ? OR article_content ILIKE ? OR keywords ILIKE ?) " +
            "ORDER BY create_time DESC LIMIT ?";
        try {
            return tenantQuery(sql,
                (rs, rowNum) -> new SearchResultDTO.DocumentSearchItem(
                    rs.getLong("id"),
                    safeText(rs.getString("article_title")),
                    truncate(safeText(rs.getString("article_content")), 200),
                    "info",
                    safeText(rs.getString("create_by")),
                    formatTimestamp(rs.getTimestamp("create_time")),
                    rs.getInt("read_count")
                ), like, like, like, DEFAULT_RESULT_LIMIT);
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
        List<SearchResultDTO.TaskSearchItem> result = new ArrayList<>();
        result.addAll(queryOaTasks(like));
        result.addAll(queryCollabTasks(like));
        return result.size() > DEFAULT_RESULT_LIMIT ? result.subList(0, DEFAULT_RESULT_LIMIT) : result;
    }

    private List<SearchResultDTO.TaskSearchItem> queryOaTasks(String like) {
        String sql = "SELECT id, task_no, title, description, task_type, status, priority, create_by, create_time " +
            "FROM fe_oa_task WHERE del_flag = '0' AND " +
            "(task_no ILIKE ? OR title ILIKE ? OR description ILIKE ?) " +
            "ORDER BY create_time DESC LIMIT ?";
        try {
            return tenantQuery(sql,
                (rs, rowNum) -> new SearchResultDTO.TaskSearchItem(
                    rs.getLong("id"),
                    safeText(rs.getString("task_no")),
                    safeText(rs.getString("title")),
                    truncate(safeText(rs.getString("description")), 200),
                    safeText(rs.getString("task_type")),
                    safeText(rs.getString("status")),
                    safeText(rs.getString("priority")),
                    safeText(rs.getString("create_by")),
                    formatTimestamp(rs.getTimestamp("create_time"))
                ), like, like, like, DEFAULT_RESULT_LIMIT);
        } catch (Exception e) {
            log.warn("搜索fe_oa_task失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    private List<SearchResultDTO.TaskSearchItem> queryCollabTasks(String like) {
        String sql = "SELECT id, task_no, title, description, type, status, priority, create_by, create_time " +
            "FROM collab_task WHERE del_flag = 0 AND " +
            "(task_no ILIKE ? OR title ILIKE ? OR description ILIKE ?) " +
            "ORDER BY create_time DESC LIMIT ?";
        try {
            return tenantQuery(sql,
                (rs, rowNum) -> new SearchResultDTO.TaskSearchItem(
                    rs.getLong("id"),
                    safeText(rs.getString("task_no")),
                    safeText(rs.getString("title")),
                    truncate(safeText(rs.getString("description")), 200),
                    safeText(rs.getString("type")),
                    safeText(rs.getString("status")),
                    rs.getInt("priority") != 0 ? String.valueOf(rs.getInt("priority")) : "",
                    safeText(rs.getString("create_by")),
                    formatTimestamp(rs.getTimestamp("create_time"))
                ), like, like, like, DEFAULT_RESULT_LIMIT);
        } catch (Exception e) {
            log.warn("搜索collab_task失败: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    // ==================== 会议搜索 ====================

    private List<SearchResultDTO.MeetingSearchItem> searchMeetings(String searchType, String like) {
        if (!"all".equals(searchType) && !"meeting".equals(searchType)) {
            return Collections.emptyList();
        }
        List<SearchResultDTO.MeetingSearchItem> result = new ArrayList<>();

        String sql = "SELECT id, meeting_no, meeting_title, content, meeting_type, host_name, status, start_time, create_time " +
            "FROM fe_oa_meeting WHERE del_flag = '0' AND " +
            "(meeting_no ILIKE ? OR meeting_title ILIKE ? OR content ILIKE ?) " +
            "ORDER BY create_time DESC LIMIT ?";
        try {
            result.addAll(tenantQuery(sql,
                (rs, rowNum) -> new SearchResultDTO.MeetingSearchItem(
                    rs.getLong("id"),
                    safeText(rs.getString("meeting_no")),
                    safeText(rs.getString("meeting_title")),
                    truncate(safeText(rs.getString("content")), 200),
                    safeText(rs.getString("meeting_type")),
                    safeText(rs.getString("host_name")),
                    safeText(rs.getString("status")),
                    formatTimestamp(rs.getTimestamp("start_time")),
                    formatTimestamp(rs.getTimestamp("create_time"))
                ), like, like, like, DEFAULT_RESULT_LIMIT));
        } catch (Exception e) {
            log.warn("搜索fe_oa_meeting失败: {}", e.getMessage());
        }

        String sql2 = "SELECT id, meeting_title, content, host_user_name, status, meeting_time, create_time " +
            "FROM fe_oa_meeting_minutes WHERE del_flag = '0' AND " +
            "(meeting_title ILIKE ? OR content ILIKE ?) " +
            "ORDER BY create_time DESC LIMIT ?";
        try {
            result.addAll(tenantQuery(sql2,
                (rs, rowNum) -> new SearchResultDTO.MeetingSearchItem(
                    rs.getLong("id"),
                    "",
                    safeText(rs.getString("meeting_title")),
                    truncate(safeText(rs.getString("content")), 200),
                    "minutes",
                    safeText(rs.getString("host_user_name")),
                    safeText(rs.getString("status")),
                    formatTimestamp(rs.getTimestamp("meeting_time")),
                    formatTimestamp(rs.getTimestamp("create_time"))
                ), like, like, DEFAULT_RESULT_LIMIT));
        } catch (Exception e) {
            log.warn("搜索fe_oa_meeting_minutes失败: {}", e.getMessage());
        }

        return result.size() > DEFAULT_RESULT_LIMIT ? result.subList(0, DEFAULT_RESULT_LIMIT) : result;
    }

    // ==================== 项目搜索 ====================

    private List<SearchResultDTO.ProjectSearchItem> searchProjects(String searchType, String like) {
        if (!"all".equals(searchType) && !"project".equals(searchType)) {
            return Collections.emptyList();
        }

        String sql = "SELECT id, project_no, project_name, description, project_type, status, manager_id, progress, create_time " +
            "FROM fe_oa_project WHERE del_flag = '0' AND " +
            "(project_no ILIKE ? OR project_name ILIKE ? OR description ILIKE ?) " +
            "ORDER BY create_time DESC LIMIT ?";
        try {
            return tenantQuery(sql,
                (rs, rowNum) -> new SearchResultDTO.ProjectSearchItem(
                    rs.getLong("id"),
                    safeText(rs.getString("project_no")),
                    safeText(rs.getString("project_name")),
                    truncate(safeText(rs.getString("description")), 200),
                    safeText(rs.getString("project_type")),
                    safeText(rs.getString("status")),
                    safeText(rs.getString("manager_id")),
                    rs.getInt("progress"),
                    formatTimestamp(rs.getTimestamp("create_time"))
                ), like, like, like, DEFAULT_RESULT_LIMIT);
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
        List<SearchResultDTO.FileSearchItem> result = new ArrayList<>();

        String sql = "SELECT id, file_name, file_path, file_type, file_suffix, file_size, description, create_by, create_time " +
            "FROM fe_file_manager WHERE del_flag = '0' AND " +
            "(file_name ILIKE ? OR description ILIKE ?) " +
            "ORDER BY create_time DESC LIMIT ?";
        try {
            result.addAll(tenantQuery(sql,
                (rs, rowNum) -> new SearchResultDTO.FileSearchItem(
                    rs.getLong("id"),
                    safeText(rs.getString("file_name")),
                    safeText(rs.getString("file_path")),
                    safeText(rs.getString("file_type")),
                    safeText(rs.getString("file_suffix")),
                    rs.getLong("file_size"),
                    safeText(rs.getString("description")),
                    safeText(rs.getString("create_by")),
                    formatTimestamp(rs.getTimestamp("create_time"))
                ), like, like, DEFAULT_RESULT_LIMIT));
        } catch (Exception e) {
            log.warn("搜索fe_file_manager失败: {}", e.getMessage());
        }

        String sql2 = "SELECT oss_id, file_name, original_name, file_suffix, file_size, url, service, create_by, create_time " +
            "FROM sys_oss WHERE del_flag = '0' AND " +
            "(file_name ILIKE ? OR original_name ILIKE ?) " +
            "ORDER BY create_time DESC LIMIT ?";
        try {
            result.addAll(tenantQuery(sql2,
                (rs, rowNum) -> new SearchResultDTO.FileSearchItem(
                    rs.getLong("oss_id"),
                    safeText(rs.getString("original_name")),
                    safeText(rs.getString("url")),
                    safeText(rs.getString("service")),
                    safeText(rs.getString("file_suffix")),
                    rs.getLong("file_size"),
                    "",
                    safeText(rs.getString("create_by")),
                    formatTimestamp(rs.getTimestamp("create_time"))
                ), like, like, DEFAULT_RESULT_LIMIT));
        } catch (Exception e) {
            log.warn("搜索sys_oss失败: {}", e.getMessage());
        }

        return result.size() > DEFAULT_RESULT_LIMIT ? result.subList(0, DEFAULT_RESULT_LIMIT) : result;
    }

    // ==================== 用户搜索 ====================

    private List<SearchResultDTO.UserSearchItem> searchUsers(String searchType, String like) {
        if (!"all".equals(searchType) && !"user".equals(searchType)) {
            return Collections.emptyList();
        }

        String sql = "SELECT user_id, user_name, nick_name, email, phonenumber, dept_id, status " +
            "FROM sys_user WHERE del_flag = '0' AND " +
            "(user_name ILIKE ? OR nick_name ILIKE ? OR email ILIKE ? OR phonenumber ILIKE ?) " +
            "ORDER BY user_id LIMIT ?";
        try {
            return tenantQuery(sql,
                (rs, rowNum) -> new SearchResultDTO.UserSearchItem(
                    rs.getLong("user_id"),
                    safeText(rs.getString("user_name")),
                    safeText(rs.getString("nick_name")),
                    safeText(rs.getString("email")),
                    safeText(rs.getString("phonenumber")),
                    rs.getLong("dept_id") != 0 ? String.valueOf(rs.getLong("dept_id")) : "",
                    safeText(rs.getString("status"))
                ), like, like, like, like, DEFAULT_RESULT_LIMIT);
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

        String sql = "SELECT id, form_id, form_name, description, category_id, market_status, create_by, create_time " +
            "FROM fe_form_market WHERE del_flag = 0 AND " +
            "(form_name ILIKE ? OR description ILIKE ?) " +
            "ORDER BY create_time DESC LIMIT ?";
        try {
            return tenantQuery(sql,
                (rs, rowNum) -> new SearchResultDTO.FormSearchItem(
                    rs.getLong("id"),
                    safeText(rs.getString("form_id")),
                    safeText(rs.getString("form_name")),
                    truncate(safeText(rs.getString("description")), 200),
                    safeText(rs.getString("category_id")),
                    safeText(rs.getString("market_status")),
                    safeText(rs.getString("create_by")),
                    formatTimestamp(rs.getTimestamp("create_time"))
                ), like, like, DEFAULT_RESULT_LIMIT);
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
            "ORDER BY create_time DESC LIMIT ?";
        try {
            return tenantQuery(sql,
                (rs, rowNum) -> new SearchResultDTO.NoteSearchItem(
                    rs.getLong("id"),
                    safeText(rs.getString("title")),
                    truncate(safeText(rs.getString("content")), 200),
                    safeText(rs.getString("summary")),
                    safeText(rs.getString("category")),
                    safeText(rs.getString("create_by")),
                    formatTimestamp(rs.getTimestamp("create_time"))
                ), like, like, like, DEFAULT_RESULT_LIMIT);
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

        String sql = "SELECT id, contract_no, contract_name, contract_type, party_a, party_b, status, create_time " +
            "FROM fe_oa_contract WHERE del_flag = '0' AND " +
            "(contract_no ILIKE ? OR contract_name ILIKE ? OR party_a ILIKE ? OR party_b ILIKE ?) " +
            "ORDER BY create_time DESC LIMIT ?";
        try {
            return tenantQuery(sql,
                (rs, rowNum) -> new SearchResultDTO.ContractSearchItem(
                    rs.getLong("id"),
                    safeText(rs.getString("contract_no")),
                    safeText(rs.getString("contract_name")),
                    safeText(rs.getString("contract_type")),
                    safeText(rs.getString("party_a")),
                    safeText(rs.getString("party_b")),
                    safeText(rs.getString("status")),
                    formatTimestamp(rs.getTimestamp("create_time"))
                ), like, like, like, like, DEFAULT_RESULT_LIMIT);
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

        // fe_oa_notice（通知消息表）
        String sql = "SELECT id, content, create_by, create_time " +
            "FROM fe_oa_notice WHERE del_flag = '0' AND content ILIKE ? " +
            "ORDER BY create_time DESC LIMIT ?";
        try {
            result.addAll(tenantQuery(sql,
                (rs, rowNum) -> new SearchResultDTO.NoticeSearchItem(
                    rs.getLong("id"),
                    "通知消息",
                    truncate(safeText(rs.getString("content")), 200),
                    "oa_notice",
                    "",
                    safeText(rs.getString("create_by")),
                    formatTimestamp(rs.getTimestamp("create_time"))
                ), like, DEFAULT_RESULT_LIMIT));
        } catch (Exception e) {
            log.warn("搜索fe_oa_notice失败: {}", e.getMessage());
        }

        // info_notice（信息公告表）
        String sql2 = "SELECT id, title, content, type, create_by, create_time " +
            "FROM info_notice WHERE del_flag = '0' AND " +
            "(title ILIKE ? OR content ILIKE ?) " +
            "ORDER BY create_time DESC LIMIT ?";
        try {
            result.addAll(tenantQuery(sql2,
                (rs, rowNum) -> new SearchResultDTO.NoticeSearchItem(
                    rs.getLong("id"),
                    safeText(rs.getString("title")),
                    truncate(safeText(rs.getString("content")), 200),
                    safeText(rs.getString("type")),
                    "",
                    safeText(rs.getString("create_by")),
                    formatTimestamp(rs.getTimestamp("create_time"))
                ), like, like, DEFAULT_RESULT_LIMIT));
        } catch (Exception e) {
            log.warn("搜索info_notice失败: {}", e.getMessage());
        }

        // sys_notice（系统公告表）
        String sql3 = "SELECT notice_id, notice_title, notice_content, notice_type, status, create_by, create_time " +
            "FROM sys_notice WHERE " +
            "(notice_title ILIKE ? OR notice_content ILIKE ?) " +
            "ORDER BY create_time DESC LIMIT ?";
        try {
            result.addAll(tenantQuery(sql3,
                (rs, rowNum) -> new SearchResultDTO.NoticeSearchItem(
                    rs.getLong("notice_id"),
                    safeText(rs.getString("notice_title")),
                    truncate(safeText(rs.getString("notice_content")), 200),
                    safeText(rs.getString("notice_type")),
                    safeText(rs.getString("status")),
                    rs.getLong("create_by") != 0 ? String.valueOf(rs.getLong("create_by")) : "",
                    formatTimestamp(rs.getTimestamp("create_time"))
                ), like, like, DEFAULT_RESULT_LIMIT));
        } catch (Exception e) {
            log.warn("搜索sys_notice失败: {}", e.getMessage());
        }

        return result.size() > DEFAULT_RESULT_LIMIT ? result.subList(0, DEFAULT_RESULT_LIMIT) : result;
    }

    // ==================== 社区搜索 ====================

    private List<SearchResultDTO.CommunitySearchItem> searchCommunities(String searchType, String like) {
        if (!"all".equals(searchType) && !"community".equals(searchType)) {
            return Collections.emptyList();
        }
        List<SearchResultDTO.CommunitySearchItem> result = new ArrayList<>();

        // 社区问答
        String sql = "SELECT id, title, content, user_name, view_count, create_time " +
            "FROM community_question WHERE del_flag = '0' AND " +
            "(title ILIKE ? OR content ILIKE ?) " +
            "ORDER BY create_time DESC LIMIT ?";
        try {
            result.addAll(tenantQuery(sql,
                (rs, rowNum) -> new SearchResultDTO.CommunitySearchItem(
                    rs.getLong("id"),
                    safeText(rs.getString("title")),
                    truncate(safeText(rs.getString("content")), 200),
                    "question",
                    safeText(rs.getString("user_name")),
                    rs.getInt("view_count"),
                    formatTimestamp(rs.getTimestamp("create_time"))
                ), like, like, DEFAULT_RESULT_LIMIT));
        } catch (Exception e) {
            log.warn("搜索community_question失败: {}", e.getMessage());
        }

        // 社区微博
        String sql2 = "SELECT id, content, user_name, read_count, create_time " +
            "FROM community_weibo WHERE del_flag = '0' AND content ILIKE ? " +
            "ORDER BY create_time DESC LIMIT ?";
        try {
            result.addAll(tenantQuery(sql2,
                (rs, rowNum) -> new SearchResultDTO.CommunitySearchItem(
                    rs.getLong("id"),
                    truncate(safeText(rs.getString("content")), 100),
                    truncate(safeText(rs.getString("content")), 200),
                    "weibo",
                    safeText(rs.getString("user_name")),
                    rs.getInt("read_count"),
                    formatTimestamp(rs.getTimestamp("create_time"))
                ), like, DEFAULT_RESULT_LIMIT));
        } catch (Exception e) {
            log.warn("搜索community_weibo失败: {}", e.getMessage());
        }

        return result.size() > DEFAULT_RESULT_LIMIT ? result.subList(0, DEFAULT_RESULT_LIMIT) : result;
    }

    // ==================== 工具方法 ====================

    /**
     * 20261018-chenweihua-安全整改（H-7）：本类全部搜索查询走 JdbcTemplate，
     * 而 TenantLineInnerInterceptor 只改写 SqlSession 语句，两者互不相干 —— 修复前
     * 18 处查询全无租户谓词，任意登录用户可跨租户检索项目、会议纪要、合同、用户等。
     *
     * <p>在此统一前置 {@code tenant_id = ?} 并把租户值绑为首个参数，
     * 参数与占位符的对齐由构造保证，不依赖各调用点手工维护顺序。
     * 租户取自 TenantHelper，与 MP 拦截器同一份上下文，避免口径分叉。
     * 被检索的 18 张表经 schema 基线核对均含 tenant_id 列。</p>
     */
    private static final Pattern WHERE_PATTERN = Pattern.compile("(?i)\\bWHERE\\b");

    private <T> List<T> tenantQuery(String sql, RowMapper<T> rowMapper, Object... args) {
        if (!WHERE_PATTERN.matcher(sql).find()) {
            // 无 WHERE 时无法安全前置租户条件，宁可失败也不能退化成全表裸查
            throw new ServiceException("搜索查询缺少 WHERE 条件，无法施加租户隔离");
        }
        String scopedSql = WHERE_PATTERN.matcher(sql)
            .replaceFirst("WHERE tenant_id = ? AND ");
        Object[] scopedArgs = new Object[args.length + 1];
        scopedArgs[0] = TenantHelper.getTenantIdOrDefault();
        System.arraycopy(args, 0, scopedArgs, 1, args.length);
        return jdbcTemplate.query(scopedSql, rowMapper, scopedArgs);
    }

    private String normalizeSearchType(String searchType) {
        if (searchType == null || searchType.isBlank()) {
            return "all";
        }
        String normalized = searchType.trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "workflow", "document", "task", "meeting", "project",
                 "file", "user", "form", "note", "contract", "notice",
                 "community", "all" -> normalized;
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

    private String formatDateTime(LocalDateTime value) {
        return value == null ? "" : value.format(DATE_TIME_FORMATTER);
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
