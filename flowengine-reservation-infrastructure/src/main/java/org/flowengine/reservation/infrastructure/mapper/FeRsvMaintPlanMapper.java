package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import org.flowengine.reservation.infrastructure.persistence.FeRsvMaintPlanPO;

import java.time.LocalDateTime;

/**
 * 巡检/ 预防性维护计划 Mapper。
 * 20261007-chenweihua：下次生成时间必须条件推进，多实例并发下靠它保证一轮只生成一次。
 */
@Mapper
public interface FeRsvMaintPlanMapper extends BaseMapper<FeRsvMaintPlanPO> {

    /**
     * 条件推进下次生成时间。
     *
     * <p>巡检任务是所有实例都会跑的定时任务，两个实例同时查到同一条「该生成了」的计划时，
     * 都会去生成工单，结果同一台设备出现两份重复工单。
     * 带 {@code next_generate_time = #{expect}} 谓词后，
     * 只有先到的那个实例能更新成功（影响行数 1），后到的拿到 0 并放弃生成——
     * 这与时段库存的 advanceCursor 是同一条纪律，只是协调的对象不同。
     *
     * <p>用 {@code <=} 而非 {@code =}：expect 由读到的值原样带回，
     * 但要容忍「期望时间已过期」的情况——若写成 =，计划因故停用一个月后再启用时，
     * 下次生成时间早已是过去某一刻，与新算出的值不等，导致永远推进不了、任务再也不跑。
     *
     * @param id     计划主键
     * @param expect 期望的当前下次生成时间
     * @param next   新的下次生成时间
     * @return 影响行数；0 表示已被他人推进，本次应放弃生成
     */
    @Update("UPDATE fe_rsv_maint_plan SET next_generate_time = #{next}, last_generate_time = #{next}, "
            + "update_time = NOW() "
            + "WHERE id = #{id} AND del_flag = '0' AND status = '0' "
            + "AND (next_generate_time IS NULL OR next_generate_time <= #{expect})")
    int advanceNextGenerateTime(@Param("id") Long id,
                                @Param("expect") LocalDateTime expect,
                                @Param("next") LocalDateTime next);
}