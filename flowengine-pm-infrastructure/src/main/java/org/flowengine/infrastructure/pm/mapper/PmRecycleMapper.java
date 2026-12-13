package org.flowengine.infrastructure.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.infrastructure.pm.persistence.PmRecyclePO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

/** pm_recycle Mapper（ */
@Mapper
public interface PmRecycleMapper extends BaseMapper<PmRecyclePO> {

    /**
     * pm_activity 由触发器强制 append-only，只有回收站物理清理允许删。
     * 事务级 GUC（set_config 第三参 true）随事务结束自动复位，连接池不会把开关带给下一个请求。
     */
    @Select("SELECT set_config('pm.activity.purge', 'on', true)")
    String allowActivityPurge();
}
