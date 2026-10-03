package org.flowengine.avue.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20261003-chenweihua：Avue 列的取值来源（数据引用）
 * <p>
 * ref_config 只允许结构化字段映射，禁止自由 SQL 片段——运行时拼 SQL 的入口一旦放开，
 * 等于把任意查询能力交给了前端配置，因此列名一律走白名单校验。
 */
@Data
@Accessors(chain = true)
@TableName("avue_field_ref")
public class AvueFieldRef implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String configId;

    /** 列的 prop，与 option.column.prop 对应 */
    private String fieldProp;

    /** dict=数据字典 table=物理表 form=表单字段 */
    private String refType;

    /** JSON：{source,labelField,valueField,filterField,filterValue} */
    private String refConfig;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    private String delFlag;
}
