package org.flowengine.domain.service;

import org.flowengine.domain.service.dto.SysPostDTO;

import java.util.List;

/**
 * 岗位领域服务接口
 *
 */
public interface ISysPostDomainService {

    /**
     * 根据用户ID查询岗位列表
     */
    List<SysPostDTO> findPostsByUserId(Long userId);
}
