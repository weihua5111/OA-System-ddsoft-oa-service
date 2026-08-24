package org.flowengine.workflow.infrastructure.portal.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 笔记分享持久化对象
 * 对应表：fe_note_share
 */
@Data
@TableName("fe_note_share")
public class NoteSharePO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 笔记ID
     */
    private Long noteId;

    /**
     * 分享码（唯一标识，用于分享链接）
     */
    private String shareCode;

    /**
     * 分享标题
     */
    private String shareTitle;

    /**
     * 分享类型：link=链接分享，email=邮件分享
     */
    private String shareType;

    /**
     * 分享范围：public=公开，private=私密
     */
    private String shareScope;

    /**
     * 访问密码（加密）
     */
    private String accessPassword;

    /**
     * 有效期类型：forever=永久，days=限天数，times=限次数
     */
    private String expireType;

    /**
     * 有效期（限天数时表示天数）
     */
    private Integer expireValue;

    /**
     * 访问次数限制
     */
    private Integer maxAccessTimes;

    /**
     * 已访问次数
     */
    private Integer accessTimes;

    /**
     * 分享者用户ID
     */
    private String shareBy;

    /**
     * 分享对象（用户ID或部门ID，逗号分隔）
     */
    private String shareTo;

    /**
     * 是否启用：0=禁用，1=启用
     */
    private Integer enabled;

    /**
     * 实际过期时间
     */
    private LocalDateTime expireTime;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;
}
