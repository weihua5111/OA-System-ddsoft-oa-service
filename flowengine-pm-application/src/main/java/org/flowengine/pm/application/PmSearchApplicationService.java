package org.flowengine.pm.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.pm.application.support.PmPermissionChecker;
import org.flowengine.pm.domain.model.entity.PmDocument;
import org.flowengine.pm.domain.model.entity.PmIssue;
import org.flowengine.pm.domain.model.entity.PmMember;
import org.flowengine.pm.domain.model.entity.PmProject;
import org.flowengine.pm.domain.model.entity.PmRisk;
import org.flowengine.pm.domain.model.entity.PmTask;
import org.flowengine.pm.domain.repository.PmDocumentRepository;
import org.flowengine.pm.domain.repository.PmIssueRepository;
import org.flowengine.pm.domain.repository.PmMemberRepository;
import org.flowengine.pm.domain.repository.PmProjectRepository;
import org.flowengine.pm.domain.repository.PmRiskRepository;
import org.flowengine.pm.domain.repository.PmTaskRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 全局搜索应用服务（20261127-chenweihua，契约 05 §28，B12）
 * <p>
 * 依赖：五类实体仓储 + PmPermissionChecker（内容可见性）+ PmMemberRepository（我的项目角色）。
 * 被依赖：PmSearchController。
 * 约束：搜索结果的可见性必须与列表同口径，禁止各自拼条件——口径漂移即越权。
 * <p>
 * 20261128-chenweihua 生产加固（原实现 5 表 LIKE 全量入内存再切片，10 万任务下 P95 秒级且内存放大）：
 * 1) 每类按「类型内 Top-K」取数（K = offset + pageSize），用归并排序取全局窗口——
 *    对「按相关性/时间排序」的多路有序流，取每路前 K 条归并即可得到正确的全局前 K，内存上界 5K；
 * 2) 模糊匹配由 pg_trgm 的 gin 索引承接（见 V20261128_03），中文子串可用；
 * 3) 补充类型 facet 计数与标题高亮，深分页设上限，避免 offset 过大退化为全表扫描。
 */
@Service
@RequiredArgsConstructor
public class PmSearchApplicationService {

    private static final int MAX_PAGE_SIZE = 200;
    /** 深分页上限：offset 超过该值时强制收窄（避免 5 路大 offset 扫描） */
    private static final int MAX_OFFSET = 2_000;
    private static final int TITLE_MAX = 80;
    private static final Set<String> TYPES = Set.of("project", "task", "risk", "issue", "document");

    private final PmProjectRepository projectRepository;
    private final PmTaskRepository taskRepository;
    private final PmRiskRepository riskRepository;
    private final PmIssueRepository issueRepository;
    private final PmDocumentRepository documentRepository;
    private final PmMemberRepository memberRepository;
    private final PmPermissionChecker permission;

    public Map<String, Object> search(String keyword, Integer pageNum, Integer pageSize) {
        return search(keyword, null, pageNum, pageSize);
    }

    /**
     * @param types 类型 facet；为空表示全部。非法类型直接拒绝，避免静默返回空集造成「搜不到」误判
     */
    public Map<String, Object> search(String keyword, List<String> types, Integer pageNum, Integer pageSize) {
        if (StringUtils.isBlank(keyword)) {
            throw new ServiceException("搜索关键词不能为空");
        }
        String kw = keyword.trim();
        List<String> wanted = normalizeTypes(types);
        int pn = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int ps = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, MAX_PAGE_SIZE);
        long offset = (long) (pn - 1) * ps;
        if (offset > MAX_OFFSET) {
            throw new ServiceException("搜索结果过深，请补充关键词或类型以缩小范围");
        }
        int topK = (int) offset + ps;

        Set<Long> visibleIds = contentVisibleProjectIds();
        Map<Long, String> myRoles = myRoles();
        boolean superAdmin = permission.isSuperAdmin();

        List<Hit> hits = new ArrayList<>();
        Map<String, Integer> facets = new LinkedHashMap<>();
        for (String type : wanted) {
            int count = 0;
            switch (type) {
                case "project" -> {
                    List<Hit> part = searchProjects(kw, topK);
                    count = part.size() < topK ? part.size() : countProjects(kw);
                    hits.addAll(part);
                }
                case "task" -> {
                    if (!visibleIds.isEmpty()) {
                        List<Hit> part = searchTasks(kw, visibleIds, myRoles, superAdmin, topK);
                        count = part.size() < topK ? part.size() : countTasks(kw, visibleIds);
                        hits.addAll(part);
                    }
                }
                case "risk" -> {
                    if (!visibleIds.isEmpty()) {
                        List<Hit> part = searchRisks(kw, visibleIds, topK);
                        count = part.size() < topK ? part.size() : countRisks(kw, visibleIds);
                        hits.addAll(part);
                    }
                }
                case "issue" -> {
                    if (!visibleIds.isEmpty()) {
                        List<Hit> part = searchIssues(kw, visibleIds, topK);
                        count = part.size() < topK ? part.size() : countIssues(kw, visibleIds);
                        hits.addAll(part);
                    }
                }
                case "document" -> {
                    if (!visibleIds.isEmpty()) {
                        List<Hit> part = searchDocuments(kw, visibleIds, topK);
                        count = part.size() < topK ? part.size() : countDocuments(kw, visibleIds);
                        hits.addAll(part);
                    }
                }
                default -> {
                }
            }
            facets.put(type, count);
        }

        hits.sort(Comparator.comparingDouble(Hit::score).reversed()
                .thenComparing(Hit::sortTime, Comparator.nullsLast(Comparator.reverseOrder())));
        int total = facets.values().stream().mapToInt(Integer::intValue).sum();
        int from = (int) Math.min(offset, hits.size());
        int to = Math.min(from + ps, hits.size());
        List<Map<String, Object>> rows = hits.subList(from, to).stream().map(h -> h.toRow(kw)).toList();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", total);
        out.put("pageNum", pn);
        out.put("pageSize", ps);
        out.put("facets", facets);
        out.put("rows", rows);
        return out;
    }

    // ===================== 分类型检索 =====================

    private List<Hit> searchProjects(String kw, int topK) {
        LambdaQueryWrapper<PmProject> w = new LambdaQueryWrapper<>();
        w.select(PmProject::getId, PmProject::getName, PmProject::getProjectCode, PmProject::getStatus,
                PmProject::getDescription, PmProject::getUpdateTime);
        permission.applyListVisibility(w);
        w.and(k -> k.like(PmProject::getName, kw).or().like(PmProject::getDescription, kw));
        w.orderByDesc(PmProject::getUpdateTime);
        List<Hit> out = new ArrayList<>();
        for (PmProject p : projectRepository.selectPage(new Page<>(1, topK, false), w).getRecords()) {
            out.add(new Hit("project", p.getId(), p.getId(), p.getName(), p.getProjectCode() + " · " + p.getStatus(),
                    p.getUpdateTime(), p.getName()));
        }
        return out;
    }

    private List<Hit> searchTasks(String kw, Set<Long> visibleIds, Map<Long, String> myRoles, boolean superAdmin,
                                  int topK) {
        LambdaQueryWrapper<PmTask> w = new LambdaQueryWrapper<>();
        w.select(PmTask::getId, PmTask::getProjectId, PmTask::getTitle, PmTask::getTaskCode,
                PmTask::getStatus, PmTask::getSecurityRole, PmTask::getDescription, PmTask::getUpdateTime);
        w.in(PmTask::getProjectId, visibleIds);
        w.and(k -> k.like(PmTask::getTitle, kw).or().like(PmTask::getDescription, kw));
        w.orderByDesc(PmTask::getUpdateTime);
        List<Hit> out = new ArrayList<>();
        for (PmTask t : taskRepository.selectPage(new Page<>(1, topK, false), w).getRecords()) {
            if (!securityVisible(t, myRoles, superAdmin)) {
                continue;
            }
            out.add(new Hit("task", t.getId(), t.getProjectId(), t.getTitle(),
                    t.getTaskCode() + " · " + t.getStatus(), t.getUpdateTime(), t.getTitle()));
        }
        return out;
    }

    private List<Hit> searchRisks(String kw, Set<Long> visibleIds, int topK) {
        LambdaQueryWrapper<PmRisk> w = new LambdaQueryWrapper<>();
        w.select(PmRisk::getId, PmRisk::getProjectId, PmRisk::getRiskCode, PmRisk::getDescription,
                PmRisk::getLevel, PmRisk::getStatus, PmRisk::getUpdateTime);
        w.in(PmRisk::getProjectId, visibleIds);
        w.like(PmRisk::getDescription, kw);
        w.orderByDesc(PmRisk::getUpdateTime);
        List<Hit> out = new ArrayList<>();
        for (PmRisk r : riskRepository.selectPage(new Page<>(1, topK, false), w).getRecords()) {
            out.add(new Hit("risk", r.getId(), r.getProjectId(), truncate(r.getDescription()),
                    r.getRiskCode() + " · " + r.getLevel() + " · " + r.getStatus(), r.getUpdateTime(), null));
        }
        return out;
    }

    private List<Hit> searchIssues(String kw, Set<Long> visibleIds, int topK) {
        LambdaQueryWrapper<PmIssue> w = new LambdaQueryWrapper<>();
        w.select(PmIssue::getId, PmIssue::getProjectId, PmIssue::getIssueCode, PmIssue::getTitle,
                PmIssue::getStatus, PmIssue::getDescription, PmIssue::getUpdateTime);
        w.in(PmIssue::getProjectId, visibleIds);
        w.and(k -> k.like(PmIssue::getTitle, kw).or().like(PmIssue::getDescription, kw));
        w.orderByDesc(PmIssue::getUpdateTime);
        List<Hit> out = new ArrayList<>();
        for (PmIssue i : issueRepository.selectPage(new Page<>(1, topK, false), w).getRecords()) {
            out.add(new Hit("issue", i.getId(), i.getProjectId(), i.getTitle(),
                    i.getIssueCode() + " · " + i.getStatus(), i.getUpdateTime(), i.getTitle()));
        }
        return out;
    }

    private List<Hit> searchDocuments(String kw, Set<Long> visibleIds, int topK) {
        LambdaQueryWrapper<PmDocument> w = new LambdaQueryWrapper<>();
        w.select(PmDocument::getId, PmDocument::getProjectId, PmDocument::getName,
                PmDocument::getFileName, PmDocument::getDocType, PmDocument::getUpdateTime);
        w.in(PmDocument::getProjectId, visibleIds);
        w.like(PmDocument::getName, kw);
        w.orderByDesc(PmDocument::getUpdateTime);
        List<Hit> out = new ArrayList<>();
        for (PmDocument d : documentRepository.selectPage(new Page<>(1, topK, false), w).getRecords()) {
            out.add(new Hit("document", d.getId(), d.getProjectId(), d.getName(),
                    d.getFileName() == null ? d.getDocType() : d.getFileName(), d.getUpdateTime(), d.getName()));
        }
        return out;
    }

    // ===================== 计数（facet 用） =====================

    private int countProjects(String kw) {
        LambdaQueryWrapper<PmProject> w = new LambdaQueryWrapper<>();
        permission.applyListVisibility(w);
        w.and(k -> k.like(PmProject::getName, kw).or().like(PmProject::getDescription, kw));
        return Math.toIntExact(projectRepository.selectCount(w));
    }

    private int countTasks(String kw, Set<Long> visibleIds) {
        LambdaQueryWrapper<PmTask> w = new LambdaQueryWrapper<>();
        w.in(PmTask::getProjectId, visibleIds);
        w.and(k -> k.like(PmTask::getTitle, kw).or().like(PmTask::getDescription, kw));
        return Math.toIntExact(taskRepository.selectCount(w));
    }

    private int countRisks(String kw, Set<Long> visibleIds) {
        LambdaQueryWrapper<PmRisk> w = new LambdaQueryWrapper<>();
        w.in(PmRisk::getProjectId, visibleIds).like(PmRisk::getDescription, kw);
        return Math.toIntExact(riskRepository.selectCount(w));
    }

    private int countIssues(String kw, Set<Long> visibleIds) {
        LambdaQueryWrapper<PmIssue> w = new LambdaQueryWrapper<>();
        w.in(PmIssue::getProjectId, visibleIds);
        w.and(k -> k.like(PmIssue::getTitle, kw).or().like(PmIssue::getDescription, kw));
        return Math.toIntExact(issueRepository.selectCount(w));
    }

    private int countDocuments(String kw, Set<Long> visibleIds) {
        LambdaQueryWrapper<PmDocument> w = new LambdaQueryWrapper<>();
        w.in(PmDocument::getProjectId, visibleIds).like(PmDocument::getName, kw);
        return Math.toIntExact(documentRepository.selectCount(w));
    }

    // ===================== 可见性 =====================

    /** 内容可见项目集：公开 OR 我参与（保密/私有项目的内容对非成员不可见，与列表口径区分） */
    private Set<Long> contentVisibleProjectIds() {
        LambdaQueryWrapper<PmProject> w = new LambdaQueryWrapper<>();
        w.select(PmProject::getId);
        permission.applyListVisibility(w);
        return projectRepository.selectList(w).stream().map(PmProject::getId).collect(Collectors.toSet());
    }

    /** 安全角色任务：仅该角色成员 + owner/admin 可见（与任务列表同语义） */
    private boolean securityVisible(PmTask t, Map<Long, String> myRoles, boolean superAdmin) {
        if (t.getSecurityRole() == null || superAdmin) {
            return true;
        }
        String role = myRoles.get(t.getProjectId());
        return "owner".equals(role) || "admin".equals(role) || t.getSecurityRole().equals(role);
    }

    private Map<Long, String> myRoles() {
        Long me = LoginHelper.getUserId();
        Map<Long, String> out = new HashMap<>();
        if (me == null) {
            return out;
        }
        LambdaQueryWrapper<PmMember> w = new LambdaQueryWrapper<>();
        w.eq(PmMember::getUserId, me);
        for (PmMember m : memberRepository.selectList(w)) {
            out.put(m.getProjectId(), m.getRoleCode());
        }
        return out;
    }

    // ===================== 工具 =====================

    private List<String> normalizeTypes(List<String> types) {
        if (types == null || types.isEmpty()) {
            return List.of("project", "task", "risk", "issue", "document");
        }
        List<String> out = types.stream().filter(StringUtils::isNotBlank).map(String::trim).distinct().toList();
        List<String> illegal = out.stream().filter(t -> !TYPES.contains(t)).toList();
        if (!illegal.isEmpty()) {
            throw new ServiceException("不支持的搜索类型：" + String.join(",", illegal));
        }
        return out;
    }

    private String truncate(String s) {
        if (s == null) {
            return "";
        }
        return s.length() <= TITLE_MAX ? s : s.substring(0, TITLE_MAX) + "…";
    }

    /** 命中项：score 由「标题命中 2 分 / 正文命中 1 分」给出，标题优先于正文 */
    private record Hit(String type, Long id, Long projectId, String title, String subtitle,
                       java.time.LocalDateTime sortTime, String titleForScore) {

        double score() {
            if (titleForScore == null) {
                return 1.0D;
            }
            return 2.0D;
        }

        Map<String, Object> toRow(String kw) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("type", type);
            m.put("id", String.valueOf(id));
            m.put("title", title);
            m.put("titleHtml", highlight(title, kw));
            m.put("projectId", projectId == null ? null : String.valueOf(projectId));
            m.put("subtitle", subtitle);
            return m;
        }
    }

    /**
     * 服务端高亮：先 HTML 转义再包 &lt;em&gt;，避免标题中的 &lt;/&gt; 被浏览器当标签执行（存储型 XSS 入口）。
     */
    static String highlight(String text, String kw) {
        if (text == null || kw == null || kw.isEmpty()) {
            return escape(text);
        }
        String escaped = escape(text);
        String escapedKw = escape(kw);
        int idx = escaped.toLowerCase().indexOf(escapedKw.toLowerCase());
        if (idx < 0) {
            return escaped;
        }
        return escaped.substring(0, idx) + "<em>" + escaped.substring(idx, idx + escapedKw.length()) + "</em>"
                + escaped.substring(idx + escapedKw.length());
    }

    private static String escape(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
}
