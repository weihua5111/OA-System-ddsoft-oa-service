package org.flowengine.partner.domain.repository;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPortalCourse;

import java.util.Collection;
import java.util.List;

/**
 * 门户课程目录仓储端口（契约 05 卷 §5.6 专项族 portal）。
 * 20261116-chenweihua：应用层只依赖本端口，实现见 infrastructure。
 * 只读 catalog：selectById 供报名校验、selectAlive 供培训闸门统计；list 无筛选参数。
 */
public interface FePartnerPortalCourseRepository {

    PageResult<FePartnerPortalCourse> selectPage(int pageNum, int pageSize);

    FePartnerPortalCourse selectById(Long id);

    /** 按课程编号查（合规课 CMP-401 按 code 识别，不硬编码 id） */
    FePartnerPortalCourse selectByCode(String code);

    /** 全部未删除课程（不分页，供培训闸门必修统计） */
    List<FePartnerPortalCourse> selectAlive();

    Long insert(FePartnerPortalCourse entity);

    int update(FePartnerPortalCourse entity);

    int deleteByIds(Collection<Long> ids);
}
