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

    /**
     * 逻辑删除标志（0存在 1删除）
     * <p>
     * 注意：不使用 @TableLogic 注解——本项目的 MybatisPlusConfig 手动创建 SqlSessionFactory，
     * 全局 logic-delete-field 配置可能未被 MP 自动装配读取，导致 @TableLogic 行为不确定。
     * 改为在 Repository 层用 LambdaQueryWrapper / LambdaUpdateWrapper 显式处理逻辑删除，
     * 确保跨版本兼容、行为可控。
     */
    private String delFlag;

    /**
     * 乐观锁版本号（每次成功更新 +1）
     * <p>
     * 20261114-chenweihua：配置器是整份覆盖式保存，没有版本号时两个标签页同时保存会互相静默覆盖。
     * 读取时带回该值，更新时原样提交，服务端拿它做 UPDATE 条件；不使用 MP 的 @Version，
     * 因为本项目手动创建 SqlSessionFactory，乐观锁插件是否装配不确定。
     */
    private Integer version;
}
