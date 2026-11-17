package org.flowengine.hr.application.core.service;

import org.flowengine.hr.application.core.cmd.HrEducationCmd;
import org.flowengine.hr.application.core.query.HrEducationQuery;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrEducation;

import java.util.List;

/**
 * 教育经历应用服务接口（资源 education，员工档案页签）。
 * 20261117-chenweihua：userId 归属字段不可迁移；日期先后校验。
 */
public interface HrEducationApplicationService {

    /** 分页列表（pageSize 上限 500） */
    PageResult<HrEducation> page(int pageNum, int pageSize, HrEducationQuery query);

    /** 详情，不存在抛「教育经历不存在或已删除」 */
    HrEducation detail(Long id);

    /** 新增，返回主键 */
    Long create(HrEducationCmd cmd);

    /** 修改（不碰 userId；乐观锁：revision 必带） */
    void update(HrEducationCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);
}