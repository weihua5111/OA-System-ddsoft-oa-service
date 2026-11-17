package org.flowengine.partner.application.service;

import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPortalCourse;

/**
 * 门户课程目录应用服务（契约 05 卷 §5.6 专项族 portal，只读 catalog 仅 list 端点）。
 * 20261116-chenweihua：课程目录是全局静态 catalog（6 门课种子），无创建/修改入口。
 */
public interface FePartnerPortalCourseService {

    /** 课程目录分页（无筛选参数） */
    PageResult<FePartnerPortalCourse> page(int pageNum, int pageSize);
}
