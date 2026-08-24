package org.flowengine.application.oa.project.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.application.oa.project.dto.*;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.community.infrastructure.oa.mapper.FeOaProjectMapper;
import org.flowengine.community.infrastructure.oa.mapper.FeOaProjectMilestoneMapper;
import org.flowengine.community.infrastructure.oa.persistence.FeOaProjectMilestonePO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * OA里程碑应用服务
 *
 * @author 陈伟华
 */
@Service
@Transactional(rollbackFor = Exception.class)
public class OaMilestoneAppService {

    private static final Logger log = LoggerFactory.getLogger(OaMilestoneAppService.class);

    private final FeOaProjectMilestoneMapper milestoneMapper;
    private final FeOaProjectMapper projectMapper;

    public OaMilestoneAppService(FeOaProjectMilestoneMapper milestoneMapper, FeOaProjectMapper projectMapper) {
        this.milestoneMapper = milestoneMapper;
        this.projectMapper = projectMapper;
    }

    private static final String STATUS_NOT_STARTED = "0";
    private static final String STATUS_ONGOING = "1";
    private static final String STATUS_COMPLETED = "2";
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    public MilestoneListResp listMilestones(MilestoneQueryDTO query) {
        log.info("查询里程碑列表: pageNo={}, pageSize={}, projectId={}", query.getPageNo(), query.getPageSize(), query.getProjectId());

        Page<FeOaProjectMilestonePO> page = new Page<>(query.getPageNo(), query.getPageSize());
        IPage<FeOaProjectMilestonePO> pageResult = milestoneMapper.selectMilestonePage(page, query.getProjectId(), query.getKeyword(), query.getStatus());

        MilestoneListResp resp = new MilestoneListResp();
        resp.setPageNo(query.getPageNo());
        resp.setPageSize(query.getPageSize());
        resp.setTotal(pageResult.getTotal());

        List<MilestoneItemDTO> items = new ArrayList<>();
        for (FeOaProjectMilestonePO po : pageResult.getRecords()) {
            items.add(convertToItemDTO(po));
        }
        resp.setList(items);

        return resp;
    }

    public List<MilestoneItemDTO> listMilestonesByProject(String projectId) {
        log.info("根据项目获取里程碑列表: projectId={}", projectId);
        List<FeOaProjectMilestonePO> list = milestoneMapper.selectByProjectId(projectId);
        List<MilestoneItemDTO> result = new ArrayList<>();
        for (FeOaProjectMilestonePO po : list) {
            result.add(convertToItemDTO(po));
        }
        return result;
    }

    public MilestoneDetailDTO getMilestoneDetail(String id) {
        log.info("获取里程碑详情: id={}", id);

        FeOaProjectMilestonePO po = milestoneMapper.selectMilestoneDetailById(id);
        if (po == null) {
            log.warn("里程碑不存在: id={}", id);
            return null;
        }

        return convertToDetailDTO(po);
    }

    public String createMilestone(MilestoneCreateDTO dto, String username) {
        log.info("创建里程碑: name={}, projectId={}, username={}", dto.getMilestoneName(), dto.getProjectId(), username);

        FeOaProjectMilestonePO po = new FeOaProjectMilestonePO();
        po.setId(UUID.randomUUID().toString());
        po.setProjectId(dto.getProjectId());
        po.setMilestoneName(dto.getMilestoneName());
        po.setDescription(dto.getDescription());
        po.setStatus(STATUS_NOT_STARTED);
        po.setProgress(0);
        po.setSort(dto.getSort() != null ? dto.getSort() : 0);
        po.setCreateBy(username);
        po.setCreateTime(LocalDateTime.now());
        po.setDelFlag("0");

        if (StringUtils.hasText(dto.getPlanDate())) {
            po.setPlanDate(LocalDate.parse(dto.getPlanDate(), DATE_FORMATTER));
        }
        if (StringUtils.hasText(dto.getAssigneeId())) {
            po.setAssigneeId(dto.getAssigneeId());
            po.setAssigneeName(dto.getAssigneeName());
            po.setAssigneeImage(dto.getAssigneeImage());
        }

        milestoneMapper.insert(po);
        log.info("里程碑创建成功: id={}", po.getId());

        return po.getId();
    }

    public void updateMilestone(String id, MilestoneCreateDTO dto, String username) {
        log.info("更新里程碑: id={}, username={}", id, username);

        FeOaProjectMilestonePO po = milestoneMapper.selectById(id);
        if (po == null) {
            log.warn("里程碑不存在: id={}", id);
            return;
        }

        if (StringUtils.hasText(dto.getMilestoneName())) {
            po.setMilestoneName(dto.getMilestoneName());
        }
        if (dto.getDescription() != null) {
            po.setDescription(dto.getDescription());
        }
        if (StringUtils.hasText(dto.getPlanDate())) {
            po.setPlanDate(LocalDate.parse(dto.getPlanDate(), DATE_FORMATTER));
        }
        if (dto.getSort() != null) {
            po.setSort(dto.getSort());
        }
        if (dto.getAssigneeId() != null) {
            po.setAssigneeId(dto.getAssigneeId());
            po.setAssigneeName(dto.getAssigneeName());
            po.setAssigneeImage(dto.getAssigneeImage());
        }
        po.setUpdateBy(username);
        po.setUpdateTime(LocalDateTime.now());

        milestoneMapper.updateById(po);
        log.info("里程碑更新成功: id={}", id);
    }

    public void deleteMilestone(String id) {
        log.info("删除里程碑: id={}", id);
        milestoneMapper.deleteById(id);
        log.info("里程碑删除成功: id={}", id);
    }

    public void completeMilestone(String id) {
        log.info("完成里程碑: id={}", id);
        FeOaProjectMilestonePO milestone = milestoneMapper.selectById(id);
        if (milestone == null) {
            throw new ServiceException("里程碑不存在");
        }
        if (STATUS_COMPLETED.equals(milestone.getStatus())) {
            throw new ServiceException("里程碑已完成");
        }
        milestone.setStatus(STATUS_COMPLETED);
        milestone.setProgress(100);
        milestone.setActualDate(LocalDate.now());
        milestone.setUpdateBy("system");
        milestone.setUpdateTime(LocalDateTime.now());
        milestoneMapper.updateById(milestone);
        log.info("里程碑已完成: id={}", id);
    }

    public List<Map<String, String>> getStatusDict() {
        List<Map<String, String>> dict = new ArrayList<>();
        addDictItem(dict, "未开始", STATUS_NOT_STARTED);
        addDictItem(dict, "进行中", STATUS_ONGOING);
        addDictItem(dict, "已完成", STATUS_COMPLETED);
        return dict;
    }

    public void favoriteMilestone(String id) {
        log.info("收藏里程碑: id={}", id);
        milestoneMapper.updateMilestoneFavorite(id, "1", "system");
    }

    public void unfavoriteMilestone(String id) {
        log.info("取消收藏里程碑: id={}", id);
        milestoneMapper.updateMilestoneFavorite(id, "0", "system");
    }

    private void addDictItem(List<Map<String, String>> dict, String label, String value) {
        Map<String, String> item = new HashMap<>();
        item.put("label", label);
        item.put("value", value);
        dict.add(item);
    }

    private MilestoneItemDTO convertToItemDTO(FeOaProjectMilestonePO po) {
        MilestoneItemDTO dto = new MilestoneItemDTO();
        dto.setId(po.getId());
        dto.setProjectId(po.getProjectId());
        dto.setProjectName(po.getProjectName());
        dto.setMilestoneName(po.getMilestoneName());
        dto.setDescription(po.getDescription());
        dto.setStatus(Integer.parseInt(po.getStatus()));
        dto.setStatusName(getStatusName(po.getStatus()));
        dto.setProgress(po.getProgress());
        dto.setAssigneeId(po.getAssigneeId());
        dto.setAssigneeName(po.getAssigneeName());
        dto.setAssigneeImage(po.getAssigneeImage());
        dto.setSort(po.getSort());
        dto.setCreateBy(po.getCreateBy());
        if (po.getPlanDate() != null) {
            dto.setPlanDate(po.getPlanDate().format(DATE_FORMATTER));
        }
        if (po.getActualDate() != null) {
            dto.setActualDate(po.getActualDate().format(DATE_FORMATTER));
        }
        if (po.getCreateTime() != null) {
            dto.setCreateTime(po.getCreateTime().toString());
        }
        if (po.getUpdateTime() != null) {
            dto.setUpdateTime(po.getUpdateTime().toString());
        }
        dto.setTaskCount((int) milestoneMapper.countTaskByMilestoneId(po.getId()));
        dto.setCompletedTaskCount((int) milestoneMapper.countCompletedTaskByMilestoneId(po.getId()));
        return dto;
    }

    private MilestoneDetailDTO convertToDetailDTO(FeOaProjectMilestonePO po) {
        MilestoneDetailDTO dto = new MilestoneDetailDTO();
        dto.setId(po.getId());
        dto.setProjectId(po.getProjectId());
        dto.setProjectName(po.getProjectName());
        dto.setMilestoneName(po.getMilestoneName());
        dto.setDescription(po.getDescription());
        dto.setStatus(Integer.parseInt(po.getStatus()));
        dto.setStatusName(getStatusName(po.getStatus()));
        dto.setProgress(po.getProgress());
        dto.setAssigneeId(po.getAssigneeId());
        dto.setAssigneeName(po.getAssigneeName());
        dto.setAssigneeImage(po.getAssigneeImage());
        dto.setSort(po.getSort());
        dto.setCreateBy(po.getCreateBy());
        if (po.getPlanDate() != null) {
            dto.setPlanDate(po.getPlanDate().format(DATE_FORMATTER));
        }
        if (po.getActualDate() != null) {
            dto.setActualDate(po.getActualDate().format(DATE_FORMATTER));
        }
        if (po.getCreateTime() != null) {
            dto.setCreateTime(po.getCreateTime().toString());
        }
        if (po.getUpdateTime() != null) {
            dto.setUpdateTime(po.getUpdateTime().toString());
        }
        dto.setTaskCount((int) milestoneMapper.countTaskByMilestoneId(po.getId()));
        dto.setCompletedTaskCount((int) milestoneMapper.countCompletedTaskByMilestoneId(po.getId()));
        return dto;
    }

    private String getStatusName(String status) {
        return switch (status) {
            case STATUS_NOT_STARTED -> "未开始";
            case STATUS_ONGOING -> "进行中";
            case STATUS_COMPLETED -> "已完成";
            default -> "未知";
        };
    }
}
