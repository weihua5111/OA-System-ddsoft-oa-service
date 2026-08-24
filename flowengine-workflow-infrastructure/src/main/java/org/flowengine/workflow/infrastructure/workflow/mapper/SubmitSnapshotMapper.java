package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.workflow.infrastructure.workflow.persistence.SubmitSnapshotPO;

import java.util.List;

@Mapper
public interface SubmitSnapshotMapper extends BaseMapper<SubmitSnapshotPO> {

    @Insert("INSERT INTO fe_wf_submit_snapshot(inst_id, task_id, step_id, user_id, action, before_json, after_json, db_state_json, healthy, issues, created_at) VALUES(#{instId}, #{taskId}, #{stepId}, #{userId}, #{action}, #{beforeJson}, #{afterJson}, #{dbStateJson}, #{healthy}, #{issues}, CURRENT_TIMESTAMP)")
    int insertSnapshot(SubmitSnapshotPO po);

    @Select("SELECT id, inst_id, task_id, step_id, user_id, action, before_json, after_json, db_state_json, healthy, issues, created_at FROM fe_wf_submit_snapshot WHERE inst_id = #{instId} ORDER BY created_at DESC")
    List<SubmitSnapshotPO> selectByInstId(@Param("instId") String instId);
}