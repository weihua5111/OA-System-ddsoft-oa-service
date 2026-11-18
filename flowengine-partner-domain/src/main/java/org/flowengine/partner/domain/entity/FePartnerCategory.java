package org.flowengine.partner.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.partner.domain.common.PartnerNumberSerializer;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 伙伴分类树（契约 01 卷资源 category，表 fe_partner_category）。
 * 20261115-chenweihua：采购品类 / 渠道类型双树（type 区分），根节点 parentId 为 null。
 *
 * <p><b>company 档</b>：公司级基础字典，跨部门共享，豁免 owner 收敛（契约 01 卷 §1.1/§1.6）。
 *
 * <p>纯 POJO，不带 MyBatis 注解；表映射在 infrastructure 侧 FePartnerCategoryPO + Converter。
 * 对外字段以附录 A.11 为准（id/parentId/name/code/type/sort），remark 与审计列不进对外 DTO。
 * 日期/雪花 id 口径同主档：id/parentId 字符串出参，审计列 @JsonIgnore。
 */
@Data
@Accessors(chain = true)
public class FePartnerCategory implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 父分类 id（根节点为 null），字符串出参 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long parentId;

    private String name;

    /** 分类编码（同 type 内唯一） */
    private String code;

    /** partner_category_type 枚举：purchase / channel */
    private String type;

    /** 排序号 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer sort;

    /** 乐观锁版本号：新建置 1，修改必带 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer version;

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