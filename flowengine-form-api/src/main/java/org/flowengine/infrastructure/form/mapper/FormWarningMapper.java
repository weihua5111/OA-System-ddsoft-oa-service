package org.flowengine.infrastructure.form.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.infrastructure.form.persistence.FormWarningPO;

import java.util.List;

/**
 * 20260328-陈伟华-表单预警 Mapper 接口
 */
@Mapper
public interface FormWarningMapper extends BaseMapper<FormWarningPO> {

    /**
     * 20260328-陈伟华-根据表单ID查询预警列表
     */
    List<FormWarningPO> selectByFormId(@Param("formId") Integer formId);

    /**
     * 20260328-陈伟华-根据表单ID删除预警
     */
    int deleteByFormId(@Param("formId") Integer formId);

    /**
     * 20260328-陈伟华-批量插入预警
     */
    int insertBatch(@Param("list") List<FormWarningPO> warnings);
}
