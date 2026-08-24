package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.workflow.infrastructure.workflow.persistence.FormDesignPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.FormVersionPO;

import java.util.List;

/**
 * 表单设计Mapper接口
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Mapper
public interface FormDesignMapper extends BaseMapper<FormDesignPO> {

    /**
     * 分页查询表单列表
     */
    @Select("SELECT id, name, code, version, status, description, tenant_id, " +
            "create_by, create_time, update_by, update_time, del_flag, remark " +
            "FROM fe_wf_form_design " +
            "WHERE (del_flag = 0 OR del_flag IS NULL) " +
            "AND (#{name} IS NULL OR name LIKE CONCAT('%', #{name}, '%')) " +
            "AND (#{status} IS NULL OR status = #{status}) " +
            "ORDER BY create_time DESC")
    IPage<FormDesignPO> selectPageByCondition(Page<FormDesignPO> page,
                                              @Param("name") String name,
                                              @Param("status") Integer status);

    /**
     * 根据ID查询表单详情
     */
    @Select("SELECT id, name, code, version, json, status, description, tenant_id, " +
            "create_by, create_time, update_by, update_time, del_flag, remark " +
            "FROM fe_wf_form_design WHERE id = #{id} AND (del_flag = 0 OR del_flag IS NULL)")
    FormDesignPO selectById(@Param("id") Long id);

    /**
     * 根据编码查询表单
     */
    @Select("SELECT id, name, code, version, json, status, description, tenant_id, " +
            "create_by, create_time, update_by, update_time, del_flag, remark " +
            "FROM fe_wf_form_design WHERE code = #{code} AND (del_flag = 0 OR del_flag IS NULL) " +
            "ORDER BY version DESC LIMIT 1")
    FormDesignPO selectByCode(@Param("code") String code);

    /**
     * 查询已部署的表单列表
     */
    @Select("SELECT id, name, code, version, status, description, tenant_id, " +
            "create_by, create_time, update_by, update_time, del_flag, remark " +
            "FROM fe_wf_form_design WHERE status = 1 AND (del_flag = 0 OR del_flag IS NULL) " +
            "ORDER BY name ASC")
    List<FormDesignPO> selectDeployedList();

    /**
     * 获取所有表单编码列表
     */
    @Select("SELECT DISTINCT code, name, id, version FROM fe_wf_form_design " +
            "WHERE (del_flag = 0 OR del_flag IS NULL) " +
            "ORDER BY name ASC")
    List<FormDesignPO> selectAllCodes();

    /**
     * 根据表单ID查询最新版本
     */
    @Select("SELECT MAX(version) FROM fe_wf_form_design WHERE id = #{formId} AND (del_flag = 0 OR del_flag IS NULL)")
    Integer selectMaxVersionByFormId(@Param("formId") Long formId);

    /**
     * 查询表单版本历史
     */
    @Select("SELECT id, form_id, version, json, version_note, create_by, create_time, del_flag " +
            "FROM fe_wf_form_version WHERE form_id = #{formId} AND (del_flag = 0 OR del_flag IS NULL) " +
            "ORDER BY version DESC")
    List<FormVersionPO> selectVersionHistory(@Param("formId") Long formId);

    /**
     * 检查表单编码是否存在
     */
    @Select("SELECT COUNT(*) FROM fe_wf_form_design WHERE code = #{code} AND (del_flag = 0 OR del_flag IS NULL)")
    int countByCode(@Param("code") String code);

    /**
     * 检查表单编码唯一性（排除指定ID）
     */
    @Select("SELECT COUNT(*) FROM fe_wf_form_design WHERE code = #{code} AND id != #{excludeId} AND (del_flag = 0 OR del_flag IS NULL)")
    int countByCodeWithExclude(@Param("code") String code, @Param("excludeId") Long excludeId);

    /**
     * 更新表单状态
     */
    @Update("UPDATE fe_wf_form_design SET status = #{status}, update_time = CURRENT_TIMESTAMP WHERE id = #{id}")
    int updateStatus(@Param("id") Long id, @Param("status") Integer status);

    /**
     * 逻辑删除表单
     */
    @Update("UPDATE fe_wf_form_design SET del_flag = 1, update_time = CURRENT_TIMESTAMP WHERE id = #{id}")
    int deleteById(@Param("id") Long id);

    /**
     * 物理删除表单版本历史
     */
    @Update("UPDATE fe_wf_form_version SET del_flag = 1 WHERE form_id = #{formId}")
    int deleteVersionHistoryByFormId(@Param("formId") Long formId);
}
