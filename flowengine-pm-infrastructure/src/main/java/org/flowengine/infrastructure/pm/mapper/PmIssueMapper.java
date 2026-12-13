package org.flowengine.infrastructure.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.infrastructure.pm.persistence.PmIssuePO;
import org.apache.ibatis.annotations.Mapper;

/** pm_issue Mapper（ */
@Mapper
public interface PmIssueMapper extends BaseMapper<PmIssuePO> {
}
