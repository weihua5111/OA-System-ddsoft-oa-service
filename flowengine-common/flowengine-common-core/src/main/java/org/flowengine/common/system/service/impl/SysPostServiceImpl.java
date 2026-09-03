package org.flowengine.common.system.service.impl;

import org.flowengine.common.system.domain.SysPost;
import org.flowengine.common.system.domain.bo.SysPostBo;
import org.flowengine.common.system.service.ISysPostService;

import java.util.List;

/**
 * System post service implementation (FlowEngine 桥接桩)
 *
 * <p>此类为 FlowEngine 系统的 Post 服务桩实现，仅用于编译兼容性。
 * 实际的 Post 服务由 flowengine-system 模块提供，本类不注册为 Spring Bean。
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class SysPostServiceImpl implements ISysPostService {

    @Override
    public SysPost selectPostById(Long postId) {
        return null;
    }

    @Override
    public List<SysPost> selectPostList(SysPostBo post) {
        return List.of();
    }

    @Override
    public int insertPost(SysPost post) {
        return 0;
    }

    @Override
    public int updatePost(SysPost post) {
        return 0;
    }

    @Override
    public int deletePostById(Long postId) {
        return 0;
    }
}
