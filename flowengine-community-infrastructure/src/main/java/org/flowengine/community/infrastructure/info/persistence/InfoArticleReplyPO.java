package org.flowengine.community.infrastructure.info.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import org.flowengine.community.infrastructure.community.persistence.CommunityBasePO;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 信息回复表（对齐旧表 article_reply_info）
 * <p>
 * 两级回复结构：replyId 为空时为一级回复，否则指向父回复ID。
 *
 * @author flowengine
 * @since JDK 25
 */
@Getter
@Setter
@TableName("info_article_reply")
public class InfoArticleReplyPO extends CommunityBasePO {

    /** 文章ID */
    private String articleId;

    /** 父回复ID(为空表示一级回复) */
    private String replyId;

    /** 回复用户ID */
    private String userId;

    /** 回复用户名 */
    private String userName;

    /** 回复用户头像URL */
    private String userPhoto;

    /** 置顶标志(0否 1是) */
    private String topFlag;

    /** 置顶时间 */
    private LocalDateTime topDate;

    /** 加精标志(0否 1是) */
    private String eliteFlag;

    /** 加精时间 */
    private LocalDateTime eliteDate;

    /** 审核状态(0待审 1通过 2拒绝) */
    private String auditStatus;

    /** 审核时间 */
    private LocalDateTime auditDate;

    /** 审核人ID */
    private String auditUserId;

    /** 是否被采纳为最佳回复(0否 1是) */
    private String isAcception;

    /** 排序号(同级回复内生效) */
    private Integer sort;

    /**
     * 回复附件（JSON 数组文本：[{"name":"文件名","url":"/filemanager/2026-11/xxx.pdf"}]）。
     * 20261107-chenweihua：评论附件落库，原样下发给前端解析渲染。
     */
    private String fileUrls;
}