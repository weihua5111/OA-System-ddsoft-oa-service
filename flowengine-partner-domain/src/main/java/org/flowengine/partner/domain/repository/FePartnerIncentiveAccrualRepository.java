package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerIncentiveAccrual;
import org.flowengine.partner.domain.query.FePartnerIncentiveAccrualQuery;

import java.util.Collection;
import java.util.List;

/**
 * 激励计提单仓储端口（契约 04 卷通用资源 incentiveAccrual / 附录 A.51，owner 档）。
 * 20261116-chenweihua：列表 owner 收敛；引擎覆盖/成本聚合走公司全量方法（不收敛）。
 */
public interface FePartnerIncentiveAccrualRepository {

    /** 分页查（owner/dept 范围由应用服务收敛后传入过滤） */
    PageResult<FePartnerIncentiveAccrual> selectPage(int pageNum, int pageSize, FePartnerIncentiveAccrualQuery query);

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerIncentiveAccrual selectById(Long id);

    /** 按政策查全部未删除计提（覆盖判定用，demo 同源无 period 过滤） */
    List<FePartnerIncentiveAccrual> selectByPolicyId(Long policyId);

    /** 按伙伴查全部未删除计提 */
    List<FePartnerIncentiveAccrual> selectByPartnerId(Long partnerId);

    /** 全部未删除计提（成本聚合用，公司全量） */
    List<FePartnerIncentiveAccrual> selectAll();

    /** 按政策批量逻辑删除（重新计提覆盖旧记录），返回影响行数 */
    int deleteByPolicyId(Long policyId);

    /** 新增，返回主键 */
    Long insert(FePartnerIncentiveAccrual entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerIncentiveAccrual entity);

    /** 批量逻辑删除，返回影响行数 */
    int deleteByIds(Collection<Long> ids);
}
