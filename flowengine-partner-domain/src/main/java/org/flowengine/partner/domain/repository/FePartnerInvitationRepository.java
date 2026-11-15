package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerInvitation;
import org.flowengine.partner.domain.query.FePartnerInvitationQuery;

import java.time.LocalDateTime;

/**
 * 伙伴邀请仓储端口（契约 00 卷分层纪律）。
 * 20261115-chenweihua：owner 档，收敛依据 inviter_id。
 *
 * <p><b>刻意不提供 deleteByIds</b>：DELETE /partner/invitation/{ids} 的契约语义是「取消」
 * （置 status=cancelled，记录保留），不是逻辑删除 —— 在端口层杜绝误删。
 */
public interface FePartnerInvitationRepository {

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerInvitation selectById(Long id);

    /**
     * 查同一联系人当前待接受且未过期的邀请（发送查重用），不存在返回 null。
     * 匹配口径：invitee_contact 或 invitee_phone 任一相等（仅比较非空入参）。
     *
     * @param now 过期判定基准时间（expire_time 必须晚于 now 才算未过期）
     */
    FePartnerInvitation selectPendingByContact(String inviteeContact, String inviteePhone, LocalDateTime now);

    /**
     * 分页查。
     *
     * @param scopeInviterId 邀请人收敛：null 表示不收敛（超管 all），非 null 表示 inviter_id = 该值
     */
    PageResult<FePartnerInvitation> selectPage(int pageNum, int pageSize, FePartnerInvitationQuery query,
                                               Long scopeInviterId);

    /** 新增，返回主键 */
    Long insert(FePartnerInvitation entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerInvitation entity);
}