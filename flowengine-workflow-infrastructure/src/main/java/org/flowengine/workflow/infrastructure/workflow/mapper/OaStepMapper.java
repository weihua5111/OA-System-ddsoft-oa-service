package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Delete;
import org.flowengine.workflow.infrastructure.workflow.persistence.OaStepPO;
import java.util.List;

/**
 * OA步骤Mapper接口
 */
@Mapper
public interface OaStepMapper extends BaseMapper<OaStepPO> {

    /**
     * 根据模型ID查询OA步骤列表
     */
    List<OaStepPO> selectByModelId(@Param("modelid") String modelid);

    /**
     * 插入OA步骤
     */
    int insertOaStep(@Param("modelid") String modelid,
                     @Param("stepid") String stepid,
                     @Param("name") String name,
                     @Param("ordnum") Integer ordnum,
                     @Param("vstepid") Integer vstepid);

    /**
     * 更新OA步骤
     */
    int updateOaStep(@Param("id") Long id,
                      @Param("modelid") String modelid,
                      @Param("stepid") String stepid,
                      @Param("name") String name,
                      @Param("ordnum") Integer ordnum,
                      @Param("vstepid") Integer vstepid);

    /**
     * 删除OA步骤（软删除）
     */
    int deleteById(@Param("id") Long id);

    /**
     * 根据模型ID删除所有OA步骤（软删除）
     */
    int deleteByModelId(@Param("modelid") String modelid);

    /**
     * 物理删除：根据模型ID删除所有OA步骤
     * 用于彻底删除（authenticDeleteModel）时级联清理
     */
    int deletePhysicallyByModelId(@Param("modelid") String modelid);
}
