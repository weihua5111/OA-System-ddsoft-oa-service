package org.flowengine.hr.application.payroll.service;

import org.flowengine.hr.application.payroll.cmd.HrTaxDeductionCmd;
import org.flowengine.hr.application.payroll.query.HrTaxDeductionQuery;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrTaxDeduction;

import java.util.List;

/**
 * 个税专项附加扣除应用服务接口（资源 taxDeduction）。
 * 20261117-chenweihua：kind 7 类中文枚举白名单（契约冻结逐字）；月度扣除额 >0（round2 后判正）；
 * 同员工同类同年唯一（编辑排除自身）；编辑变更申报口径 reviewed 重置待重审（核算只消费 reviewed 记录），
 * 仅改 reviewed 的审核 toggle 不触发重置。通用 CRUD 无副作用（B1 裁决红线）：申报/审核留痕归调用方成对写；
 * 扣除金额为政策定额非薪资派生，不适用 SALARY_VIEW 掩码口径（tax-deduction.vue 头注 T5 C1 裁决）。
 */
public interface HrTaxDeductionApplicationService {

    /** 分页列表（pageSize 上限 500） */
    PageResult<HrTaxDeduction> page(int pageNum, int pageSize, HrTaxDeductionQuery query);

    /** 详情，不存在抛「专项附加扣除不存在或已删除」 */
    HrTaxDeduction detail(Long id);

    /** 新增（仅在职；白名单/金额/年度/同类同年查重；reviewed 恒 false），返回主键 */
    Long create(HrTaxDeductionCmd cmd);

    /** 修改（乐观锁：revision 必带；口径变更重置 reviewed；userId 不可迁移） */
    void update(HrTaxDeductionCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);
}
