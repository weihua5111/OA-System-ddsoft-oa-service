package org.flowengine.hr.application.talent.service;

import org.flowengine.hr.application.talent.cmd.HrJobPostingCmd;
import org.flowengine.hr.application.talent.query.HrJobPostingQuery;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrJobPosting;

import java.util.List;

/**
 * 职位发布应用服务接口（资源 jobPosting）。
 * 20261117-chenweihua：create 置 open；通用 update 已关闭职位不可编辑（posting.vue 口径），
 * pause/close 动作归 T5；remove 被面试或 Offer 引用禁删；薪资非负且下限≤上限；
 * 写入侧留痕薪资掩码归 T5、展示门控归 T4；通用 CRUD 无副作用不写 changeLog（B1/B2 裁决红线）。
 */
public interface HrJobPostingApplicationService {

    /** 分页列表（pageSize 上限 500） */
    PageResult<HrJobPosting> page(int pageNum, int pageSize, HrJobPostingQuery query);

    /** 详情，不存在抛「职位不存在或已删除」 */
    HrJobPosting detail(Long id);

    /** 新增（关联需求存在+薪资门，状态 open），返回主键 */
    Long create(HrJobPostingCmd cmd);

    /** 修改（乐观锁：revision 必带；已关闭不可编辑，重校薪资门） */
    void update(HrJobPostingCmd cmd);

    /** 批量逻辑删除（被面试或 Offer 引用禁删） */
    void remove(List<Long> ids);
}
