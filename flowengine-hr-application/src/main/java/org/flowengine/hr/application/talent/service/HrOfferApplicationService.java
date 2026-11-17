package org.flowengine.hr.application.talent.service;

import org.flowengine.hr.application.talent.cmd.HrOfferCmd;
import org.flowengine.hr.application.talent.query.HrOfferQuery;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrOffer;

import java.util.List;

/**
 * 录用 Offer 应用服务接口（资源 offer）。
 * 20261117-chenweihua：create 置 draft，postId 由职位关联需求推导（防客户端臆造）；
 * 薪资非负有效数字、有效期不得晚于入职日（offer.vue resolveOffer 口径）；
 * 通用 update/remove 仅 draft 可改/可删；送审/发出/接受/拒绝/过期动作与 accepted 入职双投影、
 * 过期门、写入侧留痕薪资掩码均归 T5 专用端点；通用 CRUD 无副作用不写 changeLog（B1/B2 裁决红线）。
 */
public interface HrOfferApplicationService {

    /** 分页列表（pageSize 上限 500） */
    PageResult<HrOffer> page(int pageNum, int pageSize, HrOfferQuery query);

    /** 详情，不存在抛「Offer 不存在或已删除」 */
    HrOffer detail(Long id);

    /** 新增（引用存在性+日期门+薪资门，postId 服务端推导，状态 draft），返回主键 */
    Long create(HrOfferCmd cmd);

    /** 修改（乐观锁：revision 必带；仅草稿可编辑，重校字段/薪资门） */
    void update(HrOfferCmd cmd);

    /** 批量逻辑删除（仅草稿可删） */
    void remove(List<Long> ids);
}
