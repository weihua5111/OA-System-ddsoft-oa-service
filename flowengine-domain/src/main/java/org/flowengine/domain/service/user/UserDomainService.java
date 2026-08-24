package org.flowengine.domain.service.user;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.flowengine.domain.model.user.aggregate.User;
import org.flowengine.domain.model.user.value.UserGender;
import org.flowengine.domain.model.user.value.UserStatus;
import org.springframework.stereotype.Service;

/**
 * 用户领域服务
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
@Service
public class UserDomainService {

    private static final Logger log = LoggerFactory.getLogger(UserDomainService.class);

    /**
     * 创建用户
     */
    public User createUser(String userName, String nickName, String email, String phonenumber,
                         String password, String tenantId, Long deptId, Long operatorUserId) {
        log.debug("创建用户领域对象: userName={}, tenantId={}", userName, tenantId);

        User user = new User();
        user.setTenantId(tenantId);
        user.setDeptId(deptId);
        user.setUserName(userName);
        user.setNickName(nickName);
        user.setEmail(email);
        user.setPhonenumber(phonenumber);
        user.setPassword(password);
        user.setGender(UserGender.UNKNOWN);
        user.setStatus(UserStatus.NORMAL);
        user.setDeleted(false);

        return user;
    }

    /**
     * 检查是否为超级管理员
     */
    public boolean isSuperAdmin(User user) {
        return user != null && "admin".equals(user.getUserName());
    }
}
