package org.flowengine.infrastructure.form.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.infrastructure.form.persistence.FormFieldVersionPO;

import java.util.List;

/**
 * 表单字段版本 Mapper 接口
 */
@Mapper
public interface FormFieldVersionMapper extends BaseMapper<FormFieldVersionPO> {

    /**
     * 根据表单ID查询字段版本列表
     */
    List<FormFieldVersionPO> selectByFormId(@Param("formId") String formId);

    /**
     * 根据表单ID和版本号查询
     */
    FormFieldVersionPO selectByFormIdAndVersionNo(@Param("formId") String formId, @Param("versionNo") Integer versionNo);

    /**
     * 查询某表单字段属性当前最大版本号（不过滤 del_flag，tenant_id 由多租户拦截器追加）；无记录返回 0
     */
    @Select("SELECT COALESCE(MAX(version_no), 0) FROM form_field_version "
            + "WHERE form_id = #{formId} AND field_prop = #{fieldProp}")
    int selectMaxVersionNo(@Param("formId") String formId, @Param("fieldProp") String fieldProp);
}
