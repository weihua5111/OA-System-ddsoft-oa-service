package org.flowengine.infrastructure.persistence.repository.user;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.domain.model.user.aggregate.User;
import org.flowengine.domain.model.user.value.UserGender;
import org.flowengine.domain.model.user.value.UserStatus;
import org.flowengine.domain.repository.user.UserRepository;
import org.flowengine.system.domain.SysUser;
import org.flowengine.system.mapper.SysUserMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 用户仓储实现
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class UserRepositoryImpl implements UserRepository {

    private final SysUserMapper userMapper;

    @Override
    public Optional<User> findById(Long userId) {
        SysUser sysUser = userMapper.selectById(userId);
        return Optional.ofNullable(toDomain(sysUser));
    }

    @Override
    public Optional<User> findByUserName(String userName) {
        SysUser sysUser = userMapper.selectOne(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUserName, userName)
        );
        return Optional.ofNullable(toDomain(sysUser));
    }

    @Override
    public User save(User user) {
        SysUser sysUser = toEntity(user);
        if (user.getId() != null) {
            userMapper.updateById(sysUser);
            log.info("[UserRepository] update: userId={}, userName={}", user.getId(), user.getUserName());
        } else {
            userMapper.insert(sysUser);
            log.info("[UserRepository] insert: userId={}, userName={}", sysUser.getUserId(), user.getUserName());
        }
        return findById(sysUser.getUserId()).orElse(user);
    }

    @Override
    public void deleteById(Long userId) {
        userMapper.deleteById(userId);
        log.info("[UserRepository] delete: userId={}", userId);
    }

    @Override
    public List<User> findByDeptId(Long deptId) {
        List<SysUser> list = userMapper.selectList(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getDeptId, deptId)
                .eq(SysUser::getDelFlag, "0")
        );
        return list.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public List<User> findByTenantId(String tenantId) {
        List<SysUser> list = userMapper.selectList(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getTenantId, tenantId)
                .eq(SysUser::getDelFlag, "0")
        );
        return list.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public boolean existsByUserName(String userName, Long excludeUserId) {
        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysUser>()
            .eq(SysUser::getUserName, userName)
            .eq(SysUser::getDelFlag, "0");
        if (excludeUserId != null) {
            wrapper.ne(SysUser::getUserId, excludeUserId);
        }
        return userMapper.selectCount(wrapper) > 0;
    }

    @Override
    public boolean existsByPhone(String phonenumber, Long excludeUserId) {
        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysUser>()
            .eq(SysUser::getPhonenumber, phonenumber)
            .eq(SysUser::getDelFlag, "0");
        if (excludeUserId != null) {
            wrapper.ne(SysUser::getUserId, excludeUserId);
        }
        return userMapper.selectCount(wrapper) > 0;
    }

    @Override
    public boolean existsByEmail(String email, Long excludeUserId) {
        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysUser>()
            .eq(SysUser::getEmail, email)
            .eq(SysUser::getDelFlag, "0");
        if (excludeUserId != null) {
            wrapper.ne(SysUser::getUserId, excludeUserId);
        }
        return userMapper.selectCount(wrapper) > 0;
    }

    @Override
    public Optional<User> findByPhone(String phone) {
        SysUser sysUser = userMapper.selectOne(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getPhonenumber, phone)
                .eq(SysUser::getDelFlag, "0")
        );
        return Optional.ofNullable(toDomain(sysUser));
    }

    @Override
    public Optional<User> findByEmail(String email) {
        SysUser sysUser = userMapper.selectOne(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getEmail, email)
                .eq(SysUser::getDelFlag, "0")
        );
        return Optional.ofNullable(toDomain(sysUser));
    }

    @Override
    public List<User> findByIds(Set<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        List<SysUser> list = userMapper.selectBatchIds(ids);
        return list.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public List<User> findAll() {
        List<SysUser> list = userMapper.selectList(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getDelFlag, "0")
        );
        return list.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public long countAll() {
        return userMapper.selectCount(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getDelFlag, "0")
        );
    }

    @Override
    public List<User> findAllByStatus(String status) {
        List<SysUser> list = userMapper.selectList(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getStatus, status)
                .eq(SysUser::getDelFlag, "0")
        );
        return list.stream().map(this::toDomain).collect(Collectors.toList());
    }

    private User toDomain(SysUser sysUser) {
        if (sysUser == null) return null;
        User user = new User();
        user.setId(sysUser.getUserId());
        user.setTenantId(sysUser.getTenantId());
        user.setDeptId(sysUser.getDeptId());
        user.setUserName(sysUser.getUserName());
        user.setNickName(sysUser.getNickName());
        user.setUserType(sysUser.getUserType());
        user.setEmail(sysUser.getEmail());
        user.setPhonenumber(sysUser.getPhonenumber());
        if (sysUser.getAvatar() != null) {
            user.setAvatar(String.valueOf(sysUser.getAvatar()));
        }
        user.setPassword(sysUser.getPassword());
        user.setLoginIp(sysUser.getLoginIp());
        user.setLoginDate(toLocalDateTime(sysUser.getLoginDate()));
        user.setRemark(sysUser.getRemark());
        user.setGender(sysUser.getSex() != null ? UserGender.fromCode(sysUser.getSex()) : null);
        user.setStatus(sysUser.getStatus() != null ? UserStatus.fromCode(sysUser.getStatus()) : null);
        user.setDeleted("1".equals(sysUser.getDelFlag()));
        if (sysUser.getCreateBy() != null) {
            user.setCreateBy(String.valueOf(sysUser.getCreateBy()));
        }
        user.setCreateTime(sysUser.getCreateTime());
        if (sysUser.getUpdateBy() != null) {
            user.setUpdateBy(String.valueOf(sysUser.getUpdateBy()));
        }
        user.setUpdateTime(sysUser.getUpdateTime());
        return user;
    }

    private SysUser toEntity(User user) {
        SysUser sysUser = new SysUser();
        if (user.getId() != null) {
            sysUser.setUserId(user.getId());
        }
        sysUser.setTenantId(user.getTenantId());
        sysUser.setDeptId(user.getDeptId());
        sysUser.setUserName(user.getUserName());
        sysUser.setNickName(user.getNickName());
        sysUser.setUserType(user.getUserType());
        sysUser.setEmail(user.getEmail());
        sysUser.setPhonenumber(user.getPhonenumber());
        if (user.getAvatar() != null) {
            try {
                sysUser.setAvatar(Long.parseLong(user.getAvatar()));
            } catch (NumberFormatException e) {
                sysUser.setAvatar(null);
            }
        }
        sysUser.setPassword(user.getPassword());
        sysUser.setLoginIp(user.getLoginIp());
        sysUser.setRemark(user.getRemark());
        sysUser.setDelFlag(user.getDeleted() != null && user.getDeleted() ? "1" : "0");
        if (user.getGender() != null) {
            sysUser.setSex(user.getGender().getCode());
        }
        if (user.getStatus() != null) {
            sysUser.setStatus(user.getStatus().getCode());
        }
        if (user.getCreateBy() != null) {
            try {
                sysUser.setCreateBy(Long.parseLong(user.getCreateBy()));
            } catch (NumberFormatException e) {
                sysUser.setCreateBy(null);
            }
        }
        if (user.getUpdateBy() != null) {
            try {
                sysUser.setUpdateBy(Long.parseLong(user.getUpdateBy()));
            } catch (NumberFormatException e) {
                sysUser.setUpdateBy(null);
            }
        }
        return sysUser;
    }

    private LocalDateTime toLocalDateTime(java.util.Date date) {
        if (date == null) return null;
        return date.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime();
    }
}
