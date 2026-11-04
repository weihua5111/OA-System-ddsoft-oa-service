package org.flowengine.crm.domain.entity;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import org.flowengine.crm.domain.common.JsonbTextSerializer;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * CRM 跟进记录。
 * 20261026-chenweihua：线索/客户/商机/订单四类业务对象共用一张跟进表，
 * 用 biz_type + biz_id 区分归属 —— 四类对象的跟进语义完全一致，拆成四张表只会让
 * 「按时间看我的全部跟进」变成四次查询的合并。
 *
 * <p><b>biz_name 是冗余列</b>：跟进列表要显示跟进对象名称，读取时直接取冗余列，不回查业务表。
 *
 * <p><b>attachments 落 jsonb 文本</b>：附件随跟进记录整体读写，没有独立生命周期。
 */
@Data
@Accessors(chain = true)
public class FeCrmFollowup implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** lead 线索 / customer 客户 / opportunity 商机 / order 订单 */
    private String bizType;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long bizId;

    /** 冗余的跟进对象名称 */
    private String bizName;

    /** visit 到访 / phone 电话 / wechat 微信 / sms 短信 / email 邮件 / qq QQ / other 其它 */
    private String followType;

    private String content;

    private LocalDateTime followTime;

    private LocalDateTime nextFollowupTime;

    private String nextContent;

    /**
     * 附件列表 JSON 文本 [{id, name, url}]。
     *
     * <p>20261104-chenweihua：必须挂 {@link JsonbTextSerializer} ——
     * 库里按 jsonb 文本存，但契约 §2.1 规定的对外形状是数组。
     * 不挂的话出参是一段带引号的 JSON 文本，前端按数组用（渲染附件列表、
     * 提交编辑时回传）会直接对字符串做数组操作而抛错。
     * 全仓其它 jsonb 文本列（商机 / 订单的 products、team，审批的 formData）都挂了这个序列化器，
     * 只有这里漏了。
     */
    @JsonSerialize(using = JsonbTextSerializer.class)
    private String attachments;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long creatorId;

    private String creatorName;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    private String delFlag;

    private String tenantId;

    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer version;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}
