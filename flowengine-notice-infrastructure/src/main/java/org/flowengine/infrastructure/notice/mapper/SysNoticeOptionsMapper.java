package org.flowengine.infrastructure.notice.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.infrastructure.notice.persistence.SysNoticeOptionsPO;
import org.flowengine.notice.domain.model.entity.SysNoticeOptions;

import java.util.List;

/**
 */
@Mapper
public interface SysNoticeOptionsMapper extends BaseMapper<SysNoticeOptionsPO> {

    List<SysNoticeOptions> findList(@Param("userId") String userId, @Param("optionType") String optionType);

    void deleteByUserId(@Param("userId") String userId, @Param("optionType") String optionType);

    void initFromModule(@Param("userId") String userId, @Param("optionType") String optionType,
                        @Param("user") String user);
}
