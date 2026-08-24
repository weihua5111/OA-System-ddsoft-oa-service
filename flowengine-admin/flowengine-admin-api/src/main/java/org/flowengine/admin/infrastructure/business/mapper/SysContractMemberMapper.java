package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.admin.domain.model.business.entity.SysContractMember;

import java.util.List;

/**
 * 合同成员Mapper
 */
@Mapper
public interface SysContractMemberMapper extends BaseMapper<SysContractMember> {

    @Select("SELECT * FROM sys_contract_member WHERE del_flag = 0 AND contract_id = #{contractId}")
    List<SysContractMember> selectByContractId(@Param("contractId") Long contractId);

    @Select("SELECT * FROM sys_contract_member WHERE del_flag = 0 AND user_id = #{userId}")
    List<SysContractMember> selectByUserId(@Param("userId") Long userId);
}
