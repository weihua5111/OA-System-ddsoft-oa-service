package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.aggregate.ImGroupInvite;

import java.util.Optional;

/**
 * IM 群邀请链接仓储接口（flowengine-im-domain）
 *
 * 20261206-chenweihua：群二维码/邀请链接功能的数据访问契约。
 */
public interface ImGroupInviteRepository {

    /** 按 token 查询邀请记录（无效 token 返回空） */
    Optional<ImGroupInvite> findByToken(String token);

    /**
     * 查询群当前仍然可用的邀请（未过期、未用尽，按创建时间倒序取最新）。
     * 群主/管理员重复打开二维码时复用同一条，保证分享出去的链接稳定不变。
     */
    Optional<ImGroupInvite> findActiveByGroupId(String groupId);

    /** 新增邀请记录 */
    ImGroupInvite save(ImGroupInvite invite);

    /**
     * 使用次数原子加一（带「未用尽」条件，返回 0 表示已被用尽）。
     * 并发入群时靠这一条 UPDATE 保证使用次数不会被超发。
     */
    int increaseUsedCount(String id);
}
