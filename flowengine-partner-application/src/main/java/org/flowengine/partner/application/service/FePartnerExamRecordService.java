package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerExamRecordCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerExamRecord;
import org.flowengine.partner.domain.query.FePartnerExamRecordQuery;

/**
 * 考试记录应用服务（契约 05 卷 §5.5 专项族 training）。
 * 20261116-chenweihua：结业才可考；通过线 80；最多 3 次；通过后不可重考。
 * record 回考试裁决文案（含通过/未通过 + 剩余机会）。
 */
public interface FePartnerExamRecordService {

    /** 分页 */
    PageResult<FePartnerExamRecord> page(int pageNum, int pageSize, FePartnerExamRecordQuery query);

    /** 考试登记，返回裁决文案 */
    String record(PartnerExamRecordCmd cmd);
}