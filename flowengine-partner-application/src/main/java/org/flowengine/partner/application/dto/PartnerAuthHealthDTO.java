package org.flowengine.partner.application.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 授权健康结论行（契约 03 卷 §3.2 GET /partner/authorization/health）。
 * 20261116-chenweihua：只输出有异常的授权（demo authIssues 过滤 issues.length>0）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PartnerAuthHealthDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 授权编号 */
    private String authNo;

    /** 结构性异常描述列表（5 判定） */
    private List<String> issues;
}
