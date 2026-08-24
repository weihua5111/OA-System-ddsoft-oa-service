package org.flowengine.system.service;

import org.flowengine.system.domain.vo.SysPostVo;
import java.util.List;

/**
 * 岗位服务接口
 *
 * @author 陈伟华
 * @note 20260410-新增：岗位服务接口
 */
public interface ISysPostService {

    List<SysPostVo> selectPostAll();

    SysPostVo selectPostById(Long postId);

    SysPostVo selectPostByPostCode(String postCode);

    int insertPost(SysPostVo post);

    int updatePost(SysPostVo post);

    int deletePostById(Long postId);

    int deletePostByIds(Long[] postIds);

    /**
     * 查询用户所属岗位组
     *
     * @param userId 用户ID
     * @return 岗位列表
     */
    List<SysPostVo> selectPostsByUserId(Long userId);

    List<SysPostVo> selectPostList(SysPostVo post);
}
