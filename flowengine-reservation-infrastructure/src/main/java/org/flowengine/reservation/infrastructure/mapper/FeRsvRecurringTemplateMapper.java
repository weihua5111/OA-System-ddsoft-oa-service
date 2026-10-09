package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import org.flowengine.reservation.infrastructure.persistence.FeRsvRecurringTemplatePO;

import java.time.LocalDate;

/**
 * 周期预约模板 Mapper。
 * 20261007-chenweihua：补齐坐标必须条件推进，多实例并发下靠它保证一天只生成一次。
 */
@Mapper
public interface FeRsvRecurringTemplateMapper extends BaseMapper<FeRsvRecurringTemplatePO> {

    /**
     * 条件推进最后生成日期。
     *
     * <p>每日补齐任务是所有实例都会跑的，两个实例同时查到同一条「今天该生成」的模板时
     * 都会去建子单，结果同一天出现重复预约。带谓词后只有先到的实例更新成功（影响行数 1），
     * 后到的拿到 0 并放弃生成——与维保计划的 advanceNextGenerateTime 是同一条纪律。
     *
     * <p><b>谓词用 {@code IS DISTINCT FROM} 而不是 {@code =}</b>：新模板的
     * {@code last_generate_date} 为 NULL，而 {@code NULL = '2026-10-07'} 的结果是 NULL
     * 而不是 true，WHERE 判定不通过，于是新模板永远补不上第一期。
     * 这个缺陷不报错、不打日志，只会表现为「新建的周期模板从没生效过」。
     *
     * <p>已生成到今天时谓词为 false，天然幂等；模板被改期后last_generate_date 仍是过去日期，
     * 也照常放行。
     *
     * @param id    模板主键
     * @param today 本次补齐的日期
     * @return 影响行数；0 表示当天已生成过或模板已停用，本次应放弃
     */
    @Update("UPDATE fe_rsv_recurring_template SET last_generate_date = #{today}, update_time = NOW() "
            + "WHERE id = #{id} AND del_flag = '0' AND status = '0' "
            + "AND last_generate_date IS DISTINCT FROM #{today}")
    int advanceLastGenerateDate(@Param("id") Long id, @Param("today") LocalDate today);
}
