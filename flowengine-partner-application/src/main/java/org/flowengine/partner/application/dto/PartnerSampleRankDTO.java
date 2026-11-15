package org.flowengine.partner.application.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;

/**
 * 样品合格率面板排名行（契约 02 卷 §2.5 派生端点 GET /partner/sample/rank，
 * 真源 demo/sample.ts samplePartnerRank）。
 *
 * <p>按合格率升序（差的在前，无结论按 1 处理），其次样品总数降序。
 * partnerId 为字符串雪花（00 卷 ID 铁律）。</p>
 *
 * @author flowengine
 */
@Data
@Accessors(chain = true)
public class PartnerSampleRankDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String partnerId;
    private PartnerSampleStatsDTO stats;
}