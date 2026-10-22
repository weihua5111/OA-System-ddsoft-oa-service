package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.community.infrastructure.oa.persistence.ContractLogPO;

/**
 * 合同操作日志 Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface ContractLogMapper extends BaseMapper<ContractLogPO> {
}
