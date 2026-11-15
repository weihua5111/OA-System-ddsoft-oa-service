package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 样品送检入参（契约 02 卷 §2.5 POST /partner/sample，真源 demo/sample.ts submitSample）。
 *
 * <p>prevId 非空即「不合格重新送检」：仅不合格记录可复送、须同一伙伴，round 自动 +1。
 * category 缺省 material；校验失败逐条 join「；」前缀「送检被拦截：」。</p>
 *
 * @author flowengine
 */
@Data
public class PartnerSampleSubmitCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 送检伙伴 id（必选，须有 supplier 角色且非黑名单/退出） */
    private Long partnerId;
    /** 样品名称（必填） */
    private String name;
    /** 类别：material/component/finished/package（缺省 material） */
    private String category;
    /** 规格型号（必填） */
    private String spec;
    /** 送检数量（须≥1） */
    private BigDecimal quantity;
    /** 工艺说明（必填：材质/工艺路线/关键参数） */
    private String processNote;
    /** 送检人姓名（必填） */
    private String submittedBy;
    /** 上一轮记录 id（重新送检时传） */
    private Long prevId;

    /** 归属（可选覆盖，缺省当前登录人/部门） */
    private Long ownerId;
    private String ownerName;
    private Long deptId;
    private String deptName;
}