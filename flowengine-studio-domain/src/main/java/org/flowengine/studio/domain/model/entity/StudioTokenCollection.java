package org.flowengine.studio.domain.model.entity;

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
 * Studio 变量集合（Design Token）
 * <p>
 * 对应数据库表 studio_token_collection。一个集合含若干模式（如 Light / Dark）
 * 与若干变量；变量的值可以是字面量，也可以是对其他变量的别名引用。
 *
 * @author chenweihua
 */
@Data
@Accessors(chain = true)
@TableName("studio_token_collection")
public class StudioTokenCollection implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID（雪花ID） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 所属项目ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long projectId;

    /** 集合名称 */
    private String collectionName;

    /** 模式列表 JSON 字符串：[{"id":"m1","name":"Light"}] */
    private String modes;

    /** 变量数组 JSON 字符串，值可为字面量或别名引用 */
    private String tokens;

    /** 是否只读：0否 1是（内置集合标记） */
    private String isReadonly;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 逻辑删除标志（0存在 1删除） */
    private String delFlag;
}
