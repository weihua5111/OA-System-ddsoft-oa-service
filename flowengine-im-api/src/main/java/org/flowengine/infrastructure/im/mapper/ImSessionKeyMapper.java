package org.flowengine.infrastructure.im.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.infrastructure.im.po.ImSessionKeyPO;

/**
 * IM会话密钥Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface ImSessionKeyMapper extends BaseMapper<ImSessionKeyPO> {

    /**
     * 根据sessionID和用户ID查询sessionKey
     */
    ImSessionKeyPO selectBySessionAndUser(@Param("sessionId") String sessionId, @Param("userId") String userId);
}
