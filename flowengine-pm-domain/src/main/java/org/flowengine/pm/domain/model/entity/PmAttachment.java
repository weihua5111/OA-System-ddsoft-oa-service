package org.flowengine.pm.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** pm_attachment 实体（：PM 通用项目管理） */
@Data
@Accessors(chain = true)
@TableName("pm_attachment")
public class PmAttachment implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花ID，序列化为字符串避免前端精度丢失 */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private Long projectId;
    private String targetType;
    private Long targetId;
    /** 历史 OSS 主键（本部署无 OSS，新链路不再写入，仅保留兼容旧数据） */
    private Long ossId;
    /** 统一上传入口落盘后的相对路径 {module}/{yyyy-MM}/{文件名}（不带前导斜杠），PM 附件下载真源 */
    private String fileHref;
    private String fileName;
    private Long fileSize;
    private Long uploaderId;
    private String uploaderName;

    /** 租户ID（TenantLineInnerInterceptor 自动注入条件，缺列即查不出） */
    private String tenantId;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    /** 逻辑删除（0存在 1删除）：显式过滤，不用 @TableLogic（手动 SqlSessionFactory 下行为不确定） */
    private String delFlag;
}
