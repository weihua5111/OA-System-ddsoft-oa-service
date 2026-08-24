package org.flowengine.infrastructure.form.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.infrastructure.form.persistence.FormDesignContentPO;
import org.flowengine.infrastructure.form.persistence.FormDesignPO;

import java.util.List;

/**
 * 20260328-陈伟华-表单设计内容 Mapper 接口
 */
@Mapper
public interface FormDesignContentMapper extends BaseMapper<FormDesignContentPO> {

    /**
     * 20260328-陈伟华-根据表单ID查询最新版本内容
     */
    FormDesignContentPO selectLatestByFormId(@Param("formId") Integer formId);

    /**
     * 20260328-陈伟华-根据表单ID和版本号查询内容
     */
    FormDesignContentPO selectByFormIdAndVersion(@Param("formId") Integer formId, @Param("formVersion") Integer formVersion);

    /**
     * 20260328-陈伟华-统计某表单某版本的数量
     */
    int countByFormIdAndVersion(@Param("formId") Integer formId, @Param("formVersion") Integer formVersion);

    /**
     * 20260328-陈伟华-统计某表单的所有版本数量
     */
    int countByFormId(@Param("formId") Integer formId);

    /**
     * 20260328-陈伟华-根据表单ID删除所有版本
     */
    int deleteByFormId(@Param("formId") Integer formId);

    /**
     * 20260328-陈伟华-分页查询历史版本
     */
    List<FormDesignContentPO> selectByFormIdWithPage(@Param("formId") Integer formId, 
                                                      @Param("offset") int offset, 
                                                      @Param("limit") int limit);
}
