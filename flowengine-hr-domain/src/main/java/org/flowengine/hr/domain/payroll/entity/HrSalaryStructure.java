package org.flowengine.hr.domain.payroll.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.hr.domain.common.JsonBlockDeserializer;
import org.flowengine.hr.domain.common.JsonBlockSerializer;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 薪资结构（表 hr_salary_structure，V20261117_08）。
 * 20261117-chenweihua：结构模板，适用人群按序列/部门（scope 描述文本）；
 * itemIds 为薪资项 id 数组 JSON 整块 text（行项目真源为 hr_salary_item.structure_id，本列为其契约投影）。
 *
 * <p>实体直映（@TableName/@TableId ASSIGN_ID，照模块脚手架口径）；
 * id 雪花 Long + ToStringSerializer 字符串出参；JSON 整块 text 列用 String；
 * date 列 LocalDate、timestamp 列 LocalDateTime、numeric 列 BigDecimal、boolean 列 Boolean。
 */
@Data
@Accessors(chain = true)
@TableName("hr_salary_structure")
public class HrSalaryStructure implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 结构名称（标准薪资结构/销售薪资结构等） */
    private String name;

    /** 适用范围描述（契约 scope，如：非销售序列 / 销售序列（D8/D9/D10）） */
    private String scope;

    /** 薪资项 hr_salary_item.id 数组 JSON 文本（契约 itemIds），整块读写 */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String itemIds;

    /** 备注 */
    private String remark;

    /** 逻辑删除标志（0 存在 1 删除；显式 UPDATE，不用 @TableLogic） */
    @JsonIgnore
    private String delFlag;

    /** 租户 id */
    @JsonIgnore
    private String tenantId;

    /** 乐观锁版本号：修改必带，仓储显式 WHERE revision 且 SET revision+1（不用 @Version） */
    private Integer revision;

    @JsonIgnore
    private String createBy;

    @JsonIgnore
    private LocalDateTime createTime;

    @JsonIgnore
    private String updateBy;

    @JsonIgnore
    private LocalDateTime updateTime;
}
