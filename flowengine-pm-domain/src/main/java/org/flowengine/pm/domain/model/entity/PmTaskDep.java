package org.flowengine.pm.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.core.exception.ServiceException;

/** pm_task_dep 实体（：PM 通用项目管理） */
@Data
@Accessors(chain = true)
@TableName("pm_task_dep")
public class PmTaskDep implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花ID，序列化为字符串避免前端精度丢失 */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private Long projectId;
    private Long predId;
    private Long succId;
    private String depType;
    private Integer lagDays;

    /** 租户ID（TenantLineInnerInterceptor 自动注入条件，缺列即查不出） */
    private String tenantId;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    /** 逻辑删除（0存在 1删除）：显式过滤，不用 @TableLogic（手动 SqlSessionFactory 下行为不确定） */
    private String delFlag;

    /** 20261212-chenweihua：依赖类型白名单自任务服务收进实体；缺省 FS，大小写敏感（与 MS Project 记法一致） */
    public static String normalizeType(String depType) {
        String type = depType == null ? "FS" : depType;
        if (!List.of("FS", "SS", "FF", "SF").contains(type)) {
            throw new ServiceException("依赖类型只能是 FS/SS/FF/SF");
        }
        return type;
    }
}
