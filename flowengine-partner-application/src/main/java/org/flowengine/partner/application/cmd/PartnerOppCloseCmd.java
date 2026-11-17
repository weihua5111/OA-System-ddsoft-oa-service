package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 商机关闭入参（契约 05 卷 §5.2 POST /partner/opportunity/{id}/close）。
 *
 * <p>20261116-chenweihua：赢单/丢单必须填写原因、经验教训与复盘人，同步生成复盘归档。
 * 动作 cmd 不带 version，副作用只更新 updatedAt。</p>
 */
@Data
public class PartnerOppCloseCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 商机 id（路径传入，控制器回填） */
    private Long id;
    /** 关闭结果 won / lost（必填） */
    private String result;
    /** 赢单/丢单原因（必填） */
    private String reason;
    /** 经验教训（必填） */
    private String lessons;
    /** 复盘人（必填） */
    private String reviewer;
}