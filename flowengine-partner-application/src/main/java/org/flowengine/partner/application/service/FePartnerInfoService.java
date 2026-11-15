package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.query.FePartnerQuery;

import java.util.List;

/**
 * 伙伴主档应用服务接口（契约 00 卷命名：FePartner{资源}Service + Impl）。
 * 20261115-chenweihua：P0 垂直切片先落通用 CRUD；
 * 状态机 / 360 / stats / 查重 / 合并 / 调级 / health 等专用接口在后续增量补齐（契约 01 卷 §1.2–§1.4）。
 */
public interface FePartnerInfoService {

    /** 分页列表（数据范围按 scope 收敛，pageSize 上限 500） */
    PageResult<FePartner> page(int pageNum, int pageSize, FePartnerQuery query);

    /** 详情，不存在抛「伙伴不存在或已删除」，越权抛 403 */
    FePartner detail(Long id);

    /** 新增，返回主键；编号服务端生成，信用代码唯一 */
    Long create(PartnerCmd cmd);

    /** 修改（乐观锁：version 必带，冲突报固定文案） */
    void update(PartnerCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);
}