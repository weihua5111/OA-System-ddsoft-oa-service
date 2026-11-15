package org.flowengine.exam.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 考试管理实体公共基类。
 * <p>
 * 20261115-chenweihua：考试各资源是「嵌套 JSON 文档」（题目含选项/子题、试卷含分节、会话含答案），
 * 采用「可查询标量列 + data 存完整 DTO JSON」混合范式（与 avue_config.option_json 同源）：
 * 标量列建索引供过滤，data 整块读写免 jsonb TypeHandler。子类只声明各自标量列与 @TableName。
 * <p>
 * 逻辑删除不用 @TableLogic、乐观锁不用 @Version：本项目手动创建 SqlSessionFactory，
 * 自动装配行为不确定，统一在仓储层用 QueryWrapper 显式处理（与 avue 模块一致）。
 */
@Data
@Accessors(chain = true)
public abstract class ExamBaseEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID（雪花ID，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 完整 DTO JSON（前端契约形状，整块读写） */
    private String data;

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

    /** 乐观锁版本号（每次成功更新 +1） */
    private Integer version;
}