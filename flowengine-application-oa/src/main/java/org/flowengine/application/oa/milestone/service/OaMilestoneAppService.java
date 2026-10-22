package org.flowengine.application.oa.milestone.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.application.oa.milestone.dto.*;
import org.flowengine.community.infrastructure.oa.mapper.FeOaProjectMapper;
import org.flowengine.community.infrastructure.oa.mapper.FeOaProjectMilestoneMapper;
import org.flowengine.community.infrastructure.oa.persistence.FeOaProjectMilestonePO;
import org.flowengine.community.infrastructure.oa.persistence.FeOaProjectPO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import org.flowengine.common.core.utils.SnowflakeIdUtils;

/**
 * OA里程碑应用服务
 *
 * @author 陈伟华
 */
@Service
@RequiredArgsConstructor
public class OaMilestoneAppService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(OaMilestoneAppService.class);

    private final FeOaProjectMilestoneMapper milestoneMapper;
    private final FeOaProjectMapper projectMapper;

    /**
     * 里程碑状态常量
     */
    private static final String STATUS_NOT_STARTED = "0";
    private static final String STATUS_ONGOING = "1";
    private static final String STATUS_COMPLETED = "2";
    private static final String STATUS_CANCELLED = "3";

    /**
     * 查询里程碑列表
     */
    public MilestoneListResp listMilestones(MilestoneQueryDTO query) {
        log.info("查询里程碑列表: pageNo={}, pageSize={}", query.getPageNo(), query.getPageSize());

        Page<FeOaProjectMilestonePO> page = new Page<>(query.getPageNo(), query.getPageSize());
        String status = query.getStatus() != null ? String.valueOf(query.getStatus()) : null;
        IPage<FeOaProjectMilestonePO> pageResult = milestoneMapper.selectMilestonePage(page, query.getKeyword(), query.getProjectId(), status);

        MilestoneListResp resp = new MilestoneListResp();
        resp.setPageNo(query.getPageNo());
        resp.setPageSize(query.getPageSize());
        resp.setTotal(pageResult.getTotal());

        List<MilestoneItemDTO> items = new ArrayList<>();
        for (FeOaProjectMilestonePO po : pageResult.getRecords()) {
            MilestoneItemDTO item = convertToItemDTO(po);
            items.add(item);
        }
        resp.setList(items);

        return resp;
    }

    /**
     * 根据项目ID查询里程碑列表
     */
    public List<MilestoneItemDTO> listMilestonesByProject(String projectId) {
        log.info("根据项目查询里程碑: projectId={}", projectId);

        List<FeOaProjectMilestonePO> list = milestoneMapper.selectByProjectId(projectId);
        List<MilestoneItemDTO> items = new ArrayList<>();
        for (FeOaProjectMilestonePO po : list) {
            MilestoneItemDTO item = convertToItemDTO(po);
            // 获取项目名称
            FeOaProjectPO project = projectMapper.selectById(SnowflakeIdUtils.parse(projectId));
            if (project != null) {
                item.setProjectName(project.getName());
            }
            items.add(item);
        }

        return items;
    }

    /**
     * 获取里程碑详情
     */
    public MilestoneDetailDTO getMilestoneDetail(String id) {
        log.info("获取里程碑详情: id={}", id);

        FeOaProjectMilestonePO po = milestoneMapper.selectMilestoneDetailById(id);
        if (po == null) {
            log.warn("里程碑不存在: id={}", id);
            return null;
        }

        return convertToDetailDTO(po);
    }

    /**
     * 创建里程碑
     */
    public String createMilestone(MilestoneCreateDTO dto, String username) {
        log.info("创建里程碑: name={}, username={}", dto.getName(), username);

        FeOaProjectMilestonePO po = new FeOaProjectMilestonePO();
        po.setId(UUID.randomUUID().toString());
        po.setProjectId(dto.getProjectId());
        po.setMilestoneName(dto.getName());
        po.setDescription(dto.getDescription());
        po.setStatus(STATUS_NOT_STARTED);
        po.setProgress(0);
        po.setSort(0);
        po.setCreateBy(username);
        po.setCreateTime(LocalDateTime.now());
        po.setDelFlag("0");

        if (StringUtils.hasText(dto.getStartTime())) {
            po.setPlanDate(LocalDate.parse(dto.getStartTime()));
        }
        if (StringUtils.hasText(dto.getDeadline())) {
            po.setPlanDate(LocalDate.parse(dto.getDeadline()));
        }

        milestoneMapper.insert(po);
        log.info("里程碑创建成功: id={}", po.getId());

        return po.getId();
    }

    /**
     * 更新里程碑
     */
    public void updateMilestone(String id, MilestoneCreateDTO dto, String username) {
        log.info("更新里程碑: id={}, username={}", id, username);

        FeOaProjectMilestonePO po = milestoneMapper.selectById(id);
        if (po == null) {
            log.warn("里程碑不存在: id={}", id);
            return;
        }

        if (StringUtils.hasText(dto.getName())) {
            po.setMilestoneName(dto.getName());
        }
        if (dto.getProjectId() != null) {
            po.setProjectId(dto.getProjectId());
        }
        if (dto.getDescription() != null) {
            po.setDescription(dto.getDescription());
        }
        if (dto.getStartTime() != null) {
            po.setPlanDate(LocalDate.parse(dto.getStartTime()));
        }
        if (dto.getDeadline() != null) {
            po.setPlanDate(LocalDate.parse(dto.getDeadline()));
        }
        po.setUpdateBy(username);
        po.setUpdateTime(LocalDateTime.now());

        milestoneMapper.updateById(po);
        log.info("里程碑更新成功: id={}", id);
    }

    /**
     * 删除里程碑
     */
    public void deleteMilestone(String id) {
        log.info("删除里程碑: id={}", id);
        milestoneMapper.deleteMilestone(id);
        log.info("里程碑删除成功: id={}", id);
    }

    /**
     * 完成里程碑
     */
    public void completeMilestone(String id) {
        log.info("完成里程碑: id={}", id);
        milestoneMapper.updateMilestoneStatus(id, STATUS_COMPLETED, 100, LocalDate.now());
        log.info("里程碑已完成: id={}", id);
    }

    /**
     * 获取里程碑状态字典
     */
    public List<Map<String, String>> getStatusDict() {
        List<Map<String, String>> dict = new ArrayList<>();

        addDictItem(dict, "未开始", STATUS_NOT_STARTED);
        addDictItem(dict, "进行中", STATUS_ONGOING);
        addDictItem(dict, "已完成", STATUS_COMPLETED);
        addDictItem(dict, "已取消", STATUS_CANCELLED);

        return dict;
    }

    /**
     * 收藏里程碑
     */
    public void favoriteMilestone(String id) {
        log.info("收藏里程碑: id={}", id);
        // TODO: 调用收藏Repository更新收藏标记
    }

    /**
     * 取消收藏里程碑
     */
    public void unfavoriteMilestone(String id) {
        log.info("取消收藏里程碑: id={}", id);
        // TODO: 调用收藏Repository更新收藏标记
    }

    /**
     * 获取里程碑关联的任务列表
     */
    public List<Object> getMilestoneTasks(String milestoneId) {
        log.info("获取里程碑关联任务: milestoneId={}", milestoneId);
        // TODO: 调用TaskRepository查询关联任务
        return new ArrayList<>();
    }

    /**
     * 获取里程碑进度统计
     */
    public Map<String, Object> getMilestoneProgress(String milestoneId) {
        log.info("获取里程碑进度统计: milestoneId={}", milestoneId);
        Map<String, Object> progress = new HashMap<>();
        progress.put("totalTasks", 0);
        progress.put("completedTasks", 0);
        progress.put("pendingTasks", 0);
        progress.put("overdueTasks", 0);
        progress.put("progress", 0);
        // TODO: 调用TaskRepository统计任务进度
        return progress;
    }

    /**
     * 添加字典项
     */
    private void addDictItem(List<Map<String, String>> dict, String label, String value) {
        Map<String, String> item = new HashMap<>();
        item.put("label", label);
        item.put("value", value);
        dict.add(item);
    }

    /**
     * 转换为列表项DTO
     */
    private MilestoneItemDTO convertToItemDTO(FeOaProjectMilestonePO po) {
        MilestoneItemDTO item = new MilestoneItemDTO();
        item.setId(po.getId());
        item.setName(po.getMilestoneName());
        item.setProjectId(po.getProjectId());
        item.setStatus(Integer.parseInt(po.getStatus()));
        item.setStatusName(getStatusName(po.getStatus()));
        item.setProgress(po.getProgress());
        if (po.getPlanDate() != null) {
            item.setDeadline(po.getPlanDate().toString());
        }
        if (po.getCreateTime() != null) {
            item.setCreateTime(po.getCreateTime().toString());
        }
        // 获取项目信息
        if (po.getProjectId() != null) {
            FeOaProjectPO project = projectMapper.selectById(SnowflakeIdUtils.parse(po.getProjectId()));
            if (project != null) {
                item.setProjectName(project.getName());
                item.setPrincipal(project.getLeaderId());
                item.setPrincipalName(project.getLeaderName());
                item.setPrincipalImage(project.getLeaderPhoto());
            }
        }
        return item;
    }

    /**
     * 转换为详情DTO
     */
    private MilestoneDetailDTO convertToDetailDTO(FeOaProjectMilestonePO po) {
        MilestoneDetailDTO detail = new MilestoneDetailDTO();
        detail.setId(po.getId());
        detail.setName(po.getMilestoneName());
        detail.setProjectId(po.getProjectId());
        detail.setDescription(po.getDescription());
        detail.setStatus(Integer.parseInt(po.getStatus()));
        detail.setStatusName(getStatusName(po.getStatus()));
        detail.setProgress(po.getProgress());
        detail.setCreateBy(po.getCreateBy());
        if (po.getPlanDate() != null) {
            detail.setStartTime(po.getPlanDate().toString());
            detail.setDeadline(po.getPlanDate().toString());
        }
        if (po.getActualDate() != null) {
            detail.setFinishTime(po.getActualDate().toString());
        }
        if (po.getCreateTime() != null) {
            detail.setCreateTime(po.getCreateTime().toString());
        }
        if (po.getUpdateTime() != null) {
            detail.setUpdateTime(po.getUpdateTime().toString());
        }
        // 获取项目信息
        if (po.getProjectId() != null) {
            FeOaProjectPO project = projectMapper.selectById(SnowflakeIdUtils.parse(po.getProjectId()));
            if (project != null) {
                detail.setProjectName(project.getName());
                detail.setPrincipal(project.getLeaderId());
                detail.setPrincipalName(project.getLeaderName());
                detail.setPrincipalImage(project.getLeaderPhoto());
            }
        }
        return detail;
    }

    /**
     * 获取状态名称
     */
    private String getStatusName(String status) {
        return switch (status) {
            case STATUS_NOT_STARTED -> "未开始";
            case STATUS_ONGOING -> "进行中";
            case STATUS_COMPLETED -> "已完成";
            case STATUS_CANCELLED -> "已取消";
            default -> "未知";
        };
    }
}
