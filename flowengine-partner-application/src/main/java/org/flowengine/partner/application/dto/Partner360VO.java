package org.flowengine.partner.application.dto;

import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.entity.FePartnerChangeLog;
import org.flowengine.partner.domain.entity.FePartnerFollow;
import org.flowengine.partner.domain.entity.FePartnerQualification;
import org.flowengine.partner.domain.entity.FePartnerRelation;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 伙伴 360 视图（契约 01 卷 §1.2 GET /partner/info/360/{id}）。
 * 每表一次 selectByPartnerId 聚合（常数次查询，禁止 N+1）。
 *
 * <p>原 contracts / customers 两段取自 fe_partner_contract_rel，该表已随
 * 「合同主数据唯一权威归 admin」的收敛整体删除（表零行、三端零调用），
 * 因此本视图不再返回这两段。契约 01 卷 §1.2 的响应示例需同步删掉这两个字段。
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