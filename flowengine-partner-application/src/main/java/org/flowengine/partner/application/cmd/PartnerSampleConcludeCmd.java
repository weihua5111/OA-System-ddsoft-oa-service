package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 出具验收结论入参（契约 02 卷 §2.5 POST /partner/sample/conclude，真源 demo/sample.ts concludeSample）。
 *
 * <p>结论双命名兼容：pass(Boolean) 优先；否则 result=passed/failed 映射（契约入参形）；
 * 两者皆无 → 追加错误「请填写验收结论」（后端扩展，契约回填）。动作入参不带 version。</p>
 *
 * @author flowengine
 */
@Data
public class PartnerSampleConcludeCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 送检记录 id（必带） */
    private Long id;
    /** 验收人姓名（必填，不得与送检人相同——不相容职务分离） */
    private String inspector;
    /** 结论（demo 形）：true=合格 false=不合格；优先于 result */
    private Boolean pass;
    /** 结论（契约形）：passed/failed；pass 为空时生效 */
    private String result;
    /** 验收报告附件（必填，演示层文件名占位，后端接 OSS） */
    private String reportUrl;
    /** 不合格原因（不合格必填） */
    private String failReason;
    /** 验证评分 0–100（选填，供绩效取数） */
    private BigDecimal score;
    /** 验收备注（选填） */
    private String note;
}