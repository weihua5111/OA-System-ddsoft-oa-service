package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPortalEnrollment;

import java.util.Collection;
import java.util.List;

/**
 * 课程报名仓储端口（契约 05 卷 §5.6 专项族 portal）。
 * 20261116-chenweihua：应用层只依赖本端口，实现见 infrastructure。
 * 门户身份裁剪：selectPage 按 partnerId 过滤；selectAliveByPartner 供培训闸门统计。
 */
public interface FePartnerPortalEnrollmentRepository {

    /** 分页（partnerId 非空时按门户伙伴身份裁剪） */
    PageResult<FePartnerPortalEnrollment> selectPage(int pageNum, int pageSize, Long partnerId);

    FePartnerPortalEnrollment selectById(Long id);

    /** 某伙伴某课程的全部报名（重复报名校验：是否存在未过期的学习中记录） */
    List<FePartnerPortalEnrollment> selectByPartnerAndCourse(Long partnerId, Long courseId);

    /** 某伙伴全部未删除报名（不分页，供培训闸门有效结业统计） */
    List<FePartnerPortalEnrollment> selectAliveByPartner(Long partnerId);

    /** 全部未删除报名（不分页，供培训闸门总表/指标按伙伴分组聚合，避免 N+1） */
    List<FePartnerPortalEnrollment> selectAlive();

    Long insert(FePartnerPortalEnrollment entity);

    int update(FePartnerPortalEnrollment entity);

    int deleteByIds(Collection<Long> ids);
}
