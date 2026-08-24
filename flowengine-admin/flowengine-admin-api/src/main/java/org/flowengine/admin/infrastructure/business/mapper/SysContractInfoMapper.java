package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.admin.domain.model.business.entity.SysContractInfo;

import java.util.List;

/**
 * 合同信息Mapper
 */
@Mapper
public interface SysContractInfoMapper extends BaseMapper<SysContractInfo> {

    @Select("SELECT * FROM sys_contract_info WHERE del_flag = 0 ORDER BY create_time DESC")
    List<SysContractInfo> selectAll();

    @Select("SELECT * FROM sys_contract_info WHERE del_flag = 0 AND principal = #{principalId} ORDER BY create_time DESC")
    List<SysContractInfo> selectByPrincipal(@Param("principalId") Long principalId);

    @Select("SELECT * FROM sys_contract_info WHERE del_flag = 0 AND status = '0' ORDER BY create_time DESC")
    List<SysContractInfo> selectRunning();
}
