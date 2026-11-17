package org.flowengine.hr.application.talent.service;

import org.flowengine.hr.application.talent.cmd.HrPerfIndicatorCmd;
import org.flowengine.hr.application.talent.query.HrPerfIndicatorQuery;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrPerfIndicator;

import java.util.List;

/**
 * 绩效指标应用服务接口（资源 perfIndicator）。
 * 20261117-chenweihua：dataSource 白名单、名称全库唯一（排除自身）、权重范围 0~100 上限&gt;0 下限≤上限
 * （indicator.vue indicatorFieldsError 口径）；remove 被考核方案引用禁删（方案 KPI 模板失去指标依据）；
 * 指标权重和=100 校验（TalentRules.validateWeights）消费于 perfPlan 引用侧；
 * 通用 CRUD 无副作用不写 changeLog（B1/B2 裁决红线）。
 */
public interface HrPerfIndicatorApplicationService {

    /** 分页列表（pageSize 上限 500） */
    PageResult<HrPerfIndicator> page(int pageNum, int pageSize, HrPerfIndicatorQuery query);

    /** 详情，不存在抛「绩效指标不存在或已删除」 */
    HrPerfIndicator detail(Long id);

    /** 新增（来源/名称唯一/权重范围门），返回主键 */
    Long create(HrPerfIndicatorCmd cmd);

    /** 修改（乐观锁：revision 必带；重校字段门，名称唯一排除自身） */
    void update(HrPerfIndicatorCmd cmd);

    /** 批量逻辑删除（被考核方案引用禁删） */
    void remove(List<Long> ids);
}
