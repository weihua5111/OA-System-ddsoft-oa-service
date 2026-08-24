package org.flowengine.community.infrastructure.oa.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.model.oa.project.value.PanelType;
import org.flowengine.community.domain.model.oa.project.value.ProjectStatusEnum;
import org.flowengine.community.domain.repository.oa.ProjectRepository;
import org.flowengine.community.domain.model.oa.project.aggregate.ProjectAggregate;
import org.flowengine.community.infrastructure.oa.mapper.FeOaProjectMapper;
import org.flowengine.community.infrastructure.oa.persistence.FeOaProjectPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 项目仓储实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Repository
@RequiredArgsConstructor
public class ProjectRepositoryImpl implements ProjectRepository {

    private final FeOaProjectMapper projectMapper;

    @Override
    public Optional<ProjectAggregate> findById(String id) {
        FeOaProjectPO po = projectMapper.selectProjectDetailById(id);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public Optional<ProjectAggregate> findByProjectNo(String projectNo) {
        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<FeOaProjectPO>()
            .eq(FeOaProjectPO::getProjectNo, projectNo);
        FeOaProjectPO po = projectMapper.selectOne(wrapper);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<ProjectAggregate> findByOwnerId(String ownerId) {
        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<FeOaProjectPO>()
            .eq(FeOaProjectPO::getLeaderId, ownerId);
        return projectMapper.selectList(wrapper).stream()
            .map(this::toDomain)
            .toList();
    }

    @Override
    public List<ProjectAggregate> findByStatus(String status) {
        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<FeOaProjectPO>()
            .eq(FeOaProjectPO::getStatus, status);
        return projectMapper.selectList(wrapper).stream()
            .map(this::toDomain)
            .toList();
    }

    @Override
    public List<ProjectAggregate> findList(String keyword, String status, String leaderId) {
        return projectMapper.selectProjectList(status, leaderId)
            .stream().filter(po -> keyword == null || keyword.isEmpty() ||
                po.getName().contains(keyword) || (po.getTitle() != null && po.getTitle().contains(keyword)))
            .map(this::toDomain)
            .toList();
    }

    @Override
    public ProjectAggregate save(ProjectAggregate project) {
        FeOaProjectPO po = toPO(project);
        if (project.getId() == null) {
            projectMapper.insert(po);
        } else {
            projectMapper.updateById(po);
        }
        return toDomain(po);
    }

    @Override
    public void deleteById(String id) {
        projectMapper.deleteById(id);
    }

    @Override
    public void updateStatus(String id, String status) {
        projectMapper.updateProjectStatus(id, status, null);
    }

    @Override
    public void updateProgress(String id, Integer progress) {
        projectMapper.updateProjectProgress(id, progress, null);
    }

    private ProjectAggregate toDomain(FeOaProjectPO po) {
        if (po == null) return null;
        ProjectAggregate project = new ProjectAggregate();
        project.setId(po.getId());
        project.setProjectName(po.getName());
        project.setProjectNo(po.getProjectNo());
        project.setDescription(po.getContent());
        project.setOwnerId(po.getLeaderId());
        project.setOwnerName(po.getLeaderName());
        project.setStatus(mapToStatus(po.getStatus()));
        project.setDefaultPanel(PanelType.BACKLOG);
        project.setStartDate(po.getBeginDate() != null ? po.getBeginDate().toLocalDate() : null);
        project.setEndDate(po.getEndDate() != null ? po.getEndDate().toLocalDate() : null);
        project.setCreateBy(po.getCreateBy());
        project.setCreateTime(po.getCreateTime());
        project.setUpdateBy(po.getUpdateBy());
        project.setUpdateTime(po.getUpdateTime());
        project.setDelFlag(po.getDelFlag());
        return project;
    }

    private FeOaProjectPO toPO(ProjectAggregate project) {
        if (project == null) return null;
        FeOaProjectPO po = new FeOaProjectPO();
        if (project.getId() != null) {
            po.setId(String.valueOf(project.getId()));
        }
        po.setName(project.getProjectName());
        po.setProjectNo(project.getProjectNo());
        po.setContent(project.getDescription());
        po.setLeaderId(project.getOwnerId());
        po.setLeaderName(project.getOwnerName());
        po.setStatus(mapToStatusString(project.getStatus()));
        if (project.getStartDate() != null) {
            po.setBeginDate(project.getStartDate().atStartOfDay());
        }
        if (project.getEndDate() != null) {
            po.setEndDate(project.getEndDate().atStartOfDay());
        }
        po.setCreateBy(project.getCreateBy());
        po.setCreateTime(project.getCreateTime());
        po.setUpdateBy(project.getUpdateBy());
        po.setUpdateTime(project.getUpdateTime());
        po.setDelFlag(project.getDelFlag());
        return po;
    }

    private ProjectStatusEnum mapToStatus(String status) {
        if (status == null) {
            return ProjectStatusEnum.ACTIVE;
        }
        return switch (status) {
            case "1" -> ProjectStatusEnum.ACTIVE;
            case "2" -> ProjectStatusEnum.SUSPENDED;
            case "3" -> ProjectStatusEnum.COMPLETED;
            case "4" -> ProjectStatusEnum.ARCHIVED;
            default -> ProjectStatusEnum.ACTIVE;
        };
    }

    private String mapToStatusString(ProjectStatusEnum status) {
        if (status == null) {
            return "1";
        }
        return switch (status) {
            case PLANNING -> "0";
            case ACTIVE -> "1";
            case SUSPENDED -> "2";
            case COMPLETED -> "3";
            case ARCHIVED -> "4";
        };
    }
}