package org.flowengine.hr.application.core.service;

import org.flowengine.hr.application.core.cmd.HrWorkExpCmd;
import org.flowengine.hr.application.core.query.HrWorkExpQuery;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrWorkExp;

import java.util.List;

/**
 * 工作经历应用服务接口（资源 workExp，员工档案页签）。
 * 20261117-chenweihua：userId 归属字段不可迁移；日期先后校验。
 */
public interface HrWorkExpApplicationService {

    /** 分页列表（pageSize 上限 500） */
    PageResult<HrWorkExp> page(int pageNum, int pageSize, HrWorkExpQuery query);

    /** 详情，不存在抛「工作经历不存在或已删除」 */
    HrWorkExp detail(Long id);

    /** 新增，返回主键 */
    Long create(HrWorkExpCmd cmd);

    /** 修改（不碰 userId；乐观锁：revision 必带） */
    void update(HrWorkExpCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);
}