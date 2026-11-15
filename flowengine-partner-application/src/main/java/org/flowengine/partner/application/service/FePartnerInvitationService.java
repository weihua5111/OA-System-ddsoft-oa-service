package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerInvitationCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerInvitation;
import org.flowengine.partner.domain.query.FePartnerInvitationQuery;

import java.util.List;

/**
 * 伙伴邀请应用服务（契约 01 卷资源 invitation，owner 档）。
 * 20261115-chenweihua：DELETE 语义是「取消」（仅 pending 可取消，置 cancelled 而非逻辑删）。
 */
public interface FePartnerInvitationService {

    /** 分页列表（inviter_id 收敛：超管 all 不收敛，其余收敛到当前 userId） */
    PageResult<FePartnerInvitation> page(int pageNum, int pageSize, FePartnerInvitationQuery query);

    /** 详情（超管放行，否则仅本人邀请可见） */
    FePartnerInvitation detail(Long id);

    /** 发送邀请：格式校验 + 查重 + 生成 token/inviteNo + 有效期（缺省 7 天），返回主键 */
    Long create(PartnerInvitationCmd cmd);

    /** 修改资料（partnerName/roleType/inviteeContact/inviteePhone），不碰状态机与令牌 */
    void update(PartnerInvitationCmd cmd);

    /** 取消邀请（DELETE 语义）：仅 pending 可取消，置 cancelled，记录保留 */
    void cancel(List<Long> ids);
}