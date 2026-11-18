package org.flowengine.partner.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.partner.domain.common.JsonTextSerializer;
import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.partner.domain.common.PartnerNumberSerializer;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 伙伴经销授权（契约 03 卷 §3.2 / 附录 A.100.5，真源 demo/authorization.ts Authorization）。
 * 20261116-chenweihua：专项族承接通用资源 authorization 的全部 /partner/authorization/* 路径，
 * A.32 桥接简化形不单独建表，前端切换按投影适配（见 03 卷实现状态节）。
 *
 * <p>regions/lines 为 JSON 数组（text 列承接）；updatedBy/updatedAt 是业务字段
 * （映射 biz_updated_by/biz_updated_at，yyyy-MM-dd），与审计列 update_by/update_time 不同。
 * partnerName 为服务填充的展示冗余（主档 shortName），不落库、Converter 不映射。
 */
@Data
@Accessors(chain = true)
public class FePartnerAuthorization implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 授权编号 AUTH-{年}-{序号4位} */
    private String authNo;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** partner_auth_grade 枚举：exclusive / regional / dealer */
    private String grade;

    /** 授权区域 JSON 数组（可多选） */
    @JsonSerialize(using = JsonTextSerializer.class)
    private String regions;

    /** 授权产品线 JSON 数组（与价盘品类同词汇，跨域一致） */
    @JsonSerialize(using = JsonTextSerializer.class)
    private String lines;

    /** 生效日 yyyy-MM-dd */
    private String validFrom;

    /** 失效日 yyyy-MM-dd */
    private String validTo;

    /** 授信额度（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal creditLimit;

    /** partner_auth_status 枚举：active / expired / suspended / terminated */
    private String status;

    /** 暂停原因（暂停必填，恢复清空） */
    private String suspendReason;

    /** 终止原因（终止必填，留痕） */
    private String terminateReason;

    /** 乐观锁版本号：新建置 1，修改必带 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer version;

    /** 业务更新人（demo updatedBy，映射 biz_updated_by） */
    private String updatedBy;

    /** 业务更新日期 yyyy-MM-dd（demo updatedAt，映射 biz_updated_at） */
    private String updatedAt;

    /** 伙伴展示名（服务按主档 shortName 填充，不落库） */
    private String partnerName;

    private String remark;

    @JsonIgnore
    private String delFlag;

    @JsonIgnore
    private String tenantId;

    @JsonIgnore
    private String createBy;

    @JsonIgnore
    private LocalDateTime createTime;

    @JsonIgnore
    private String updateBy;

    @JsonIgnore
    private LocalDateTime updateTime;
}