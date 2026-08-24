package org.flowengine.infrastructure.form.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.infrastructure.form.persistence.FormFieldVersionPO;

import java.util.List;

/**
 * 20260328-陈伟华-表单字段版本 Mapper 接口
 */
@Mapper
public interface FormFieldVersionMapper extends BaseMapper<FormFieldVersionPO> {

    /**
     * 20260328-陈伟华-根据表单ID查询字段版本列表
     */
    List<FormFieldVersionPO> selectByFormId(@Param("formId") String formId);

    /**
     * 20260328-陈伟华-根据表单ID和版本号查询
     */
    FormFieldVersionPO selectByFormIdAndVersionNo(@Param("formId") String formId, @Param("versionNo") Integer versionNo);
}
