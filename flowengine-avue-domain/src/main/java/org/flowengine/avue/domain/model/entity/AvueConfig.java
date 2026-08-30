package org.flowengine.avue.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Avue CRUD 配置实体
 * <p>
 * 对应数据库表 avue_config，存储 Avue CRUD 的 option JSON 配置。
 * 每条记录对应一个可预览的表格实例。
 *
 * @author FlowEngine Team
 */
@Data
@Accessors(chain = true)
@TableName("avue_config")
public class AvueConfig implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID（雪花ID，Jackson 序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 配置名称 */
    private String configName;

    /** 配置描述 */
    private String configDesc;

    /** Avue CRUD option JSON 字符串 */
    private String optionJson;

    /** 状态（0正常 1停用） */
    private String status;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 逻辑删除标志（0存在 1删除） */
    @TableLogic
    private String delFlag;
}
