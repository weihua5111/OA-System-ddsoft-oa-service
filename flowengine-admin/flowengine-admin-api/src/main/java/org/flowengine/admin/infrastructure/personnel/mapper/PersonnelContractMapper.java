package org.flowengine.admin.infrastructure.personnel.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.personnel.entity.PersonnelContractPO;
import org.flowengine.admin.web.personnel.dto.ContractQueryDTO;

import java.util.List;

/**
 * 合同 Mapper
 *
 * @author 陈伟华
 * 
 * 注意：XML 中已定义所有查询方法，请使用 XML 版本以获得完整的 resultMap 支持
 */
@Mapper
public interface PersonnelContractMapper extends BaseMapper<PersonnelContractPO> {

    /**
     * 查询所有合同（使用 XML 定义）
     */
    List<PersonnelContractPO> selectAll();

    /**
     * 根据 ID 查询合同（使用 XML 定义）
     */
    PersonnelContractPO selectById(@Param("id") String id);

    /**
     * 根据员工 ID 查询合同（使用 XML 定义）
     */
    List<PersonnelContractPO> selectByEmployeeId(@Param("employeeId") String employeeId);

    /**
     * 根据关键字查询合同（使用 XML 定义）
     */
    List<PersonnelContractPO> selectByKeyword(@Param("keyword") String keyword);

    /**
     * 根据部门 ID 查询合同（使用 XML 定义）
     */
    List<PersonnelContractPO> selectByDepartmentId(@Param("departmentId") Long departmentId);

    /**
     * 根据状态查询合同（使用 XML 定义）
     */
    List<PersonnelContractPO> selectByStatus(@Param("status") String status);

    /**
     * 获取最大合同编号（使用 XML 定义）
     */
    String selectMaxContractNo();

    /**
     * 分页查询
     */
    List<PersonnelContractPO> selectByQuery(@Param("query") ContractQueryDTO query);

    /**
     * 统计总数
     */
    Long countByQuery(@Param("query") ContractQueryDTO query);

    int insert(PersonnelContractPO contract);

    int updateById(PersonnelContractPO contract);

    int deleteById(@Param("id") String id);
}
