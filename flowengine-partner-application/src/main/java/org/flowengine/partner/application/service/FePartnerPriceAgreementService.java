package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerPriceAgreementCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPriceAgreement;
import org.flowengine.partner.domain.query.FePartnerPriceAgreementQuery;

import java.util.List;

/**
 * 价格协议应用服务（契约 02 卷 §2.1 通用资源 priceAgreement / 附录 A.20）。
 *
 * <p>srm.vue 通用实体工作区消费的独立 owner 档，接口形状统一
 * GET list / GET {id} / POST / PUT / DELETE。无状态字段。</p>
 *
 * @author flowengine
 */
public interface FePartnerPriceAgreementService {

    /** 分页列表（owner 档 scope=mine/dept/all，pageSize 上限 500） */
    PageResult<FePartnerPriceAgreement> page(int pageNum, int pageSize, FePartnerPriceAgreementQuery query);

    /** 详情，不存在抛「价格协议不存在或已删除」 */
    FePartnerPriceAgreement detail(Long id);

    /** 新增，返回主键；必填 material/supplier/price/validTo */
    Long create(PartnerPriceAgreementCmd cmd);

    /** 修改（乐观锁：version 必带，冲突报固定文案；null 字段不改） */
    void update(PartnerPriceAgreementCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);
}