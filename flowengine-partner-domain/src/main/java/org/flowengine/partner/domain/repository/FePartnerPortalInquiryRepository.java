package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPortalInquiry;

import java.util.Collection;

/**
 * 门户询价仓储端口（契约 05 卷 §5.6 专项族 portal）。
 * 20261116-chenweihua：应用层只依赖本端口，实现见 infrastructure。
 * 门户身份裁剪：selectPage 按 partnerId 过滤（非空时）。
 */
public interface FePartnerPortalInquiryRepository {

    /** 分页（partnerId 非空时按门户伙伴身份裁剪） */
    PageResult<FePartnerPortalInquiry> selectPage(int pageNum, int pageSize, Long partnerId);

    /** 按主键查（只查未删除），不存在返回 null */
    FePartnerPortalInquiry selectById(Long id);

    /** 新增，返回主键 */
    Long insert(FePartnerPortalInquiry entity);

    /** 整行更新（乐观锁），返回影响行数：0 表示版本冲突或已删除 */
    int update(FePartnerPortalInquiry entity);

    /** 逻辑删（del_flag 置 1），返回影响行数 */
    int deleteByIds(Collection<Long> ids);
}