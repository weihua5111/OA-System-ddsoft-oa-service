package org.flowengine.infrastructure.service.system;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.system.domain.vo.SysPostVo;
import org.flowengine.system.service.ISysPostService;
import org.flowengine.domain.service.ISysPostDomainService;
import org.flowengine.domain.service.dto.SysPostDTO;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 系统岗位领域服务实现
 *
 * @author 陈伟华
 * @date 2026-04-08
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysPostDomainServiceImpl implements ISysPostDomainService {

    private final ISysPostService postService;

    @Override
    public List<SysPostDTO> findPostsByUserId(Long userId) {
        List<SysPostVo> voList = postService.selectPostsByUserId(userId);
        return voList.stream().map(this::toDTO).toList();
    }

    private SysPostDTO toDTO(SysPostVo vo) {
        SysPostDTO dto = new SysPostDTO();
        dto.setPostId(vo.getPostId());
        dto.setDeptId(vo.getDeptId());
        dto.setPostCode(vo.getPostCode());
        dto.setPostName(vo.getPostName());
        dto.setPostCategory(vo.getPostCategory());
        dto.setStatus(vo.getStatus());
        return dto;
    }
}