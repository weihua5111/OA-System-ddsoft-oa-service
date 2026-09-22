package org.flowengine.studio.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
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
 * Studio 变量（全局 / 页面；local 不落库）
 * <p>
 * 对应表 studio_variable。value 字符串化，真实类型见 valueType。
 *
 * 20260923-chenweihua
 *
 * @author chenweihua
 */
@Data
@Accessors(chain = true)
@TableName("studio_variable")
public class StudioVariable implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long projectId;

    /** 页面变量所属页；全局为 null */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long pageId;

    /** global / page */
    private String scope;

    private String name;

    /** 字符串化后的值 */
    private String value;

    /** text|number|boolean|color */
    private String valueType;

    private Integer sortNo;
    private Integer revision;

    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;

    /** 前端临时 ID（不落库），语义同 StudioEvent.tempId */
    @TableField(exist = false)
    private String tempId;
}
