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
import java.time.LocalDateTime;

/**
 * 专项终端门店（契约 03 卷 §3.3 / 附录 A.100.4，真源 demo/channel.ts TerminalStore）。
 * 20261116-chenweihua：status 取 demo 真源 active/closed/renovating（§3.6 的 normal 为漂移）；
 * lines 为已铺产品线 JSON 数组（sell-out 下单校验依据）；铺货率＝coveredSkus/targetSkus。
 * 契约未提供门店创建端点，运行期数据需运维导入（见 03 卷实现状态节）。
 */
@Data
@Accessors(chain = true)
public class FePartnerTerminalStore implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String storeNo;

    private String name;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    private String region;

    private String city;

    /** partner_store_type 枚举：flagship / specialty / hardware / convenience */
    private String type;

    /** partner_store_status 枚举：active / closed / renovating */
    private String status;

    /** 已铺 SKU 数 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer coveredSkus;

    /** 目标 SKU 数 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer targetSkus;

    /** 已铺产品线 JSON 数组 */
    @JsonSerialize(using = JsonTextSerializer.class)
    private String lines;

    /** 开店日期 yyyy-MM-dd */
    private String openedAt;

    /** 最近报单日期 yyyy-MM-dd（报单成功系统维护） */
    private String lastOrderAt;

    /** 闭店原因（闭店必填，恢复营业清空） */
    private String closeReason;

    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer version;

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