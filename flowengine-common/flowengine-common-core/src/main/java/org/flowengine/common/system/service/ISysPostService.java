package org.flowengine.common.system.service;

import org.flowengine.common.system.domain.SysPost;
import org.flowengine.common.system.domain.bo.SysPostBo;

import java.util.List;

public interface ISysPostService {

    SysPost selectPostById(Long postId);

    List<SysPost> selectPostList(SysPostBo post);

    int insertPost(SysPost post);

    int updatePost(SysPost post);

    int deletePostById(Long postId);
}
