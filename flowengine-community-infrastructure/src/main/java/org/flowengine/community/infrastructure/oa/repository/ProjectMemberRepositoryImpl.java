package org.flowengine.community.infrastructure.oa.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.oa.ProjectMemberRepository;
import org.flowengine.community.domain.model.oa.project.aggregate.ProjectMember;
import org.flowengine.community.infrastructure.oa.mapper.FeOaProjectMemberMapper;
import org.flowengine.community.infrastructure.oa.persistence.FeOaProjectMemberPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 项目成员仓储实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Repository
@RequiredArgsConstructor
public class ProjectMemberRepositoryImpl implements ProjectMemberRepository {

    private final FeOaProjectMemberMapper memberMapper;

    @Override
    public Optional<ProjectMember> findById(String id) {
        FeOaProjectMemberPO po = memberMapper.selectById(id);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<ProjectMember> findByProjectId(String projectId) {
        return memberMapper.selectByProjectId(projectId)
            .stream().map(this::toDomain)
            .collect(Collectors.toList());
    }

    @Override
    public List<ProjectMember> findByUserId(String userId) {
        return List.of();
    }

    @Override
    public Optional<ProjectMember> findByProjectAndUser(String projectId, String userId) {
        FeOaProjectMemberPO po = memberMapper.selectByProjectAndUser(projectId, userId);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public ProjectMember save(ProjectMember member) {
        FeOaProjectMemberPO po = toPO(member);
        if (member.getId() == null) {
            memberMapper.insert(po);
        } else {
            memberMapper.updateById(po);
        }
        return toDomain(po);
    }

    @Override
    public void deleteById(String id) {
        memberMapper.deleteById(id);
    }

    @Override
    public int deleteByProjectId(String projectId) {
        return memberMapper.deleteByProjectId(projectId);
    }

    @Override
    public long countByProjectId(String projectId) {
        return memberMapper.selectByProjectId(projectId).size();
    }

    @Override
    public long countByUserId(String userId) {
        return memberMapper.countByUserId(userId);
    }

    @Override
    public long countByProjectIdAndUserId(String projectId, String userId) {
        return memberMapper.countByProjectIdAndUserId(projectId, userId);
    }

    @Override
    public int batchInsert(List<ProjectMember> members) {
        List<FeOaProjectMemberPO> pos = members.stream().map(this::toPO).collect(Collectors.toList());
        return memberMapper.batchInsert(pos);
    }

    private ProjectMember toDomain(FeOaProjectMemberPO po) {
        ProjectMember member = new ProjectMember();
        member.setId(po.getId());
        member.setProjectId(po.getProjectId());
        member.setUserId(Long.valueOf(po.getUserId()));
        member.setUserName(po.getUserName());
        member.setUserImage(po.getUserImage());
        member.setUserPhoto(po.getUserPhoto());
        member.setDeptId(po.getDeptId() != null ? Long.valueOf(po.getDeptId()) : null);
        member.setDeptName(po.getDeptName());
        member.setRole(po.getRole());
        member.setStageId(po.getStageId() != null ? Long.valueOf(po.getStageId()) : null);
        member.setRoleName(po.getRoleName());
        member.setJoinTime(po.getJoinTime());
        member.setSort(po.getSort());
        member.setIsLeave("1".equals(po.getIsLeave()));
        member.setCreateBy(po.getCreateBy());
        member.setCreateTime(po.getCreateTime());
        member.setUpdateBy(po.getUpdateBy());
        member.setUpdateTime(po.getUpdateTime());
        return member;
    }

    private FeOaProjectMemberPO toPO(ProjectMember member) {
        FeOaProjectMemberPO po = new FeOaProjectMemberPO();
        if (member.getId() != null) {
            po.setId(String.valueOf(member.getId()));
        }
        if (member.getProjectId() != null) {
            po.setProjectId(String.valueOf(member.getProjectId()));
        }
        if (member.getUserId() != null) {
            po.setUserId(String.valueOf(member.getUserId()));
        }
        po.setUserName(member.getUserName());
        po.setUserImage(member.getUserImage());
        po.setUserPhoto(member.getUserPhoto());
        if (member.getDeptId() != null) {
            po.setDeptId(String.valueOf(member.getDeptId()));
        }
        po.setDeptName(member.getDeptName());
        po.setRole(member.getRole());
        if (member.getStageId() != null) {
            po.setStageId(String.valueOf(member.getStageId()));
        }
        po.setRoleName(member.getRoleName());
        po.setJoinTime(member.getJoinTime());
        po.setSort(member.getSort());
        po.setIsLeave(member.getIsLeave() != null && member.getIsLeave() ? "1" : "0");
        po.setCreateBy(member.getCreateBy());
        po.setCreateTime(member.getCreateTime());
        po.setUpdateBy(member.getUpdateBy());
        po.setUpdateTime(member.getUpdateTime());
        return po;
    }
}
