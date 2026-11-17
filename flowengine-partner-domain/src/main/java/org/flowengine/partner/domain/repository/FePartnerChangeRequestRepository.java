package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerChangeRequest;
import org.flowengine.partner.domain.query.FePartnerChangeRequestQuery;

/**
 * 变更申请仓储端口（契约 05 卷 §5.9 专项族 change）。
 * 20261116-chenweihua：应用层只依赖本端口，实现见 infrastructure。
 * submit/review/implement 三动作 ⇒ insert + update（无 version，不做乐观锁）；无删除端点。
 */
public interface FePartnerChangeRequestRepository {

    /** 分页（partnerId/type/status/impact/keyword 过滤；默认 submittedAt DESC → id ASC） */
    PageResult<FePartnerChangeRequest> selectPage(int pageNum, int pageSize, FePartnerChangeRequestQuery query);

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerChangeRequest selectById(Long id);

    /** 新增，返回主键 */
    Long insert(FePartnerChangeRequest entity);

    /** 整行更新（updateById，无乐观锁），返回影响行数 */
    int update(FePartnerChangeRequest entity);
}