package org.flowengine.workflow.domain.model.portal;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 笔记分享领域模型（对应 fe_note_share 表）
 * <p>
 * 字段与 {@code NoteSharePO} 逐字同名同序：DTO 转换与前端 JSON 都按驼峰键取值，改名即破坏 API 契约。
 * <p>
 * 20261013-A0-2 lane A：application 层不再穿透 NoteSharePO，改由本模型承载。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class NoteShare {

    /** 主键ID */
    private Long id;

    /** 笔记ID */
    private Long noteId;

    /** 分享码（唯一标识，用于分享链接） */
    private String shareCode;

    /** 分享标题 */
    private String shareTitle;

    /** 分享类型：link=链接分享，email=邮件分享 */
    private String shareType;

    /** 分享范围：public=公开，private=私密 */
    private String shareScope;

    /** 访问密码（加密） */
    private String accessPassword;

    /** 有效期类型：forever=永久，days=限天数，times=限次数 */
    private String expireType;

    /** 有效期（限天数时表示天数） */
    private Integer expireValue;

    /** 访问次数限制 */
    private Integer maxAccessTimes;

    /** 已访问次数 */
    private Integer accessTimes;

    /** 分享者用户ID */
    private String shareBy;

    /** 分享对象（用户ID或部门ID，逗号分隔） */
    private String shareTo;

    /** 是否启用：0=禁用，1=启用 */
    private Integer enabled;

    /** 实际过期时间 */
    private LocalDateTime expireTime;

    /** 创建时间 */
    private LocalDateTime createTime;
}
