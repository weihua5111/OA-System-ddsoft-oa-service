package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.workflow.infrastructure.workflow.persistence.DraftPO;
import java.util.List;

/**
 * 流程草稿Mapper
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Mapper
public interface DraftMapper extends BaseMapper<DraftPO> {

    /**
     * 根据草稿ID查询
     */
    @Select("SELECT * FROM fe_wf_draft WHERE draft_id = #{draftId} AND del_flag = 0")
    DraftPO selectByDraftId(@Param("draftId") String draftId);

    /**
     * 根据发起人查询草稿列表
     */
    @Select("SELECT * FROM fe_wf_draft WHERE starter = #{starter} AND del_flag = 0 ORDER BY update_time DESC")
    List<DraftPO> selectByStarter(@Param("starter") String starter);

    /**
     * 根据流程Key和发起人查询草稿
     */
    @Select("SELECT * FROM fe_wf_draft WHERE proc_key = #{procKey} AND starter = #{starter} AND del_flag = 0")
    DraftPO selectByProcKeyAndStarter(@Param("procKey") String procKey, @Param("starter") String starter);

    /**
     * 根据业务Key查询草稿
     */
    @Select("SELECT * FROM fe_wf_draft WHERE business_key = #{businessKey} AND del_flag = 0")
    DraftPO selectByBusinessKey(@Param("businessKey") String businessKey);

    /**
     * 物理删除：根据 proc_key 删除该流程所有草稿（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_draft WHERE proc_key = #{procKey}")
    int deleteByProcKey(@Param("procKey") String procKey);
}
