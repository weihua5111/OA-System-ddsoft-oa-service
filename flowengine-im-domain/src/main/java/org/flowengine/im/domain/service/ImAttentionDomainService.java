package org.flowengine.im.domain.service;

import org.flowengine.im.domain.model.aggregate.ImAttention;

import java.util.List;

/**
 * IM关注/好友领域服务接口
 * 定义关注关系相关的核心业务逻辑
 *
 * @author 陈伟华
 */
public interface ImAttentionDomainService {

    ImAttention addAttention(String fromId, String toUserId);

    void cancelAttention(String fromId, String toUserId);

    List<ImAttention> getAttentionList(String userId);

    List<String> getAddGroupUserIds(String userId);

    boolean isAttention(String fromId, String toUserId);

    List<String> getMutualAttentionUserIds(String userId);
}
