package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerMessage;
import org.flowengine.partner.domain.query.FePartnerMessageQuery;

import java.util.Collection;

/**
 * 站内信仓储端口（契约 05 卷 §5.9 专项族 notify）。
 * 20261116-chenweihua：应用层只依赖本端口，实现见 infrastructure。
 * 站内信只追加不修改、已读态只翻转不删除 ⇒ 无 insert/update/delete，仅分页读 + 标记已读。
 */
public interface FePartnerMessageRepository {

    /** 分页（category/keyword/onlyUnread 过滤；默认 read ASC → createdAt DESC → id ASC） */
    PageResult<FePartnerMessage> selectPage(int pageNum, int pageSize, FePartnerMessageQuery query);

    /** 批量标记已读（只翻转 read=false 的未删除行），返回影响行数 */
    int markRead(Collection<Long> ids);

    /**
     * 全部标记已读（只翻转 read=false 的未删除行），返回影响行数（供成功文案计数）。
     * partnerId 非空时仅该伙伴的未读（不含 partner_id 为 null 的全局公告）；null 时全局所有未读。
     */
    int markAllRead(Long partnerId);
}