package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerCredit;

import java.util.Collection;

/**
 * 授信台账仓储端口（契约 03 卷通用资源 credit / 附录 A.35，owner 档）。
 * 20261116-chenweihua：授权新建副作用按 partner_id upsert（部分唯一索引保证一伙伴一行）。
 */
public interface FePartnerCreditRepository {

    /** 分页（owner/dept 范围由应用服务收敛后传入过滤） */
    PageResult<FePartnerCredit> page(Integer pageNum, Integer pageSize, Long ownerId, Long deptId,
                                     String keyword, String status, Long partnerId,
                                     String sort, String orderDirection);

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerCredit selectById(Long id);

    /** 按伙伴查唯一台账行（只查未删除），不存在返回 null；授权副作用 upsert 用 */
    FePartnerCredit selectByPartnerId(Long partnerId);

    /** 新增，返回主键 */
    Long insert(FePartnerCredit entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerCredit entity);

    /** 批量逻辑删除，返回影响行数 */
    int deleteByIds(Collection<Long> ids);
}