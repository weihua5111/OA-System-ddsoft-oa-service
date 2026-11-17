package org.flowengine.hr.application.payroll.service;

import org.flowengine.hr.application.payroll.cmd.HrSalaryItemCmd;
import org.flowengine.hr.application.payroll.query.HrSalaryItemQuery;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrSalaryItem;

import java.util.List;

/**
 * 薪资项应用服务接口（资源 salaryItem）。
 * 20261117-chenweihua：kind 白名单 earning/deduction；同结构内不重名；金额非负 round2；
 * 公式点号变量白名单门照 structure/formula.ts（TC-PAY-01）；structureId 归属不可迁移。
 * 通用 CRUD 无副作用（B1 裁决红线）；被定薪版本引用的薪资项禁删守卫在前端页面层（removedItemBlocked），
 * 照 B0 通用 CRUD 口径服务层不加引用守卫。
 */
public interface HrSalaryItemApplicationService {

    /** 分页列表（pageSize 上限 500） */
    PageResult<HrSalaryItem> page(int pageNum, int pageSize, HrSalaryItemQuery query);

    /** 详情，不存在抛「薪资项不存在或已删除」 */
    HrSalaryItem detail(Long id);

    /** 查结构下全部薪资项（id 升序；结构行项目真源，结构详情/核算流水线消费） */
    List<HrSalaryItem> listByStructureId(Long structureId);

    /** 新增（结构须存在；名称/增减/金额/公式模型校验），返回主键 */
    Long create(HrSalaryItemCmd cmd);

    /** 修改（乐观锁：revision 必带；先读后改；structureId 不可迁移） */
    void update(HrSalaryItemCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);
}
