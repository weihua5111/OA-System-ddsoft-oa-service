package org.flowengine.partner.application.cmd;

import lombok.Data;
import org.flowengine.partner.domain.entity.PartnerRoleItem;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 伙伴主档新增/修改入参（契约 01 卷资源 info）。
 * 20261115-chenweihua：HTTP 边界用独立命令对象而非直接绑领域实体 ——
 * 实体带审计列与逻辑删除位，直接暴露等于把 del_flag/tenant_id 交给客户端改。
 *
 * <p><b>系统维护字段不由客户端决定</b>：
 * partnerNo 服务端生成；status 只能经状态机接口流转（通用编辑忽略入参）；
 * lastFollowTime 由跟进记录写入时维护（入参被忽略）；
 * owner_* 归属只能经专用归属动作变更（P0 后续增量），通用编辑不碰。
 *
 * <p>roles/tagIds/categoryIds 在 HTTP 边界是强类型数组（契约形状），
 * 应用层序列化成 JSON 文本落 text 列。
 */
@Data
public class PartnerCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 服务端生成，入参被忽略 */
    private String partnerNo;

    private String name;

    private String shortName;

    private String creditCode;

    private String legalPerson;

    /** 注册资本，单位万元 */
    private BigDecimal registerCapital;

    /** 成立日期，yyyy-MM-dd */
    private String establishDate;

    private String industry;

    private String scale;

    private String province;

    private String city;

    private String address;

    private String website;

    /** 仅新建时生效（默认 potential）；修改时忽略 —— 状态流转走 POST /partner/info/status */
    private String status;

    /** partner_source 枚举，新建默认 manual */
    private String source;

    private Long ownerId;

    private String ownerName;

    private Long deptId;

    private String deptName;

    /** 角色数组（每个角色带自己的 grade） */
    private List<PartnerRoleItem> roles;

    private List<String> tagIds;

    private List<String> categoryIds;

    /** 系统维护：最后跟进时间，客户端入参被忽略 */
    private String lastFollowTime;

    /** 年度合作金额，单位万元 */
    private BigDecimal annualAmount;

    /** 风险评分 0~100 */
    private Integer riskScore;

    /** 乐观锁版本号：修改必带，不匹配报「数据已被其他会话修改，请刷新后重试」 */
    private Integer version;

    private String remark;
}