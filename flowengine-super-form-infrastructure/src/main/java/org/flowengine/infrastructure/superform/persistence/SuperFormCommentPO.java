package org.flowengine.infrastructure.superform.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** super_form_comment 持久化对象（M4 super-form 批：表映射注解只允许出现在基础设施侧，字段集与纯化前实体逐字一致）。 */
@Data
@Accessors(chain = true)
@TableName("super_form_comment")
public class SuperFormCommentPO {

    /** 主键ID（雪花ID） */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 超级表单实例ID */
    private Long instanceId;

    /** 评论正文 */
    private String content;

    /** @人员用户ID（逗号分隔） */
    private String mentionIds;

    /** @人员姓名（逗号分隔） */
    private String mentionNames;

    /** 附件 JSON 数组：[{name,url,size}] */
    private String attachments;

    /** 评论标签（取配置里的评论标签） */
    private String tag;

    /** 评论人用户ID */
    private String createBy;

    /** 评论人姓名 */
    private String createName;

    /** 评论时间 */
    private LocalDateTime createTime;

    /** 逻辑删除标志（0存在 1删除） */
    private String delFlag;
}
