package org.flowengine.hr.application.core.service;

import org.flowengine.hr.application.core.cmd.HrHeadcountCmd;
import org.flowengine.hr.application.core.query.HrHeadcountQuery;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrHeadcount;

import java.util.List;

/**
 * 编制应用服务接口（资源 headcount）。
 * 20261117-chenweihua：同 (deptId,postId,year) 重复校验；部门×岗位×年度是身份字段不可迁移。
 */
public interface HrHeadcountApplicationService {

    /** 分页列表（pageSize 上限 500） */
    PageResult<HrHeadcount> page(int pageNum, int pageSize, HrHeadcountQuery query);

    /** 详情，不存在抛「编制记录不存在或已删除」 */
    HrHeadcount detail(Long id);

    /** 新增（同部门×岗位×年度查重），返回主键 */
    Long create(HrHeadcountCmd cmd);

    /** 修改（只改 count/reason/remark；乐观锁：revision 必带） */
    void update(HrHeadcountCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);
}