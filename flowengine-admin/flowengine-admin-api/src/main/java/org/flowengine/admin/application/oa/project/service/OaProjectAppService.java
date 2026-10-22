package org.flowengine.admin.application.oa.project.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import cn.dev33.satoken.stp.StpUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.oa.project.dto.*;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.community.infrastructure.oa.mapper.FeOaProjectMapper;
import org.flowengine.community.infrastructure.oa.mapper.FeOaProjectMemberMapper;
import org.flowengine.community.infrastructure.oa.mapper.FeOaProjectMilestoneMapper;
import org.flowengine.community.infrastructure.oa.persistence.FeOaProjectPO;
import org.flowengine.community.infrastructure.oa.persistence.FeOaProjectMemberPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import org.flowengine.common.core.utils.SnowflakeIdUtils;

/**
 * OA项目应用服务
 *
 * 重构说明：由于现有Repository接口使用领域聚合对象，与当前基于PO对象的设计不匹配
 * 为了保持功能稳定和最小化改动，暂时保留Mapper依赖
 * 这是一个跨模块依赖的特殊情况，需要后续整体架构重构来解决
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class OaProjectAppService {

    // 注意：这是跨模块依赖的特殊情况
    // 现有的flowengine-community Repository接口使用领域聚合对象，与当前PO对象设计不匹配
    // 需要整体架构重构才能完全解决这个跨模块依赖问题
    private final FeOaProjectMapper projectMapper;
    private final FeOaProjectMemberMapper memberMapper;
    private final FeOaProjectMilestoneMapper milestoneMapper;

    private static final String STATUS_NOT_STARTED = "0";
    private static final String STATUS_ONGOING = "1";
    private static final String STATUS_SUSPENDED = "2";
    private static final String STATUS_COMPLETED = "3";
    private static final String STATUS_CANCELLED = "4";
    private static final String ROLE_MEMBER = "member";

    public ProjectListResp listProjects(ProjectQueryDTO query) {
        log.info("查询项目列表: pageNo={}, pageSize={}", query.getPageNo(), query.getPageSize());

        Page<FeOaProjectPO> page = new Page<>(query.getPageNo(), query.getPageSize());
        IPage<FeOaProjectPO> pageResult = projectMapper.selectProjectPage(
                page, query.getKeyword(), query.getStatus(), query.getPrincipal());

        ProjectListResp resp = new ProjectListResp();
        resp.setPageNo(query.getPageNo());
        resp.setPageSize(query.getPageSize());
        resp.setTotal(pageResult.getTotal());

        List<ProjectItemDTO> items = new ArrayList<>();
        for (FeOaProjectPO po : pageResult.getRecords()) {
            ProjectItemDTO item = convertToItemDTO(po);
            item.setMilestoneCount((int) milestoneMapper.countByProjectId(idOf(po.getId())));
            item.setCompletedMilestoneCount((int) milestoneMapper.countCompletedByProjectId(idOf(po.getId())));
            items.add(item);
        }
        resp.setList(items);
        return resp;
    }

    public ProjectDetailDTO getProjectDetail(String id) {
        log.info("获取项目详情: id={}", id);
        checkProjectViewAuth(id);
        FeOaProjectPO po = projectMapper.selectProjectDetailById(SnowflakeIdUtils.parse(id));
        if (po == null) {
            log.warn("项目不存在: id={}", id);
            return null;
        }
        ProjectDetailDTO detail = convertToDetailDTO(po);
        // 填充成员列表
        List<FeOaProjectMemberPO> members = memberMapper.selectByProjectId(id);
        List<ProjectMemberDTO> memberDTOs = new ArrayList<>();
        for (FeOaProjectMemberPO member : members) {
            memberDTOs.add(convertToMemberDTO(member));
        }
        detail.setMembers(memberDTOs);
        return detail;
    }

    public String createProject(ProjectCreateDTO dto) {
        log.info("创建项目: name={}", dto.getName());

        FeOaProjectPO po = new FeOaProjectPO();
        // 20261022-chenweihua：实表主键是 bigint + 雪花 ID，UUID 串写进去会直接报错，所以不再手工赋 id
        po.setProjectNo(generateProjectNo());
        po.setName(dto.getName());
        po.setTitle(dto.getName());
        po.setType(dto.getType());
        po.setStatus(STATUS_NOT_STARTED);
        po.setLabel(dto.getLabel());
        po.setContent(dto.getDescription());
        po.setColor(dto.getColor());
        po.setProgress(0);
        po.setLeaderId(dto.getPrincipal());
        po.setSort(0);
        po.setCreateBy("system");
        po.setCreateTime(LocalDateTime.now());
        po.setDelFlag("0");

        if (StringUtils.hasText(dto.getStartTime())) {
            po.setBeginDate(parseDate(dto.getStartTime()));
        }
        if (StringUtils.hasText(dto.getEndTime())) {
            po.setEndDate(parseDate(dto.getEndTime()));
        }
        if (StringUtils.hasText(dto.getParentId())) {
            po.setParentId(dto.getParentId());
            po.setChildProjectFlag("1");
        }

        projectMapper.insert(po);
        log.info("项目创建成功: id={}", po.getId());
        return idOf(po.getId());
    }

    public void updateProject(String id, ProjectCreateDTO dto) {
        log.info("更新项目: id={}", id);

        FeOaProjectPO po = projectMapper.selectById(SnowflakeIdUtils.parse(id));
        if (po == null) {
            throw new ServiceException("项目不存在");
        }
        checkProjectManageAuth(id);

        if (StringUtils.hasText(dto.getName())) {
            po.setName(dto.getName());
            po.setTitle(dto.getName());
        }
        if (dto.getType() != null) {
            po.setType(dto.getType());
        }
        if (dto.getLabel() != null) {
            po.setLabel(dto.getLabel());
        }
        if (dto.getDescription() != null) {
            po.setContent(dto.getDescription());
        }
        if (dto.getColor() != null) {
            po.setColor(dto.getColor());
        }
        if (dto.getPrincipal() != null) {
            po.setLeaderId(dto.getPrincipal());
        }
        if (StringUtils.hasText(dto.getStartTime())) {
            po.setBeginDate(parseDate(dto.getStartTime()));
        }
        if (StringUtils.hasText(dto.getEndTime())) {
            po.setEndDate(parseDate(dto.getEndTime()));
        }
        po.setUpdateBy("system");
        po.setUpdateTime(LocalDateTime.now());

        projectMapper.updateById(po);
        log.info("项目更新成功: id={}", id);
    }

    public void deleteProject(String id) {
        log.info("删除项目: id={}", id);
        checkProjectManageAuth(id);
        projectMapper.deleteById(SnowflakeIdUtils.parse(id));
        log.info("项目删除成功: id={}", id);
    }

    public void startProject(String id) {
        log.info("启动项目: id={}", id);
        FeOaProjectPO project = projectMapper.selectById(SnowflakeIdUtils.parse(id));
        if (project == null) {
            throw new ServiceException("项目不存在");
        }
        checkProjectManageAuth(id);
        if (!STATUS_NOT_STARTED.equals(project.getStatus()) && !STATUS_SUSPENDED.equals(project.getStatus())) {
            throw new ServiceException("项目状态不允许启动");
        }
        projectMapper.updateProjectStatus(SnowflakeIdUtils.parse(id), STATUS_ONGOING, "system");
        log.info("项目已启动: id={}", id);
    }

    public void suspendProject(String id) {
        log.info("暂停项目: id={}", id);
        FeOaProjectPO project = projectMapper.selectById(SnowflakeIdUtils.parse(id));
        if (project == null) {
            throw new ServiceException("项目不存在");
        }
        checkProjectManageAuth(id);
        if (!STATUS_ONGOING.equals(project.getStatus())) {
            throw new ServiceException("项目状态不允许暂停");
        }
        projectMapper.updateProjectStatus(SnowflakeIdUtils.parse(id), STATUS_SUSPENDED, "system");
        log.info("项目已暂停: id={}", id);
    }

    public void resumeProject(String id) {
        log.info("恢复项目: id={}", id);
        FeOaProjectPO project = projectMapper.selectById(SnowflakeIdUtils.parse(id));
        if (project == null) {
            throw new ServiceException("项目不存在");
        }
        checkProjectManageAuth(id);
        if (!STATUS_SUSPENDED.equals(project.getStatus())) {
            throw new ServiceException("项目状态不允许恢复");
        }
        projectMapper.updateProjectStatus(SnowflakeIdUtils.parse(id), STATUS_ONGOING, "system");
        log.info("项目已恢复: id={}", id);
    }

    public void completeProject(String id) {
        log.info("完成项目: id={}", id);
        FeOaProjectPO project = projectMapper.selectById(SnowflakeIdUtils.parse(id));
        if (project == null) {
            throw new ServiceException("项目不存在");
        }
        checkProjectManageAuth(id);
        projectMapper.updateProjectStatus(SnowflakeIdUtils.parse(id), STATUS_COMPLETED, "system");
        projectMapper.updateProjectProgress(SnowflakeIdUtils.parse(id), 100, "system");
        log.info("项目已完成: id={}", id);
    }

    public ProjectStatisticsDTO getStatistics() {
        log.info("获取项目统计");
        ProjectStatisticsDTO stat = new ProjectStatisticsDTO();
        stat.setTotalCount(projectMapper.countTotal());
        stat.setOngoingCount(projectMapper.countByStatus(STATUS_ONGOING));
        stat.setCompletedCount(projectMapper.countByStatus(STATUS_COMPLETED));
        stat.setSuspendedCount(projectMapper.countByStatus(STATUS_SUSPENDED));
        stat.setCancelledCount(projectMapper.countByStatus(STATUS_CANCELLED));
        stat.setMonthNewCount(projectMapper.countMonthNew());
        stat.setMonthCompletedCount(projectMapper.countMonthCompleted());
        stat.setSoonExpireCount(projectMapper.countSoonExpire());
        stat.setOverdueCount(projectMapper.countOverdue());
        return stat;
    }

    public List<Map<String, String>> getStatusDict() {
        List<Map<String, String>> dict = new ArrayList<>();
        addDictItem(dict, "未开始", STATUS_NOT_STARTED);
        addDictItem(dict, "进行中", STATUS_ONGOING);
        addDictItem(dict, "暂停", STATUS_SUSPENDED);
        addDictItem(dict, "已完成", STATUS_COMPLETED);
        addDictItem(dict, "已取消", STATUS_CANCELLED);
        return dict;
    }

    public List<Map<String, String>> getTypeDict() {
        List<Map<String, String>> dict = new ArrayList<>();
        addDictItem(dict, "内部项目", "internal");
        addDictItem(dict, "外部项目", "external");
        addDictItem(dict, "研发项目", "development");
        addDictItem(dict, "市场项目", "marketing");
        return dict;
    }

    public List<ProjectMemberDTO> listProjectMembers(String projectId) {
        log.info("获取项目成员列表: projectId={}", projectId);
        // 20261018-chenweihua-安全整改（M-5）：成员名单等同项目详情，一并纳入归属校验
        checkProjectViewAuth(projectId);
        List<FeOaProjectMemberPO> members = memberMapper.selectByProjectId(projectId);
        List<ProjectMemberDTO> result = new ArrayList<>();
        for (FeOaProjectMemberPO po : members) {
            result.add(convertToMemberDTO(po));
        }
        return result;
    }

    public String addProjectMember(ProjectMemberCreateDTO dto) {
        log.info("添加项目成员: projectId={}, userId={}", dto.getProjectId(), dto.getUserId());

        // 20261017-安全整改（F-09）：仅项目负责人或持 oa:project:member 权限者可变更成员
        checkProjectManageAuth(dto.getProjectId());

        FeOaProjectMemberPO existMember = memberMapper.selectByProjectAndUser(
                dto.getProjectId(), dto.getUserId());
        if (existMember != null) {
            if ("1".equals(existMember.getIsLeave())) {
                existMember.setIsLeave("0");
                existMember.setRole(dto.getRole());
                existMember.setRoleName(dto.getRoleName());
                existMember.setUpdateBy("system");
                existMember.setUpdateTime(LocalDateTime.now());
                memberMapper.updateById(existMember);
                return idOf(existMember.getId());
            }
            throw new ServiceException("用户已是项目成员");
        }

        FeOaProjectMemberPO member = new FeOaProjectMemberPO();
        // 20261022-chenweihua：实表主键是 bigint + 雪花 ID，UUID 串写进去会直接报错，所以不再手工赋 id
        member.setProjectId(dto.getProjectId());
        member.setUserId(dto.getUserId());
        member.setUserName(dto.getUserName());
        member.setUserImage(dto.getUserImage());
        member.setDeptId(dto.getDeptId());
        member.setDeptName(dto.getDeptName());
        member.setRole(dto.getRole() != null ? dto.getRole() : ROLE_MEMBER);
        member.setRoleName(dto.getRoleName() != null ? dto.getRoleName() : "成员");
        member.setJoinTime(LocalDate.now());
        member.setIsLeave("0");
        member.setSort(0);
        member.setCreateBy("system");
        member.setCreateTime(LocalDateTime.now());
        member.setDelFlag("0");

        memberMapper.insert(member);
        log.info("项目成员添加成功: id={}", member.getId());
        return idOf(member.getId());
    }

    public void removeProjectMember(String projectId, String userId) {
        log.info("移除项目成员: projectId={}, userId={}", projectId, userId);

        // 20261017-安全整改（F-09）：仅项目负责人或持 oa:project:member 权限者可变更成员
        checkProjectManageAuth(projectId);

        FeOaProjectMemberPO member = memberMapper.selectByProjectAndUser(projectId, userId);
        if (member == null) {
            throw new ServiceException("项目成员不存在");
        }
        member.setIsLeave("1");
        member.setUpdateTime(LocalDateTime.now());
        memberMapper.updateById(member);
        log.info("项目成员已移除: id={}", member.getId());
    }

    public void favoriteProject(String id) {
        log.info("收藏项目: id={}", id);
        projectMapper.updateProjectLockFlag(SnowflakeIdUtils.parse(id), "1", "system");
    }

    public void unfavoriteProject(String id) {
        log.info("取消收藏项目: id={}", id);
        projectMapper.updateProjectLockFlag(SnowflakeIdUtils.parse(id), "0", "system");
    }

    public ProjectAnalysisDTO getAnalysisData() {
        log.info("获取项目分析数据");
        ProjectAnalysisDTO analysis = new ProjectAnalysisDTO();
        analysis.setTotalProjects((int) projectMapper.countTotal());
        analysis.setOngoingProjects((int) projectMapper.countByStatus(STATUS_ONGOING));
        analysis.setCompletedProjects((int) projectMapper.countByStatus(STATUS_COMPLETED));
        analysis.setOverdueProjects((int) projectMapper.countOverdue());
        return analysis;
    }

    public ProjectHomeDataDTO getHomeData() {
        log.info("获取首页综合数据");
        ProjectHomeDataDTO homeData = new ProjectHomeDataDTO();
        homeData.setStatistics(getStatistics());
        // TODO: 获取任务、流程、会议统计
        return homeData;
    }

    public List<MemberWorkloadDTO> getMemberWorkload(String projectId) {
        log.info("获取项目成员工作量: projectId={}", projectId);
        List<MemberWorkloadDTO> workloads = new ArrayList<>();
        // TODO: 实现成员工作量统计
        return workloads;
    }

    private String generateProjectNo() {
        return "PRJ" + System.currentTimeMillis();
    }

    /**
     * 校验当前用户是否有权管理指定项目（更新/删除/状态流转/成员变更）：
     * 项目负责人（leaderId == 当前用户）或持有 oa:project:member 权限（PMO/超管按菜单授权）。
     */
    private void checkProjectManageAuth(String projectId) {
        FeOaProjectPO project = projectMapper.selectById(SnowflakeIdUtils.parse(projectId));
        if (project == null) {
            throw new ServiceException("项目不存在");
        }
        String currentUserId = LoginHelper.getUserIdStr();
        if (currentUserId != null && currentUserId.equals(project.getLeaderId())) {
            return;
        }
        if (StpUtil.hasPermission("oa:project:member")) {
            return;
        }
        throw new ServiceException("无权操作该项目");
    }

    /**
     * 20261018-chenweihua-安全整改（M-5）：读路径的归属校验。
     *
     * <p><b>【原缺陷】</b>本类的 7 个写操作全部先调 {@code checkProjectManageAuth}，
     * 唯独 {@code getProjectDetail} 与 {@code listProjectMembers} 不调 ——
     * 任意登录用户改一下 URL 里的 id 就能读到他人的项目详情与完整成员名单。</p>
     *
     * <p><b>【为什么读权限不能直接套 manage 谓词】</b>管理者本来就有全部读权限，
     * 但普通项目成员必须能读自己参与的项目。所以这里的放行集合是
     * 「超管 ∪ 项目负责人 ∪ 项目成员 ∪ 持 oa:project:member」，
     * 比 manage 多一档「成员」，其余一律拒绝（fail-closed）。</p>
     */
    private void checkProjectViewAuth(String projectId) {
        FeOaProjectPO project = projectMapper.selectById(SnowflakeIdUtils.parse(projectId));
        if (project == null) {
            throw new ServiceException("项目不存在");
        }
        if (LoginHelper.isSuperAdmin() || StpUtil.hasPermission("oa:project:member")) {
            return;
        }
        String currentUserId = LoginHelper.getUserIdStr();
        if (currentUserId == null) {
            throw new ServiceException("无权查看该项目");
        }
        if (currentUserId.equals(project.getLeaderId())) {
            return;
        }
        if (memberMapper.selectByProjectAndUser(projectId, currentUserId) != null) {
            return;
        }
        log.warn("项目查看被拒：当前用户非该项目负责人/成员，projectId={}, userId={}", projectId, currentUserId);
        throw new ServiceException("无权查看该项目");
    }

    private void addDictItem(List<Map<String, String>> dict, String label, String value) {
        Map<String, String> item = new HashMap<>();
        item.put("label", label);
        item.put("value", value);
        dict.add(item);
    }

    /** 20261022-chenweihua：实表主键是 bigint，对外 DTO 仍是 String，这里做一次显式转换 */
    private static String idOf(Long id) {
        return id == null ? null : String.valueOf(id);
    }

    // 20261022-chenweihua：实表 fe_oa_project.start_date/end_date 是 date 列，只取日期部分
    private LocalDate parseDate(String dateStr) {
        if (dateStr == null || dateStr.isEmpty()) {
            return null;
        }
        String normalized = dateStr.contains("T") ? dateStr : dateStr.replace(' ', 'T');
        return LocalDate.parse(normalized.substring(0, 10));
    }

    private ProjectItemDTO convertToItemDTO(FeOaProjectPO po) {
        ProjectItemDTO item = new ProjectItemDTO();
        item.setId(idOf(po.getId()));
        item.setProjectNo(po.getProjectNo());
        item.setName(po.getName());
        item.setType(po.getType());
        item.setStatus(po.getStatus() != null ? Integer.parseInt(po.getStatus()) : 0);
        item.setStatusName(getStatusName(po.getStatus()));
        item.setPrincipal(po.getLeaderId());
        item.setPrincipalName(po.getLeaderName());
        item.setPrincipalImage(po.getLeaderPhoto());
        item.setProgress(po.getProgress());
        item.setLabel(po.getLabel());
        item.setColor(po.getColor());
        item.setFavorites(po.getLockFlag());
        if (po.getBeginDate() != null) {
            item.setStartTime(po.getBeginDate().toString());
        }
        if (po.getEndDate() != null) {
            item.setEndTime(po.getEndDate().toString());
        }
        if (po.getCreateTime() != null) {
            item.setCreateTime(po.getCreateTime().toString());
        }
        return item;
    }

    private ProjectDetailDTO convertToDetailDTO(FeOaProjectPO po) {
        ProjectDetailDTO detail = new ProjectDetailDTO();
        detail.setId(idOf(po.getId()));
        detail.setProjectNo(po.getProjectNo());
        detail.setName(po.getName());
        detail.setType(po.getType());
        detail.setDescription(po.getContent());
        detail.setStatus(po.getStatus() != null ? Integer.parseInt(po.getStatus()) : 0);
        detail.setStatusName(getStatusName(po.getStatus()));
        detail.setPrincipal(po.getLeaderId());
        detail.setPrincipalName(po.getLeaderName());
        detail.setPrincipalImage(po.getLeaderPhoto());
        detail.setLabel(po.getLabel());
        detail.setColor(po.getColor());
        detail.setProgress(po.getProgress());
        detail.setFavorites(po.getLockFlag());
        detail.setCreateBy(po.getCreateBy());
        if (po.getBeginDate() != null) {
            detail.setStartTime(po.getBeginDate().toString());
        }
        if (po.getEndDate() != null) {
            detail.setEndTime(po.getEndDate().toString());
        }
        if (po.getCreateTime() != null) {
            detail.setCreateTime(po.getCreateTime().toString());
        }
        if (po.getUpdateTime() != null) {
            detail.setUpdateTime(po.getUpdateTime().toString());
        }
        detail.setMilestoneCount((int) milestoneMapper.countByProjectId(idOf(po.getId())));
        detail.setCompletedMilestoneCount((int) milestoneMapper.countCompletedByProjectId(idOf(po.getId())));
        return detail;
    }

    private ProjectMemberDTO convertToMemberDTO(FeOaProjectMemberPO po) {
        ProjectMemberDTO dto = new ProjectMemberDTO();
        dto.setId(idOf(po.getId()));
        dto.setUserId(po.getUserId());
        dto.setUserName(po.getUserName());
        dto.setUserImage(po.getUserImage());
        dto.setDeptId(po.getDeptId());
        dto.setDeptName(po.getDeptName());
        dto.setRole(po.getRole());
        dto.setRoleName(po.getRoleName());
        dto.setIsLeave(po.getIsLeave());
        dto.setSort(po.getSort());
        if (po.getJoinTime() != null) {
            dto.setJoinTime(po.getJoinTime().toString());
        }
        return dto;
    }

    private String getStatusName(String status) {
        if (status == null) {
            return "未知";
        }
        return switch (status) {
            case STATUS_NOT_STARTED -> "未开始";
            case STATUS_ONGOING -> "进行中";
            case STATUS_SUSPENDED -> "暂停";
            case STATUS_COMPLETED -> "已完成";
            case STATUS_CANCELLED -> "已取消";
            default -> "未知";
        };
    }
}
