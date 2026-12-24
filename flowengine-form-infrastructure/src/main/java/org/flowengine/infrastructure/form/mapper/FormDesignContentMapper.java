package org.flowengine.infrastructure.form.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.infrastructure.form.persistence.FormDesignContentPO;
import org.flowengine.infrastructure.form.persistence.FormDesignPO;

import java.util.List;

/**
 * 表单设计内容 Mapper 接口
 */
@Mapper
public interface FormDesignContentMapper extends BaseMapper<FormDesignContentPO> {

    /**
     * 根据表单ID查询最新版本内容
     */
    FormDesignContentPO selectLatestByFormId(@Param("formId") Integer formId);

    /**
     * 根据表单ID和版本号查询内容
     */
    FormDesignContentPO selectByFormIdAndVersion(@Param("formId") Integer formId, @Param("formVersion") Integer formVersion);

    /**
     * 统计某表单某版本的数量
     */
    int countByFormIdAndVersion(@Param("formId") Integer formId, @Param("formVersion") Integer formVersion);

    /**
     * 统计某表单的所有版本数量
     */
    int countByFormId(@Param("formId") Integer formId);

    /**
     * 根据表单ID删除所有版本
     */
    int deleteByFormId(@Param("formId") Integer formId);

    /**
     * 分页查询历史版本
     */
    List<FormDesignContentPO> selectByFormIdWithPage(@Param("formId") Integer formId, 
                                                      @Param("offset") int offset, 
                                                      @Param("limit") int limit);

    /**
     * 查询指定表单当前最大版本号（不过滤 del_flag，tenant_id 由多租户拦截器追加）；无记录返回 0
     */
    @Select("SELECT COALESCE(MAX(form_version), 0) FROM form_design_content WHERE form_id = #{formId}")
    int selectMaxVersionByFormId(@Param("formId") Integer formId);
}
