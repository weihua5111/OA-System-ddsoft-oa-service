package org.flowengine.workflow.infrastructure.portal.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 笔记持久化对象
 * 对应表：fe_note
 */
@Data
@TableName("fe_note")
public class NotePO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 笔记标题
     */
    private String title;

    /**
     * 笔记内容（富文本/HTML格式）
     */
    private String content;

    /**
     * 笔记摘要
     */
    private String summary;

    /**
     * 笔记类型：0=富文本，1=Markdown，2=纯文本
     */
    private Integer noteType;

    /**
     * 笔记分类：personal=个人，project=项目，shared=共享
     */
    private String category;

    /**
     * 所属项目ID
     */
    private Long projectId;

    /**
     * 标签ID列表（逗号分隔）
     */
    private String labelIds;

    /**
     * 颜色标签：red, orange, yellow, green, blue, purple, pink
     */
    private String colorTag;

    /**
     * 是否置顶：0=否，1=是
     */
    private Integer isTop;

    /**
     * 是否星标：0=否，1=是
     */
    private Integer isStar;

    /**
     * 访问密码（加密存储）
     */
    private String password;

    /**
     * 可见范围：private=私有，team=团队，public=公开
     */
    private String visibility;

    /**
     * 点赞数
     */
    private Integer likeCount;

    /**
     * 评论数
     */
    private Integer commentCount;

    /**
     * 阅读数
     */
    private Integer viewCount;

    /**
     * 是否已删除：0=未删除，1=已删除
     */
    private Integer delFlag;

    /**
     * 笔记状态：0=草稿，1=已发布
     */
    private Integer status;

    /**
     * 所属用户ID
     */
    private String userId;

    /**
     * 创建者
     */
    private String createBy;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新者
     */
    private String updateBy;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;
}
