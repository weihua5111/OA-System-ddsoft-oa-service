package org.flowengine.oaproject.controller.project.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.oaproject.controller.project.dto.ProjectMemberDTO;
import org.flowengine.oaproject.controller.project.service.ProjectMemberService;
import org.flowengine.oaproject.controller.project.vo.ProjectMemberVO;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 项目成员服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
public class ProjectMemberServiceImpl implements ProjectMemberService {

    @Override
    public List<ProjectMemberVO> getMemberList(Long projectId) {
        log.info("[ProjectMemberService] 获取成员列表, projectId={}", projectId);
        return new ArrayList<>();
    }

    @Override
    public Long addMember(Long projectId, ProjectMemberDTO dto, Long userId) {
        log.info("[ProjectMemberService] 添加成员, projectId={}, userId={}", projectId, userId);
        // TODO: 调用Repository保存数据
        return 1L;
    }

    @Override
    public void updateMember(Long memberId, ProjectMemberDTO dto, Long userId) {
        log.info("[ProjectMemberService] 更新成员, memberId={}, userId={}", memberId, userId);
        // TODO: 调用Repository更新数据
    }

    @Override
    public void deleteMember(Long memberId, Long userId) {
        log.info("[ProjectMemberService] 删除成员, memberId={}, userId={}", memberId, userId);
        // TODO: 调用Repository删除数据
    }

    @Override
    public void batchAddMember(Long projectId, List<ProjectMemberDTO> members, Long userId) {
        log.info("[ProjectMemberService] 批量添加成员, projectId={}, count={}, userId={}", projectId, members.size(), userId);
        // TODO: 调用Repository批量保存数据
    }

    @Override
    public void quitProject(Long projectId, Long userId) {
        log.info("[ProjectMemberService] 退出项目, projectId={}, userId={}", projectId, userId);
        // TODO: 调用Repository更新数据
    }
}
