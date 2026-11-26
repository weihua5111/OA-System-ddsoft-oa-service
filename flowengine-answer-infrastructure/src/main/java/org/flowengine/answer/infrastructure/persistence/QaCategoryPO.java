package org.flowengine.answer.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 20261126-chenweihua
 * 问答分类持久化对象（qa_category）——字段与 V20261126_01 迁移列一一对应。
 * status char(1)（0 启用 / 1 停用）；删除保护由应用层调 countByCategory 判定。
 */
@Data
@Accessors(chain = true)
@TableName("qa_category")
public class QaCategoryPO {

    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String name;

    /** 展示排序，小值在前 */
    private Integer sort;

    /** char(1)：0 启用 / 1 停用 */
    private String status;

    private String tenantId;

    /** 逻辑删除标记 char(1)：0 存在 / 1 删除 */
    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}
