package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.partner.application.service.FePartnerPortalCourseService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPortalCourse;
import org.flowengine.partner.domain.repository.FePartnerPortalCourseRepository;
import org.springframework.stereotype.Service;

/**
 * 门户课程目录应用服务（契约 05 卷 §5.6 专项族 portal，只读 catalog）。
 * 20261116-chenweihua：只注入 Repository 端口；课程目录无派生字段，直接分页返回。
 */
@Service("partnerPortalCourseService")
@RequiredArgsConstructor
public class FePartnerPortalCourseServiceImpl implements FePartnerPortalCourseService {

    private final FePartnerPortalCourseRepository courseRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;

    @Override
    public PageResult<FePartnerPortalCourse> page(int pageNum, int pageSize) {
        int size = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        int num = pageNum <= 0 ? 1 : pageNum;
        return courseRepository.selectPage(num, size);
    }
}
