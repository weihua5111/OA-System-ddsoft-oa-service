package org.flowengine.crm.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * CRM 产品分类。
 *
 * <p>20261031-chenweihua：自关联的三级分类树（一级 → 二级 → 三级），
 * 对应原型《选择产品》左侧的「产品分类 / 子集分类 / 三级分类」。
 *
 * <p><b>树用 parent_id 自关联而不是固定三张表</b>：分类层级将来多半要加，
 * 固定三张表会让「加一层」变成一次破坏性迁移。
 */
@Data
@Accessors(chain = true)
public class FeCrmProductCategory implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花主键，JSON 侧按字符串输出 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 分类编号 */
    private String categoryNo;

    /** 分类名称 */
    private String categoryName;

    /** 上级分类 id；一级分类为空 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long parentId;

    /** 层级：1 一级 / 2 二级 / 3 三级 */
    private Integer categoryLevel;

    /** 同级排序号 */
    private Integer sortOrder;

    /** 备注 */
    private String remark;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private String delFlag;

    /** 租户号 */
    private String tenantId;

    /** 版本号 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer version;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
