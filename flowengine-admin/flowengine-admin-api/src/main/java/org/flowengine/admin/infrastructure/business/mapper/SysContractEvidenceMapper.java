package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.admin.domain.model.business.entity.SysContractEvidence;

/**
 * 合同纠纷证据Mapper
 *
 * <p>20261106-chenweihua 纯子资源：按纠纷ID取列表 + 单条增删改，MP 条件构造器够用，无 XML。</p>
 */
@Mapper
public interface SysContractEvidenceMapper extends BaseMapper<SysContractEvidence> {
}