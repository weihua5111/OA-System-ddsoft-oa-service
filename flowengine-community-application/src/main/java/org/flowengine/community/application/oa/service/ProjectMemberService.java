package org.flowengine.community.application.oa.service;

import cn.hutool.core.util.IdUtil;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.application.oa.dto.ProjectMemberCreateDTO;
import org.flowengine.community.application.oa.dto.ProjectMemberVO;
import org.flowengine.community.infrastructure.oa.mapper.FeOaProjectMemberMapper;
import org.flowengine.community.infrastructure.oa.mapper.FeOaProjectMapper;
import org.flowengine.community.infrastructure.oa.persistence.FeOaProjectMemberPO;
import org.flowengine.community.infrastructure.oa.persistence.FeOaProjectPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import org.flowengine.common.core.utils.SnowflakeIdUtils;

/**
 * 项目成员应用服务
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class ProjectMemberService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ProjectMemberService.class);

    private final FeOaProjectMemberMapper memberMapper;
    private final FeOaProjectMapper projectMapper;

    /**
     * 查询项目成员列表
     */
    public List<ProjectMemberVO> findByProjectId(String projectId) {
        return memberMapper.selectByProjectId(projectId).stream()
            .map(this::toVO)
            .toList();
    }

    /**
     * 查询阶段成员列表
     */
    public List<ProjectMemberVO> findByStageId(String stageId) {
        return memberMapper.selectByStageId(stageId).stream()
            .map(this::toVO)
            .toList();
    }

    /**
     * 创建项目成员
     */
    @Transactional
    public String create(ProjectMemberCreateDTO dto, String userId) {
        // 检查成员是否已存在
        if (memberMapper.countByProjectIdAndUserId(dto.projectId(), dto.userId()) > 0) {
            throw new IllegalArgumentException("成员已存在");
        }

        FeOaProjectMemberPO po = new FeOaProjectMemberPO();
        // 20261022-chenweihua：实表主键是 bigint，UUID 串写不进去，改用雪花 ID
        po.setId(IdUtil.getSnowflakeNextId());
        po.setProjectId(dto.projectId());
        po.setStageId(dto.stageId());
        po.setUserId(dto.userId());
        po.setUserName(dto.userName());
        po.setUserPhoto(dto.userPhoto());
        po.setType(dto.type());
        po.setSort(dto.sort() != null ? dto.sort() : 0);
        po.setCreateBy(userId);
        po.setCreateTime(LocalDateTime.now());
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        po.setDelFlag("0");

        memberMapper.insert(po);

        // 更新项目成员数量
        updateMemberCount(dto.projectId());

        log.info("Project member created, id={}, projectId={}, userId={}", po.getId(), dto.projectId(), dto.userId());
        return String.valueOf(po.getId());
    }

    /**
     * 批量创建项目成员
     */
    @Transactional
    public void batchCreate(String projectId, List<ProjectMemberCreateDTO> members, String userId) {
        if (members == null || members.isEmpty()) {
            return;
        }

        List<FeOaProjectMemberPO> pos = members.stream()
            .map(dto -> {
                FeOaProjectMemberPO po = new FeOaProjectMemberPO();
                po.setId(IdUtil.getSnowflakeNextId());
                po.setProjectId(projectId);
                po.setStageId(dto.stageId());
                po.setUserId(dto.userId());
                po.setUserName(dto.userName());
                po.setUserPhoto(dto.userPhoto());
                po.setType(dto.type());
                po.setSort(dto.sort() != null ? dto.sort() : 0);
                po.setCreateBy(userId);
                po.setCreateTime(LocalDateTime.now());
                po.setUpdateBy(userId);
                po.setUpdateTime(LocalDateTime.now());
                po.setDelFlag("0");
                return po;
            })
            .toList();

        memberMapper.batchInsert(pos);
        updateMemberCount(projectId);
    }

    /**
     * 更新项目成员
     */
    @Transactional
    public void update(String id, ProjectMemberCreateDTO dto, String userId) {
        FeOaProjectMemberPO po = memberMapper.selectById(SnowflakeIdUtils.parse(id));
        if (po == null) {
            throw new IllegalArgumentException("成员不存在");
        }

        if (dto.userName() != null) po.setUserName(dto.userName());
        if (dto.userPhoto() != null) po.setUserPhoto(dto.userPhoto());
        if (dto.type() != null) po.setType(dto.type());
        if (dto.sort() != null) po.setSort(dto.sort());
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());

        memberMapper.updateById(po);
    }

    /**
     * 删除项目成员
     */
    @Transactional
    public void delete(String id, String userId) {
        FeOaProjectMemberPO po = memberMapper.selectById(SnowflakeIdUtils.parse(id));
        if (po == null) {
            throw new IllegalArgumentException("成员不存在");
        }

        po.setDelFlag("1");
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        memberMapper.updateById(po);

        // 更新项目成员数量
        updateMemberCount(po.getProjectId());
    }

    /**
     * 更新项目成员数量
     */
    private void updateMemberCount(String projectId) {
        long count = memberMapper.selectList(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<FeOaProjectMemberPO>()
                .eq(FeOaProjectMemberPO::getProjectId, projectId)
                .eq(FeOaProjectMemberPO::getDelFlag, "0"))
            .size();

        FeOaProjectPO project = projectMapper.selectById(SnowflakeIdUtils.parse(projectId));
        if (project != null) {
            project.setMemberCount((int) count);
            project.setUpdateTime(LocalDateTime.now());
            projectMapper.updateById(project);
        }
    }

    private ProjectMemberVO toVO(FeOaProjectMemberPO po) {
        return new ProjectMemberVO(
            po.getId() == null ? null : String.valueOf(po.getId()),
            po.getProjectId(),
            po.getStageId(),
            po.getUserId(),
            po.getUserName(),
            po.getUserPhoto(),
            po.getType(),
            po.getSort(),
            po.getCreateTime() != null ? po.getCreateTime().toString() : null
        );
    }
}
