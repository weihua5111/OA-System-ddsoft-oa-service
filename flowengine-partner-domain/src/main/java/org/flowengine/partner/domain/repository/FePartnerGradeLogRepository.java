package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.entity.FePartnerGradeLog;

import java.util.List;

/**
 * 伙伴等级调整流水仓储端口（契约 00 卷分层纪律）。
 * 20261116-chenweihua：<b>只写不改</b>（契约 01 卷 §1.6）——
 * 端口刻意不提供 update / delete 方法，从分层上杜绝「任何人不得 UPDATE/DELETE」被绕过。
 * 调级（POST /partner/info/role/grade）经 insert 留痕，roleId 存 partner_role_type 代码。
 */
public interface FePartnerGradeLogRepository {

    /** 新增调级流水，返回主键 */
    Long insert(FePartnerGradeLog entity);

    /** 查指定伙伴的全部调级流水（只查未删除，按创建时间序） */
    List<FePartnerGradeLog> selectByPartnerId(Long partnerId);
}
