package org.flowengine.community.infrastructure.info.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;
import org.flowengine.community.infrastructure.community.persistence.CommunityBasePO;

import java.time.LocalDateTime;

/**
 * 信息文章操作日志表
 * <p>
 * 一次操作一行，记录新建/编辑/审核/删除的动作、操作人与时间；
 * 审核行额外冗余 audit_status 与 audit_remark，因为文章表上的这两个字段会被
 * 后续编辑重置，只有日志能回答「谁在什么时间审核通过还是不通过、审核内容是什么」。
 *
 * @author flowengine
 * @since JDK 25
 */
@Getter
@Setter
@TableName("info_article_log")
public class InfoArticleLogPO extends CommunityBasePO {

    /** 文章ID */
    private Long articleId;

    /** 文章标题（写入时快照，标题后续被改也能看出当时是哪篇） */
    private String articleTitle;

    /** 操作类型：publish 新建 / update 编辑 / audit 审核 / delete 删除 */
    private String operation;

    /** 操作人ID */
    private String operatorId;

    /** 操作人姓名（写入时冗余，不依赖 sys_user 事后 join） */
    private String operatorName;

    /** 操作发生时间 */
    private LocalDateTime operateTime;

    /** 审核结果：1 通过 / 2 不通过，仅 audit 行有值 */
    private String auditStatus;

    /** 审核意见原文，仅 audit 行有值 */
    private String auditRemark;

    /** 操作补充说明 */
    private String detail;
}
