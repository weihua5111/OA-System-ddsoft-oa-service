package org.flowengine.reservation.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 门户文案多语言条目。
 * 20261007-chenweihua：对应 fe_rsv_portal_i18n。
 *
 * <p>与 {@link FeRsvPortal} 上的三张 JSON 文案表并存而非替代，原因是检索方式不同：
 * 门户表上的 navLabels 等是一次性整体下发给前端渲染的，落在 JSON 列里省一次关联；
 * 而后台配置页要做的是「按语言+分组列出全部文案键供逐条编辑」，那是分页与模糊查询，
 * 走 JSON 列只能全表捞出来在内存里过滤。两种访问模式各有合适的存储形态，不该强行统一。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_portal_i18n")
public class FeRsvPortalI18n implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long portalId;

    /** 语言码：zh-CN / en-US 等 */
    private String lang;

    /** 文案分组：nav 导航 / action 动作 / status 状态 / field 字段 */
    private String labelGroup;

    private String labelKey;

    private String labelValue;

    private String status;

    /** 逻辑删除标记，理由同 {@link FeRsvPortal#getDelFlag()} */
    private String delFlag;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
