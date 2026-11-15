package org.flowengine.partner.application.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 质检通用桥接投影（契约附录 A.23，/partner/qualityCheck 简化形）。
 *
 * <p>20261115-chenweihua：与专项完整形（FePartnerQualityCheck）共用 fe_partner_quality_check 表。
 * qcNo=质检单号（按 id 生成），asnNo 关联解析，material=订单首行物料名，
 * sampleSize=检验数量，passRate=(检验−不合格)/检验，result 映射到桥接枚举（pass/concession/reject）。
 */
@Data
@Accessors(chain = true)
public class PartnerQualityCheckBriefDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String id;
    private String qcNo;
    private String asnNo;
    private String material;
    private BigDecimal sampleSize;
    /** 合格率 0–1 */
    private BigDecimal passRate;
    /** pass/concession/reject */
    private String result;
    private String inspector;
    private String date;
}
