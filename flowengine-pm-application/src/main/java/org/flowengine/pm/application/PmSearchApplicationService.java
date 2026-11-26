package org.flowengine.pm.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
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
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 全局搜索应用服务（20261127-chenweihua，契约 05 §28，B12）
 * <p>
 * 跨 project/task/risk/issue/document 五类 like 命中；可见性与列表同口径：
 * 项目公开或我参与（applyListVisibility），子对象限定在可见项目集内；
 * 任务再叠安全角色过滤（照 PmTaskApplicationService.applySecurityFilter 语义，跨项目按我的角色逐条判）。
 * 五类合并后内存分页——跨表 union 无法单库分页，命中集经关键词收敛后可控。
 */
@Service
@RequiredArgsConstructor
public class PmSearchApplicationService {

    private static final int MAX_PAGE_SIZE = 1000;
    private static final int TITLE_MAX = 80;

    private final PmProjectRepository projectRepository;
    private final PmTaskRepository taskRepository;
    private final PmRiskRepository riskRepository;
    private final PmIssueRepository issueRepository;
    private final PmDocumentRepository documentRepository;
    private final PmMemberRepository memberRepository;
    private final PmPermissionChecker permission;

    public Map<String, Object> search(String keyword, Integer pageNum, Integer pageSize) {
        if (StringUtils.isBlank(keyword)) {
            throw new ServiceException("搜索关键词不能为空");
        }
        String kw = keyword.trim();
        int pn = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int ps = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, MAX_PAGE_SIZE);

        // 可见项目全集（公开或我参与；superadmin 全量）
        LambdaQueryWrapper<PmProject> vw = new LambdaQueryWrapper<>();
        vw.select(PmProject::getId);
        permission.applyListVisibility(vw);
        Set<Long> visibleIds = projectRepository.selectList(vw).stream().map(PmProject::getId).collect(Collectors.toSet());

        List<Map<String, Object>> hits = new ArrayList<>();
        LambdaQueryWrapper<PmProject> pw = new LambdaQueryWrapper<>();
        pw.select(PmProject::getId, PmProject::getName, PmProject::getProjectCode, PmProject::getStatus);
        permission.applyListVisibility(pw);
        pw.and(k -> k.like(PmProject::getName, kw).or().like(PmProject::getDescription, kw));
        for (PmProject p : projectRepository.selectList(pw)) {
            hits.add(hit("project", p.getId(), p.getName(), p.getId(), p.getProjectCode() + " · " + p.getStatus()));
        }
        if (!visibleIds.isEmpty()) {
            Map<Long, String> myRoles = myRoles();
            boolean superAdmin = permission.isSuperAdmin();
            LambdaQueryWrapper<PmTask> tw = new LambdaQueryWrapper<>();
            tw.select(PmTask::getId, PmTask::getProjectId, PmTask::getTitle, PmTask::getTaskCode,
                    PmTask::getStatus, PmTask::getSecurityRole);
            tw.in(PmTask::getProjectId, visibleIds);
            tw.and(k -> k.like(PmTask::getTitle, kw).or().like(PmTask::getDescription, kw));
            for (PmTask t : taskRepository.selectList(tw)) {
                if (!securityVisible(t, myRoles, superAdmin)) {
                    continue;
                }
                hits.add(hit("task", t.getId(), t.getTitle(), t.getProjectId(), t.getTaskCode() + " · " + t.getStatus()));
            }
            LambdaQueryWrapper<PmRisk> rw = new LambdaQueryWrapper<>();
            rw.select(PmRisk::getId, PmRisk::getProjectId, PmRisk::getRiskCode, PmRisk::getDescription,
                    PmRisk::getLevel, PmRisk::getStatus);
            rw.in(PmRisk::getProjectId, visibleIds);
            rw.like(PmRisk::getDescription, kw);
            for (PmRisk r : riskRepository.selectList(rw)) {
                hits.add(hit("risk", r.getId(), truncate(r.getDescription()), r.getProjectId(),
                        r.getRiskCode() + " · " + r.getLevel() + " · " + r.getStatus()));
            }
            LambdaQueryWrapper<PmIssue> iw = new LambdaQueryWrapper<>();
            iw.select(PmIssue::getId, PmIssue::getProjectId, PmIssue::getIssueCode, PmIssue::getTitle, PmIssue::getStatus);
            iw.in(PmIssue::getProjectId, visibleIds);
            iw.and(k -> k.like(PmIssue::getTitle, kw).or().like(PmIssue::getDescription, kw));
            for (PmIssue i : issueRepository.selectList(iw)) {
                hits.add(hit("issue", i.getId(), i.getTitle(), i.getProjectId(), i.getIssueCode() + " · " + i.getStatus()));
            }
            LambdaQueryWrapper<PmDocument> dw = new LambdaQueryWrapper<>();
            dw.select(PmDocument::getId, PmDocument::getProjectId, PmDocument::getName,
                    PmDocument::getFileName, PmDocument::getDocType);
            dw.in(PmDocument::getProjectId, visibleIds);
            dw.like(PmDocument::getName, kw);
            for (PmDocument d : documentRepository.selectList(dw)) {
                hits.add(hit("document", d.getId(), d.getName(), d.getProjectId(),
                        d.getFileName() == null ? d.getDocType() : d.getFileName()));
            }
        }
        int total = hits.size();
        int from = Math.min((pn - 1) * ps, total);
        int to = Math.min(from + ps, total);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", total);
        out.put("pageNum", pn);
        out.put("pageSize", ps);
        out.put("rows", hits.subList(from, to));
        return out;
    }

    /** 安全角色任务：仅该角色成员 + owner/admin 可见（照 PmTaskApplicationService 语义，跨项目逐条判） */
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

    private Map<String, Object> hit(String type, Long id, String title, Long projectId, String subtitle) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", type);
        m.put("id", String.valueOf(id));
        m.put("title", title);
        m.put("projectId", projectId == null ? null : String.valueOf(projectId));
        m.put("subtitle", subtitle);
        return m;
    }

    private String truncate(String s) {
        if (s == null) {
            return "";
        }
        return s.length() <= TITLE_MAX ? s : s.substring(0, TITLE_MAX) + "…";
    }
}