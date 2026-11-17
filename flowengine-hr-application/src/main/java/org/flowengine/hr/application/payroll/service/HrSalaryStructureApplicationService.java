package org.flowengine.hr.application.payroll.service;

import org.flowengine.hr.application.payroll.cmd.HrSalaryStructureCmd;
import org.flowengine.hr.application.payroll.query.HrSalaryStructureQuery;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrSalaryStructure;

import java.util.List;

/**
 * 薪资结构应用服务接口（资源 salaryStructure）。
 * 20261117-chenweihua：通用 CRUD 无副作用（B1 裁决红线）——不自动写 changeLog，
 * 结构留痕由前端后台态成对写或 T5 专用端点原子写；结构+薪资项成对写入由前端编排。
 * 被定薪档案引用的结构禁删守卫在前端页面层（salary-structure.vue refCount），照 B0 通用 CRUD 口径服务层不加引用守卫。
 */
public interface HrSalaryStructureApplicationService {

    /** 分页列表（pageSize 上限 500；name 模糊/scope 精确） */
    PageResult<HrSalaryStructure> page(int pageNum, int pageSize, HrSalaryStructureQuery query);

    /** 详情，不存在抛「薪资结构不存在或已删除」 */
    HrSalaryStructure detail(Long id);

    /** 新增（name/scope 必填；itemIds JSON 数组整块），返回主键 */
    Long create(HrSalaryStructureCmd cmd);

    /** 修改（乐观锁：revision 必带；先读后改） */
    void update(HrSalaryStructureCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);
}
