package org.flowengine.admin.domain.model.oa.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * OA评论点赞实体
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("fe_oa_project_comment_like")
public class FeOaCommentLikeEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    private String commentId;
    private Long userId;
    private String userName;
    private LocalDateTime createTime;
}
