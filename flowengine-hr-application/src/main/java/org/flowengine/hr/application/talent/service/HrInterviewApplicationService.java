package org.flowengine.hr.application.talent.service;

import org.flowengine.hr.application.talent.cmd.HrInterviewCmd;
import org.flowengine.hr.application.talent.query.HrInterviewQuery;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrInterview;

import java.util.List;

/**
 * 面试记录应用服务接口（资源 interview）。
 * 20261117-chenweihua：create 置 scheduled（契约 time 映射 interviewTime）；
 * update 承载状态机（interview.vue INTERVIEW_TRANSITIONS 口径）：仅已排期可编辑排期/登记评价
 * （scheduled→done，评分行/评语门），done→passed/failed 终面裁决；passed/failed 终态冻结；
 * remove 仅已排期可删；通用 CRUD 无副作用不写 changeLog（B1/B2 裁决红线）。
 */
public interface HrInterviewApplicationService {

    /** 分页列表（pageSize 上限 500） */
    PageResult<HrInterview> page(int pageNum, int pageSize, HrInterviewQuery query);

    /** 详情，不存在抛「面试不存在或已删除」 */
    HrInterview detail(Long id);

    /** 新增（引用存在性+轮次/时刻/地点门，状态 scheduled），返回主键 */
    Long create(HrInterviewCmd cmd);

    /** 修改（乐观锁：revision 必带；排期编辑/评价登记/终面裁决按状态门分支） */
    void update(HrInterviewCmd cmd);

    /** 批量逻辑删除（仅已排期可删） */
    void remove(List<Long> ids);
}
