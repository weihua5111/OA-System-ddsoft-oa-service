package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerDealRegistration;
import org.flowengine.partner.domain.query.FePartnerDealRegistrationQuery;

import java.util.Collection;
import java.util.List;

/**
 * 商机报备快照仓储端口（契约 05 卷 §5.1 桥接 dealReg / 附录 A.44，owner 档）。
 * 20261116-chenweihua：owner/dept 范围由应用服务收敛到 query.ownerId/deptId 后传入。
 */
public interface FePartnerDealRegistrationRepository {

    /** 分页查（owner/dept 范围由应用服务收敛后传入过滤） */
    PageResult<FePartnerDealRegistration> selectPage(int pageNum, int pageSize, FePartnerDealRegistrationQuery query);

    /** 按伙伴名称精确查全部商机报备（只查未删除，create_time DESC、id DESC），供生态伙伴工作台名称源下推；null/空白返回空列表 */
    List<FePartnerDealRegistration> selectByPartner(String partner);

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerDealRegistration selectById(Long id);

    /** 新增，返回主键 */
    Long insert(FePartnerDealRegistration entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerDealRegistration entity);

    /** 批量逻辑删除，返回影响行数 */
    int deleteByIds(Collection<Long> ids);
}