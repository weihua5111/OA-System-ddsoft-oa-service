package org.flowengine.superform.domain.model.entity;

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
 * 超级表单实例分享关系实体
 * <p>
 * 新增分享能力——实例可分享给指定人员，被分享人可阅读该实例。
 * 表结构见 script/ddl/postgresql/migrations/V20261108_03__super_form_collab_extend.sql。
 */
@Data
@Accessors(chain = true)
@TableName("super_form_instance_share")
public class SuperFormInstanceShare implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID（雪花ID，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 超级表单实例ID */
    private Long instanceId;

    /** 被分享人用户ID */
    private String userId;

    /** 分享人用户ID */
    private String sharedBy;

    /** 分享时间 */
    private LocalDateTime createTime;

    /** 逻辑删除标志（0存在 1删除） */
    private String delFlag;

    /** 分享缺省：登记被分享人/分享人，删除标志落 0（主键由 MP 雪花回填，不在此设置） */
    public SuperFormInstanceShare initForShare(Long instanceId, String userId, String sharedBy) {
        return setInstanceId(instanceId)
                .setUserId(userId)
                .setSharedBy(sharedBy)
                .setCreateTime(LocalDateTime.now())
                .setDelFlag("0");
    }
}
