package org.flowengine.hr.application.talent.service;

import org.flowengine.hr.application.talent.cmd.HrCourseCmd;
import org.flowengine.hr.application.talent.query.HrCourseQuery;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrCourse;

import java.util.List;

/**
 * 培训课程应用服务接口（资源 course）。
 * 20261117-chenweihua：类别白名单 通用/专业/管理、名称全库唯一（排除自身）、课时&gt;0、学分非负
 * （course.vue courseFieldsError 口径）；remove 被培训计划或报名引用禁删（计划组合与培训记录失去课程依据）；
 * 通用 CRUD 无副作用不写 changeLog（B1/B2 裁决红线）。
 */
public interface HrCourseApplicationService {

    /** 分页列表（pageSize 上限 500） */
    PageResult<HrCourse> page(int pageNum, int pageSize, HrCourseQuery query);

    /** 详情，不存在抛「课程不存在或已删除」 */
    HrCourse detail(Long id);

    /** 新增（类别/名称唯一/课时/学分门），返回主键 */
    Long create(HrCourseCmd cmd);

    /** 修改（乐观锁：revision 必带；重校字段门，名称唯一排除自身） */
    void update(HrCourseCmd cmd);

    /** 批量逻辑删除（被培训计划或报名引用禁删） */
    void remove(List<Long> ids);
}
