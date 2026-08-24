package org.flowengine.oaproject.controller.project.service;

import org.flowengine.oaproject.controller.project.dto.ProjectMemberDTO;
import org.flowengine.oaproject.controller.project.vo.ProjectMemberVO;

import java.util.List;

public interface ProjectMemberService {

    List<ProjectMemberVO> getMemberList(Long projectId);

    Long addMember(Long projectId, ProjectMemberDTO dto, Long userId);

    void updateMember(Long memberId, ProjectMemberDTO dto, Long userId);

    void deleteMember(Long memberId, Long userId);

    void batchAddMember(Long projectId, List<ProjectMemberDTO> members, Long userId);

    void quitProject(Long projectId, Long userId);
}
