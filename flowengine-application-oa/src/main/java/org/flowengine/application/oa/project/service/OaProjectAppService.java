package org.flowengine.application.oa.project.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.application.oa.project.dto.*;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.community.infrastructure.oa.mapper.FeOaProjectMapper;
import org.flowengine.community.infrastructure.oa.mapper.FeOaProjectMemberMapper;
import org.flowengine.community.infrastructure.oa.mapper.FeOaProjectMilestoneMapper;
import org.flowengine.community.infrastructure.oa.persistence.FeOaProjectPO;
import org.flowengine.community.infrastructure.oa.persistence.FeOaProjectMemberPO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
 * @author 陈伟华
 */
@Service
@Transactional(rollbackFor = Exception.class)
public class OaProjectAppService {

    private static final Logger log = LoggerFactory.getLogger(OaProjectAppService.class);

    private final FeOaProjectMapper projectMapper;
    private final FeOaProjectMemberMapper memberMapper;
    private final FeOaProjectMilestoneMapper milestoneMapper;

    public OaProjectAppService(FeOaProjectMapper projectMapper, FeOaProjectMemberMapper memberMapper, FeOaProjectMilestoneMapper milestoneMapper) {
        this.projectMapper = projectMapper;
        this.memberMapper = memberMapper;
        this.milestoneMapper = milestoneMapper;
    }

    private static final String STATUS_NOT_STARTED = "0";
    private static final String STATUS_ONGOING = "1";
    private static final String STATUS_SUSPENDED = "2";
    private static final String STATUS_COMPLETED = "3";
    private static final String STATUS_CANCELLED = "4";
    private static final String ROLE_MEMBER = "member";

    public ProjectListResp listProjects(ProjectQueryDTO query) {
        log.info("查询项目列表: pageNo={}, pageSize={}", query.getPageNo(), query.getPageSize());

        Page<FeOaProjectPO> page = new Page<>(query.getPageNo(), query.getPageSize());
        String statusStr = query.getStatus() != null ? query.getStatus().toString() : null;
        IPage<FeOaProjectPO> pageResult = projectMapper.selectProjectPage(page, query.getKeyword(), statusStr, query.getPrincipal());

        ProjectListResp resp = new ProjectListResp();
        resp.setPageNo(query.getPageNo());
        resp.setPageSize(query.getPageSize());
        resp.setTotal(pageResult.getTotal());

        List<ProjectItemDTO> items = new ArrayList<>();
        for (FeOaProjectPO po : pageResult.getRecords()) {
            ProjectItemDTO item = convertToItemDTO(po);
            item.setMilestoneCount(milestoneMapper.countByProjectId(idOf(po.getId())));
            item.setCompletedMilestoneCount(milestoneMapper.countCompletedByProjectId(idOf(po.getId())));
            items.add(item);
        }
        resp.setList(items);
        return resp;
    }

    public ProjectDetailDTO getProjectDetail(String id) {
        log.info("获取项目详情: id={}", id);
        FeOaProjectPO po = projectMapper.selectProjectDetailById(SnowflakeIdUtils.parse(id));
        if (po == null) {
            log.warn("项目不存在: id={}", id);
            return null;
        }
        return convertToDetailDTO(po);
    }

    public String createProject(ProjectCreateDTO dto, String username) {
        log.info("创建项目: name={}, username={}", dto.getName(), username);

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
        po.setCreateBy(username);
        po.setCreateTime(LocalDateTime.now());
        po.setDelFlag("0");

        if (StringUtils.hasText(dto.getStartTime())) {
            // 20261022-chenweihua：实表 start_date/end_date 是 date 列，只取日期部分
            po.setBeginDate(LocalDate.parse(dto.getStartTime().replace(" ", "T").substring(0, 10)));
        }
        if (StringUtils.hasText(dto.getEndTime())) {
            po.setEndDate(LocalDate.parse(dto.getEndTime().replace(" ", "T").substring(0, 10)));
        }

        projectMapper.insert(po);
        log.info("项目创建成功: id={}", po.getId());
        return idOf(po.getId());
    }

    public void updateProject(String id, ProjectCreateDTO dto, String username) {
        log.info("更新项目: id={}, username={}", id, username);

        FeOaProjectPO po = projectMapper.selectById(SnowflakeIdUtils.parse(id));
        if (po == null) {
            log.warn("项目不存在: id={}", id);
            return;
        }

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
        if (dto.getStartTime() != null) {
            po.setBeginDate(LocalDate.parse(dto.getStartTime().replace(" ", "T").substring(0, 10)));
        }
        if (dto.getEndTime() != null) {
            po.setEndDate(LocalDate.parse(dto.getEndTime().replace(" ", "T").substring(0, 10)));
        }
        po.setUpdateBy(username);
        po.setUpdateTime(LocalDateTime.now());

        projectMapper.updateById(po);
        log.info("项目更新成功: id={}", id);
    }

    public void deleteProject(String id) {
        log.info("删除项目: id={}", id);
        projectMapper.deleteById(SnowflakeIdUtils.parse(id));
        log.info("项目删除成功: id={}", id);
    }

    public void startProject(String id) {
        log.info("启动项目: id={}", id);
        FeOaProjectPO project = projectMapper.selectById(SnowflakeIdUtils.parse(id));
        if (project == null) {
            throw new ServiceException("项目不存在");
        }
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
        List<FeOaProjectMemberPO> members = memberMapper.selectByProjectId(projectId);
        List<ProjectMemberDTO> result = new ArrayList<>();
        for (FeOaProjectMemberPO po : members) {
            result.add(convertToMemberDTO(po));
        }
        return result;
    }

    public String addProjectMember(ProjectMemberCreateDTO dto, String username) {
        log.info("添加项目成员: projectId={}, userId={}", dto.getProjectId(), dto.getUserId());

        FeOaProjectMemberPO existMember = memberMapper.selectByProjectAndUser(dto.getProjectId(), dto.getUserId() != null ? dto.getUserId().toString() : null);
        if (existMember != null) {
            if ("1".equals(existMember.getIsLeave())) {
                existMember.setIsLeave("0");
                existMember.setRole(dto.getRole());
                existMember.setRoleName(dto.getRoleName());
                existMember.setUpdateBy(username);
                existMember.setUpdateTime(LocalDateTime.now());
                memberMapper.updateById(existMember);
                return idOf(existMember.getId());
            }
            throw new ServiceException("用户已是项目成员");
        }

        FeOaProjectMemberPO member = new FeOaProjectMemberPO();
        // 20261022-chenweihua：实表主键是 bigint + 雪花 ID，UUID 串写进去会直接报错，所以不再手工赋 id
        member.setProjectId(dto.getProjectId());
        member.setUserId(dto.getUserId() != null ? dto.getUserId().toString() : null);
        member.setUserName(dto.getUserName());
        member.setUserImage(dto.getUserImage());
        member.setDeptId(dto.getDeptId() != null ? dto.getDeptId().toString() : null);
        member.setDeptName(dto.getDeptName());
        member.setRole(dto.getRole() != null ? dto.getRole() : ROLE_MEMBER);
        member.setRoleName(dto.getRoleName() != null ? dto.getRoleName() : "成员");
        member.setJoinTime(LocalDate.now());
        member.setIsLeave("0");
        member.setSort(0);
        member.setCreateBy(username);
        member.setCreateTime(LocalDateTime.now());
        member.setDelFlag("0");

        memberMapper.insert(member);
        log.info("项目成员添加成功: id={}", member.getId());
        return idOf(member.getId());
    }

    public void removeProjectMember(String projectId, String userId) {
        log.info("移除项目成员: projectId={}, userId={}", projectId, userId);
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

    private String generateProjectNo() {
        return "PRJ" + System.currentTimeMillis();
    }

    private void addDictItem(List<Map<String, String>> dict, String label, String value) {
        Map<String, String> item = new HashMap<>();
        item.put("label", label);
        item.put("value", value);
        dict.add(item);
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
        detail.setMilestoneCount(milestoneMapper.countByProjectId(idOf(po.getId())));
        detail.setCompletedMilestoneCount(milestoneMapper.countCompletedByProjectId(idOf(po.getId())));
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

    /** 20261022-chenweihua：实表主键是 bigint，对外 DTO 仍是 String，这里做一次显式转换 */
    private static String idOf(Long id) {
        return id == null ? null : String.valueOf(id);
    }

    private String getStatusName(String status) {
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
