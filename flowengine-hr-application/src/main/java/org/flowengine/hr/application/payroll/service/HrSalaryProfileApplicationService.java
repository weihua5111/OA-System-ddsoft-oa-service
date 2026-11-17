package org.flowengine.hr.application.payroll.service;

import org.flowengine.hr.application.payroll.cmd.HrSalaryProfileCmd;
import org.flowengine.hr.application.payroll.query.HrSalaryProfileQuery;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrSalaryProfile;

import java.util.List;

/**
 * 定薪档案应用服务接口（资源 salaryProfile）。
 * 20261117-chenweihua：每人一条（FR-PAY-02 部分唯一索引兜底 + 服务层前置查重「该员工已有定薪档案，请走调薪」）；
 * create=定薪生首版，update=调薪生新版本（effect_date 链，旧版本不删），currentVersionId 按生效日推导
 * （salary-profile.vue resolveCurrentVersionId：≤今天最新、同日取后写入者、全未来回落）；
 * userId/structureId 创建后不可迁移。通用 CRUD 无副作用（B1 裁决红线）：定薪/调薪留痕归调用方成对写或
 * T5 专用端点原子写（薪资金段掩码照 HrMasks.salary）；薪资展示门控 hr:payroll:salary:view 归 T4 权限层。
 */
public interface HrSalaryProfileApplicationService {

    /** 分页列表（pageSize 上限 500） */
    PageResult<HrSalaryProfile> page(int pageNum, int pageSize, HrSalaryProfileQuery query);

    /** 详情，不存在抛「定薪档案不存在或已删除」 */
    HrSalaryProfile detail(Long id);

    /** 查员工当前定薪档案（每人至多一条；不存在返回 null，T5 核算流水线消费预留） */
    HrSalaryProfile detailByUserId(Long userId);

    /** 定薪（仅在职；一人一档查重；生首版并回填 currentVersionId），返回档案主键 */
    Long create(HrSalaryProfileCmd cmd);

    /** 调薪（乐观锁：revision 必带；生新版本不删旧版；重推 currentVersionId；userId/structureId 不可迁移） */
    void update(HrSalaryProfileCmd cmd);

    /** 批量逻辑删除（仅档案；历史版本链保留不删） */
    void remove(List<Long> ids);
}
