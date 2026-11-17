package org.flowengine.partner.application.dto;

import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerChangeLog;
import org.flowengine.partner.domain.entity.FePartnerContractRel;
import org.flowengine.partner.domain.entity.FePartnerFollow;
import org.flowengine.partner.domain.entity.FePartnerQualification;
import org.flowengine.partner.domain.entity.FePartnerRelation;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 伙伴 360 视图（契约 01 卷 §1.2 GET /partner/info/360/{id}）。
 * 20261116-chenweihua：每表一次 selectByPartnerId 聚合（常数次查询，禁止 N+1）；
 * contracts / customers 共用 contractRel 资源，靠 contractType 区分（contract / customer）。
 *
 * <p>srm / drm / prm 为 P1/P2 域空数组占位（前端 partner360.ts 装配层显示「暂无」），
 * 用 {@code List<Object>} 承接，后续域落地后换强类型不改形状。
 */
@Data
@Accessors(chain = true)
public class Partner360VO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主档（含 roles 数组） */
    private FePartner partner;

    /** 资质证照 */
    private List<FePartnerQualification> qualifications;

    /** 合同关联（contractRel 中 contractType='contract' 的行） */
    private List<FePartnerContractRel> contracts;

    /** 客户关联（contractRel 中 contractType='customer' 的行） */
    private List<FePartnerContractRel> customers;

    /** 跟进记录 */
    private List<FePartnerFollow> follows;

    /** 变更流水（只写不改） */
    private List<FePartnerChangeLog> changelogs;

    /** 伙伴间关系 */
    private List<FePartnerRelation> relations;

    /** SRM 域占位（P1/P2） */
    private List<Object> srm;

    /** DRM 域占位（P1/P2） */
    private List<Object> drm;

    /** PRM 域占位（P1/P2） */
    private List<Object> prm;
}