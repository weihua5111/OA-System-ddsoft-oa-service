package org.flowengine.crm.domain.entity;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * CRM 任务评论（两级回复，免审核）。
 * 20261123-chenweihua：参照信息平台文章评论（info_article_reply）做同一套交互，
 * 但任务评论不做审核 —— 发表即可见，实体上没有 auditStatus。
 *
 * <p>两级回复：一级 replyId 为空，二级 replyId 指向一级评论 ID。
 * 纯 POJO，表映射在 infrastructure 侧 PO + Converter。
 */
@Data
@Accessors(chain = true)
public class FeCrmTaskComment implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花 ID 超过 JS 安全整数，必须以字符串出参 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long taskId;

    /** 父级（一级）评论 ID；一级评论为 null */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long replyId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;

    /** 评论人昵称冗余，列表免回查用户表 */
    private String userName;

    private String content;

    /** 评论附件 JSON 数组文本 [{name,url}]，前端解析渲染（与文章评论同口径） */
    private String fileUrls;

    /** 置顶标志：0否 1是 */
    private String topFlag;

    /** 加精标志：0否 1是 */
    private String eliteFlag;

    /** 采纳标志：0否 1是 */
    private String isAcception;

    private String delFlag;

    private String tenantId;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

    /* ---------------- 展示字段（不落库，分页时批量装配） ---------------- */

    /** 点赞数 */
    private Integer likeNum;

    /** 当前登录人是否已点赞：0否 1是 */
    private String isZan;

    /** 二级子回复（仅一级评论挂载） */
    private List<FeCrmTaskComment> replyChildren;
}