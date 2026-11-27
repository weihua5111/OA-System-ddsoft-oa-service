package org.flowengine.hr.application.payroll.service;

import org.flowengine.hr.application.payroll.cmd.HrSocialEnrollmentCmd;
import org.flowengine.hr.application.payroll.query.HrSocialEnrollmentQuery;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrSocialEnrollment;

import java.util.List;

/**
 * 参保登记应用服务接口（资源 socialEnrollment）。
 * 20261117-chenweihua：create 应用层幂等（FR-PAY-06 口径：scope/参保范围无唯一约束，
 * 同员工在缴参保查重——social-enrollment.vue resolveEnroll「该员工已有在缴参保记录，请先停缴」，
 * 用户级在缴唯一蕴含需求说明同 user+scheme 查重）；基数 socialBaseClamp 钳制落库（TC-PAY-03）；
 * endMonth 空串=在缴原样存取不转 null（T1 COMMENT）；停缴月不得早于起缴月。
 * 通用 CRUD 无副作用（B1 裁决红线）：参保/停缴/基数调整留痕归调用方成对写或 T5 专用端点原子写
 * （基数掩码照 HrMasks.salary）；基数展示门控 hr:payroll:salary:view 归 T4 权限层。
 */
public interface HrSocialEnrollmentApplicationService {

    /** 分页列表（pageSize 上限 500；endMonth 空白不过滤——空串=在缴不作筛选值） */
    PageResult<HrSocialEnrollment> page(int pageNum, int pageSize, HrSocialEnrollmentQuery query);

    /** 详情，不存在抛「参保登记不存在或已删除」 */
    HrSocialEnrollment detail(Long id);

    /** 查员工在缴参保名单（endMonth='' 过滤；T5 核算 enrollmentOf 等价查询预留） */
    List<HrSocialEnrollment> listActiveByUserId(Long userId);

    /** 参保登记（仅在职；在缴查重；基数钳制落库；endMonth 恒 ''），返回主键 */
    Long create(HrSocialEnrollmentCmd cmd);

    /** 修改（乐观锁：revision 必带；基数调整重钳制/停缴 endMonth 校验；userId/schemeId/startMonth 不可迁移） */
    void update(HrSocialEnrollmentCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);
}
