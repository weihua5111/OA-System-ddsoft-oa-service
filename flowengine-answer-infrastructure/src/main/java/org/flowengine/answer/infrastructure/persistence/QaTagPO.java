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
 * 问答标签持久化对象（qa_tag）——字段与 V20261126_01 迁移列一一对应。
 * name 局部唯一索引（del_flag='0'）；use_count 冗余计数供热门标签排序。
 */
@Data
@Accessors(chain = true)
@TableName("qa_tag")
public class QaTagPO {

    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String name;

    /** 使用次数冗余计数 */
    private Integer useCount;

    private String tenantId;

    /** 逻辑删除标记 char(1)：0 存在 / 1 删除 */
    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}
