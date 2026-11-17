package org.flowengine.partner.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerExamRecordPO;

/**
 * 20261116-chenweihua
 * 考试记录 Mapper（fe_partner_exam_record，零 XML、零裸 SQL）。
 */
@Mapper
public interface FePartnerExamRecordMapper extends BaseMapper<FePartnerExamRecordPO> {
}