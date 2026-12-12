package org.flowengine.superform.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.superform.domain.rule.SuperFormIdRules;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 超级表单实例评论实体
 * <p>
 * 新增评论——内容 + @人员 + 附件 + 标签。
 * 表结构见 script/ddl/postgresql/migrations/V20261108_03__super_form_collab_extend.sql。
 */
@Data
@Accessors(chain = true)
@TableName("super_form_comment")
public class SuperFormComment implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID（雪花ID，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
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

    /** 发表评论的内容准入：空白拒绝（在补姓名等仓储动作之前校验，保持抛出顺序） */
    public static void requireContent(String content) {
        if (StringUtils.isBlank(content)) {
            throw new ServiceException("评论内容不能为空");
        }
    }

    /**
     * 创建缺省：正文 trim、标签空白落空串否则 trim、@人员名单拼接、删除标志落 0。
     * 附件 JSON 与评论人姓名依赖 ObjectMapper/登录上下文，由应用层解析后传入。
     */
    public SuperFormComment initForCreate(Long instanceId, String content, List<String> mentionIds,
                                          List<String> mentionNames, String attachmentsJson, String tag,
                                          String createBy, String createName) {
        return setInstanceId(instanceId)
                .setContent(content.trim())
                .setMentionIds(SuperFormIdRules.join(mentionIds))
                .setMentionNames(SuperFormIdRules.join(mentionNames))
                .setAttachments(attachmentsJson)
                .setTag(StringUtils.isBlank(tag) ? "" : tag.trim())
                .setCreateBy(createBy)
                .setCreateName(createName)
                .setCreateTime(LocalDateTime.now())
                .setDelFlag("0");
    }

    /** 删除准入：评论必须存在且属于本实例，且只能删自己的（两段文案顺序不得调换） */
    public static void requireDeletable(SuperFormComment comment, Long instanceId, String userId) {
        if (comment == null || !Objects.equals(comment.getInstanceId(), instanceId)) {
            throw new ServiceException("评论不存在或已被删除");
        }
        if (!Objects.equals(comment.getCreateBy(), userId)) {
            throw new ServiceException("只能删除自己的评论");
        }
    }

    /** @人员ID列表（逗号分隔拆分，不去重——与协作人集合口径刻意不同） */
    public List<String> mentionIdList() {
        return SuperFormIdRules.split(mentionIds);
    }

    /** @人员姓名列表（与 mentionIdList 同口径） */
    public List<String> mentionNameList() {
        return SuperFormIdRules.split(mentionNames);
    }
}
