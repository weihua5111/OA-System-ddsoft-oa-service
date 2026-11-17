package org.flowengine.hr.application.payroll.service;

import org.flowengine.hr.application.payroll.cmd.HrSocialSchemeCmd;
import org.flowengine.hr.application.payroll.query.HrSocialSchemeQuery;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrSocialScheme;

import java.util.List;

/**
 * 社保公积金方案应用服务接口（资源 socialScheme）。
 * 20261117-chenweihua：同城市同年度唯一（服务层前置查重中文提示）；比率 0-1 校验；
 * 基数非负且下限≤上限（social-scheme.vue schemeError 逐字口径）。
 * 通用 CRUD 无副作用（B1 裁决红线）；被参保登记引用的方案禁删守卫在前端页面层（refCount），照 B0 口径。
 */
public interface HrSocialSchemeApplicationService {

    /** 分页列表（pageSize 上限 500；city 模糊/year 精确） */
    PageResult<HrSocialScheme> page(int pageNum, int pageSize, HrSocialSchemeQuery query);

    /** 详情，不存在抛「社保方案不存在或已删除」 */
    HrSocialScheme detail(Long id);

    /** 新增（城市+年度唯一；比例/基数模型校验），返回主键 */
    Long create(HrSocialSchemeCmd cmd);

    /** 修改（乐观锁：revision 必带；先读后改；城市年度变更重查唯一排除自身） */
    void update(HrSocialSchemeCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);
}
