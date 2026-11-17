package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPortalQual;

import java.util.Collection;
import java.util.List;

/**
 * 门户资质仓储端口（契约 05 卷 §5.6 专项族 portal）。
 * 20261116-chenweihua：应用层只依赖本端口，实现见 infrastructure。
 * 门户身份裁剪：selectPage 按 partnerId 过滤（非空时）；selectByPartner 供同名审核中重复判定。
 */
public interface FePartnerPortalQualRepository {

    /** 分页（partnerId 非空时按门户伙伴身份裁剪） */
    PageResult<FePartnerPortalQual> selectPage(int pageNum, int pageSize, Long partnerId);

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerPortalQual selectById(Long id);

    /** 查某伙伴全部未删除资质（供同名 pending 重复判定） */
    List<FePartnerPortalQual> selectByPartner(Long partnerId);

    /** 新增，返回主键 */
    Long insert(FePartnerPortalQual entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerPortalQual entity);

    /** 逻辑删（del_flag 置 1），返回影响行数 */
    int deleteByIds(Collection<Long> ids);
}