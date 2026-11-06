package org.flowengine.community.application.info.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

/**
 * 信息文章阅读明细 VO（一篇文章的逐人阅读记录）
 *
 * @author flowengine
 * @since JDK 25
 */
@Getter
@Setter
@Schema(description = "信息文章阅读明细")
public class InfoArticleReadVO {

    /** 阅读人ID */
    private String userId;

    /** 阅读人姓名（join sys_user.nick_name，用户注销时回退阅读记录里的ID） */
    private String userName;

    /** 阅读时间（yyyy-MM-dd HH:mm:ss） */
    private String readTime;
}
