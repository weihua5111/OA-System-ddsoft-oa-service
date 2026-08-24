package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.workflow.infrastructure.workflow.persistence.OaVStepPO;
import java.util.List;

/**
 * OA虚拟步骤Mapper接口
 */
@Mapper
public interface OaVStepMapper extends BaseMapper<OaVStepPO> {

    /**
     * 根据模型ID查询OA虚拟步骤列表
     */
    List<OaVStepPO> selectByModelId(@Param("modelid") String modelid);

    /**
     * 插入OA虚拟步骤
     */
    int insertOaVStep(@Param("modelid") String modelid,
                      @Param("stepid") String stepid,
                      @Param("vstepid") Integer vstepid,
                      @Param("vstepname") String vstepname,
                      @Param("type") String type,
                      @Param("conditionExpr") String conditionExpr,
                      @Param("assignType") String assignType,
                      @Param("assignValue") String assignValue,
                      @Param("stepConfig") String stepConfig);

    /**
     * 更新OA虚拟步骤
     */
    int updateOaVStep(@Param("id") Long id,
                       @Param("vstepname") String vstepname,
                       @Param("type") String type,
                       @Param("conditionExpr") String conditionExpr,
                       @Param("assignType") String assignType,
                       @Param("assignValue") String assignValue,
                       @Param("stepConfig") String stepConfig);

    /**
     * 删除OA虚拟步骤（软删除）
     */
    int deleteById(@Param("id") Long id);

    /**
     * 根据虚拟步骤ID删除
     */
    int deleteByVStepId(@Param("vstepid") Integer vstepid);

    /**
     * 物理删除：根据模型ID删除所有虚拟步骤
     * 用于彻底删除（authenticDeleteModel）时级联清理
     */
    int deleteByModelId(@Param("modelid") String modelid);
}
