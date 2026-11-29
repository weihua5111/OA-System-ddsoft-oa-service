package org.flowengine.application.oa.menu.service;


import org.flowengine.common.redis.utils.RedisUtils;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.common.util.BatchValidationUtils;
import org.flowengine.domain.model.oa.menu.aggregate.OaMenu;
import org.flowengine.domain.model.oa.menu.aggregate.OaMenuType;
import org.flowengine.domain.repository.oa.menu.OaMenuRepository;
import org.flowengine.domain.repository.oa.menu.OaMenuTypeRepository;
import org.flowengine.domain.service.oa.menu.OaMenuCacheService;
import org.flowengine.domain.service.oa.menu.OaMenuDomainService;
import org.flowengine.application.oa.menu.dto.*;
import org.flowengine.application.oa.menu.vo.OaMenuExportVO;
import org.flowengine.application.oa.menu.vo.OaMenuUseVO;
import org.flowengine.application.oa.menu.vo.OaMenuVerifyResultVO;
import org.flowengine.domain.model.oa.menu.vo.MenuUseVO;
import org.flowengine.domain.model.oa.menu.vo.MenuAccessLogVO;
import org.flowengine.domain.model.oa.menu.query.MenuQueryCriteria;
import org.dromara.sms4j.api.SmsBlend;
import org.dromara.sms4j.api.entity.SmsResponse;
import org.dromara.sms4j.core.factory.SmsFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.scheduling.annotation.Async;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.security.SecureRandom;
import java.util.LinkedHashMap;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * OA菜单库应用服务
 * <p>
 * 处理业务领域服务
 *
 * @author ChenWeihua
 * @note 20260411-重构：依赖领域接口 OaMenuCacheService（而非 Infrastructure 具体实现类），
 *       遵循 DDD 依赖倒置原则。Infrastructure 实现通过 Spring AutoConfiguration 自动注入。
 */
@Service
@RequiredArgsConstructor
public class OaMenuAppService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(OaMenuAppService.class);

    private final OaMenuRepository menuRepository;
    private final OaMenuTypeRepository menuTypeRepository;
    private final OaMenuDomainService menuDomainService;
    private final OaMenuCacheService cacheService;
    private final StringRedisTemplate redisTemplate;
    private final PasswordEncoder passwordEncoder;
    private final CacheManager cacheManager;

    private static final String MENU_VERIFY_KEY_PREFIX = "oa:menu:verify:";
    private static final String MENU_VERIFY_SMS_KEY_PREFIX = "oa:menu:sms:";
    private static final String SMS_FAIL_KEY_PREFIX = "oa:menu:sms:fail:";
    private static final long VERIFY_TTL_SECONDS = 1800L; // 30分钟
    private static final long SMS_CODE_TTL_SECONDS = 180L; // 3分钟

    /**
     * 同一手机号校验短信验证码的失败次数上限，达到即作废该验证码。
     * 6 位验证码的取值空间只有 90 万，不限次试错等于把验证环节降级为可枚举。
     */
    @Value("${oa.menu.sms.max-verify-attempts:5}")
    private int smsMaxVerifyAttempts;

    // 安全加固：验证码属于凭据，必须用密码学安全的随机源。
    // Math.random()/Random 是线性同余发生器，观测到若干次输出即可推算后续值，会导致验证码被预测。
    private static final SecureRandom SMS_CODE_RANDOM = new SecureRandom();

    // ==================== 缓存聚合的菜单查询 ====================

    /**
     * 查询菜单列表（数据库级联，含缓存）
     */
    public List<OaMenuDetailDTO> listMenus(OaMenuQueryDTO query) {
        // 使用数据库级联条件查询，避免内存过滤的性能开销
        MenuQueryCriteria criteria = MenuQueryCriteria.builder()
                .menuTypeId(query.menuTypeId())
                .parentId(query.parentId())
                .menuName(query.menuName())
                .menuType(query.menuType())
                .isShow(query.isShow())
                .permission(query.permission())
                .build();

        List<OaMenu> menus = menuRepository.findByQuery(criteria);

        return menus.stream()
                .map(this::toDetailDTO)
                .collect(Collectors.toList());
    }

    /**
     * 获取菜单树（含缓存）
     * <p>
     * 缓存策略：L1 Caffeine（本地）+ L2 Redis（分布式）
     * 菜单变更时通过 @CacheEvict 清除所有相关缓存
     */
    @Cacheable(value = "oa:menu:tree", key = "#menuTypeId")
    public List<OaMenuDetailDTO> getMenuTree(Long menuTypeId) {
        // 先从缓存获取
        Optional<List<OaMenu>> cachedTree = cacheService.getMenuTree(menuTypeId);
        if (cachedTree.isPresent()) {
            return cachedTree.get().stream()
                    .map(this::toDetailDTOWithChildren)
                    .collect(Collectors.toList());
        }

        // 缓存未命中，构建树
        List<OaMenu> tree = menuDomainService.buildMenuTreeByType(menuTypeId);

        // 写入缓存
        if (!tree.isEmpty()) {
            cacheService.putMenuTree(menuTypeId, tree);
        }

        return tree.stream()
                .map(this::toDetailDTOWithChildren)
                .collect(Collectors.toList());
    }

    /**
     * 获取菜单详情（含缓存）
     * <p>
     * 缓存策略：L1 Caffeine（本地）+ L2 Redis（分布式）
     */
    @Cacheable(value = "oa:menu:detail", key = "#menuId")
    public OaMenuDetailDTO getMenuDetail(Long menuId) {
        // 先从缓存获取
        Optional<OaMenu> cachedMenu = cacheService.getMenu(menuId);
        if (cachedMenu.isPresent()) {
            return toDetailDTO(cachedMenu.get());
        }

        // 缓存未命中，从数据库获取
        OaMenu menu = menuRepository.findById(menuId)
                .orElseThrow(() -> new IllegalArgumentException("菜单不存在"));

        // 写入缓存
        cacheService.putMenu(menu);

        return toDetailDTO(menu);
    }

    // ==================== 菜单CRUD操作 ====================

    /**
     * 新增菜单
     */
    @Caching(evict = {
            @CacheEvict(value = "oa:menu:tree", key = "#result.menuTypeId()"),
            @CacheEvict(value = "oa:menu:detail", allEntries = true)
    })
    @Transactional(rollbackFor = Exception.class)
    public OaMenuDetailDTO createMenu(OaMenuSaveDTO dto, String operator) {
        OaMenu menu = new OaMenu();
        menu.create(operator);

        applySaveDTO(menu, dto);

        // 设置父级路径
        if (dto.parentId() != null && dto.parentId() != 0) {
            menu.setParentIds(menuDomainService.buildParentIds(dto.parentId(), null) + dto.parentId() + ",");
        } else {
            menu.setParentId(0L);
            menu.setParentIds("0,");
        }

        OaMenu saved = menuRepository.save(menu);

        log.info("新增菜单成功: menuId={}, menuName={}", saved.getMenuId(), saved.getMenuName());

        return toDetailDTO(saved);
    }

    /**
     * 更新菜单
     */
    @Caching(evict = {
            @CacheEvict(value = "oa:menu:tree", allEntries = true),
            @CacheEvict(value = "oa:menu:detail", allEntries = true)
    })
    @Transactional(rollbackFor = Exception.class)
    public OaMenuDetailDTO updateMenu(OaMenuSaveDTO dto, String operator) {
        OaMenu menu = menuRepository.findById(dto.menuId())
                .orElseThrow(() -> new IllegalArgumentException("菜单不存在"));

        applySaveDTO(menu, dto);

        // 更新父级路径
        if (dto.parentId() != null && dto.parentId() != 0) {
            String parentIds = menuDomainService.buildParentIds(dto.parentId(), null);
            menu.setParentIds(parentIds + dto.parentId() + ",");
        } else {
            menu.setParentId(0L);
            menu.setParentIds("0,");
        }

        OaMenu saved = menuRepository.save(menu);

        log.info("更新菜单成功: menuId={}, menuName={}", saved.getMenuId(), saved.getMenuName());

        return toDetailDTO(saved);
    }

    /**
     * 删除菜单
     */
    @Caching(evict = {
            @CacheEvict(value = "oa:menu:tree", allEntries = true),
            @CacheEvict(value = "oa:menu:detail", allEntries = true)
    })
    @Transactional(rollbackFor = Exception.class)
    public void deleteMenu(Long menuId) {
        OaMenu menu = menuRepository.findById(menuId)
                .orElseThrow(() -> new IllegalArgumentException("菜单不存在"));

        if (!menuDomainService.canDelete(menuId)) {
            throw new IllegalStateException("菜单存在子菜单，无法删除");
        }

        menuRepository.deleteById(menuId);

        log.info("删除菜单成功: menuId={}", menuId);
    }

    /**
     * 更新菜单显示状态
     */
    @Caching(evict = {
            @CacheEvict(value = "oa:menu:tree", allEntries = true),
            @CacheEvict(value = "oa:menu:detail", key = "#menuId")
    })
    @Transactional(rollbackFor = Exception.class)
    public void updateShowStatus(Long menuId, Boolean isShow) {
        OaMenu menu = menuRepository.findById(menuId)
                .orElseThrow(() -> new IllegalArgumentException("菜单不存在"));

        menu.setShowStatus(isShow);
        menuRepository.save(menu);

        log.info("更新菜单显示状态: menuId={}, isShow={}", menuId, isShow);
    }

    // ==================== 批量排序 ====================

    /**
     * 批量修改菜单排序
     */
    // 20261129 P1 治理：缓存失效必须在事务提交后执行，避免回滚后缓存已被清空、
    // 以及并发读把旧数据回填进缓存。@Caching 在方法进入前失效（先于提交），故移除。
    @Transactional(rollbackFor = Exception.class)
    public void batchUpdateSort(OaMenuBatchSortDTO dto, String operator) {
        if (dto.sortList() == null || dto.sortList().isEmpty()) {
            throw new IllegalArgumentException("排序列表不能为空");
        }

        // 验证批量操作大小
        BatchValidationUtils.validateBatchSize(dto.sortList().size(), "批量排序");

        for (OaMenuBatchSortDTO.MenuSortItem item : dto.sortList()) {
            OaMenu menu = menuRepository.findById(item.menuId())
                    .orElseThrow(() -> new IllegalArgumentException("菜单不存在 " + item.menuId()));

            menu.setSort(item.sort());
            menuRepository.save(menu);
        }

        log.info("批量修改菜单排序成功: count={}", dto.sortList().size());

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                Optional.ofNullable(cacheManager.getCache("oa:menu:tree")).ifPresent(org.springframework.cache.Cache::clear);
                Optional.ofNullable(cacheManager.getCache("oa:menu:detail")).ifPresent(org.springframework.cache.Cache::clear);
            }
        });
    }

    // ==================== 多级菜单管理 ====================

    /**
     * 获取多级菜单（含角色选中状态）
     */
    public List<Map<String, Object>> getAllMenusWithRoleSelect(List<Long> typeIds, Long roleId) {
        List<OaMenuType> menuTypes;

        if (typeIds == null || typeIds.isEmpty()) {
            // 查询默认选中的菜单类型
            menuTypes = menuTypeRepository.findAll().stream()
                    .filter(OaMenuType::getIsDefault)
                    .collect(Collectors.toList());
            if (menuTypes.isEmpty()) {
                menuTypes = menuTypeRepository.findAll();
            }
        } else {
            menuTypes = typeIds.stream()
                    .map(menuTypeRepository::findById)
                    .filter(Optional::isPresent)
                    .map(Optional::get)
                    .collect(Collectors.toList());
        }

        // 获取角色已选中的菜单ID
        List<Long> roleSelectedMenuIds = menuDomainService.getRoleMenuIds(roleId);

        List<Map<String, Object>> result = new ArrayList<>();
        for (OaMenuType menuType : menuTypes) {
            List<OaMenu> menuList = menuDomainService.buildMenuTreeByType(menuType.getTypeId());

            Map<String, Object> map = new HashMap<>();
            map.put("chooseMenu", roleSelectedMenuIds);
            map.put("menuTypeName", menuType.getTypeName());
            map.put("menuTypeId", menuType.getTypeId());
            map.put("menuList", menuList);
            result.add(map);
        }

        return result;
    }

    /**
     * 修改多级菜单（批量编辑角色菜单）
     */
    @Caching(evict = {
            @CacheEvict(value = "oa:menu:tree", allEntries = true),
            @CacheEvict(value = "oa:menu:detail", allEntries = true)
    })
    @Transactional(rollbackFor = Exception.class)
    public void modifyRoleMenus(List<OaMenuMultiSetDTO> dtoList, String operator) {
        if (dtoList == null || dtoList.isEmpty()) {
            throw new IllegalArgumentException("菜单配置列表不能为空");
        }

        // 验证批量操作大小
        BatchValidationUtils.validateBatchSize(dtoList.size(), "批量分配菜单");

        for (OaMenuMultiSetDTO dto : dtoList) {
            menuDomainService.saveRoleMenus(dto.roleId(), dto.menuTypeId(), dto.menuIds(), operator);
        }

        log.info("批量修改角色菜单成功: roleId={}, count={}", dtoList.get(0).roleId(), dtoList.size());
    }

    // ==================== 菜单使用对象查询 ====================

    /**
     * 查询菜单可使用的对象（用户/部门/角色）
     */
    public List<OaMenuUseVO> listMenuUseUsers(OaMenuUseQueryDTO query) {
        List<MenuUseVO> domainList = menuDomainService.listMenuUseUsers(query.menuId(), query.type());
        return domainList.stream()
                .map(v -> new OaMenuUseVO(v.id(), v.name(), v.type(), v.createTime()))
                .collect(Collectors.toList());
    }

    /**
     * 更新菜单可使用对象
     */
    @Caching(evict = {
            @CacheEvict(value = "oa:menu:tree", allEntries = true),
            @CacheEvict(value = "oa:menu:detail", key = "#menuId")
    })
    @Transactional(rollbackFor = Exception.class)
    public void updateMenuUseUsers(Long menuId, Integer type, List<String> userIds, String operator) {
        menuDomainService.updateMenuUseUsers(menuId, type, userIds, operator);

        log.info("更新菜单使用对象成功: menuId={}, type={}", menuId, type);
    }

    // ==================== 权限验证 ====================

    /**
     * 验证菜单密码（使用BCrypt安全验证）
     */
    public boolean verifyPassword(Long menuId, OaMenuVerifyDTO dto) {
        return menuDomainService.verifyPassword(menuId, dto.password(), storedPassword -> {
            if (passwordEncoder == null) {
                // 降级：使用明文比较（仅在PasswordEncoder未注入时）
                return storedPassword != null && storedPassword.equals(dto.password());
            }
            return passwordEncoder.matches(dto.password(), storedPassword);
        });
    }

    /**
     * 验证菜单访问权限（返回验证结果）
     */
    public OaMenuVerifyResultVO verifyMenuAccess(Long menuId, Long userId) {
        // 检查缓存中是否已有验证通过状态
        String cachedVerify = redisTemplate.opsForValue().get(MENU_VERIFY_KEY_PREFIX + menuId + ":" + userId);
        if ("1".equals(cachedVerify)) {
            return new OaMenuVerifyResultVO(true, 0, "已缓存的验证通过", null, null);
        }

        OaMenu menu = menuRepository.findById(menuId)
                .orElse(null);

        if (menu == null) {
            return new OaMenuVerifyResultVO(true, 0, "菜单不存在直接通过", null, null);
        }

        Integer verifyType = menu.getVerifyType() != null ? menu.getVerifyType() : 0;

        return switch (verifyType) {
            case 1 -> new OaMenuVerifyResultVO(false, 1, "需要密码验证", null, null); // 密码验证
            case 2 -> { // 用户验证
                boolean hasAccess = menuDomainService.checkUserMenuAccess(menuId, userId);
                yield hasAccess
                        ? new OaMenuVerifyResultVO(true, 2, "用户验证通过", null, null)
                        : new OaMenuVerifyResultVO(false, 2, "无权限", null, null);
            }
            case 3 -> new OaMenuVerifyResultVO(false, 3, "需要部门验证", null, null); // 部门验证
            case 4 -> new OaMenuVerifyResultVO(false, 4, "需要角色验证", null, null); // 角色验证
            default -> new OaMenuVerifyResultVO(true, 0, "通过跳过", null, null); // 无验证
        };
    }

    /**
     * 设置菜单验证通过状态（缓存）
     */
    public void setMenuVerified(Long menuId, Long userId) {
        redisTemplate.opsForValue().set(
                MENU_VERIFY_KEY_PREFIX + menuId + ":" + userId,
                "1",
                VERIFY_TTL_SECONDS,
                TimeUnit.SECONDS
        );
        log.info("设置菜单验证通过缓存: menuId={}, userId={}", menuId, userId);
    }

    /**
     * 清除菜单验证状态
     */
    public void clearMenuVerify(Long menuId) {
        Set<String> keys = RedisUtils.keys(MENU_VERIFY_KEY_PREFIX + menuId + ":*");
        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
            log.info("清除菜单验证缓存: menuId={}", menuId);
        }
    }

    // ==================== 短信验证码 ====================

    /**
     * 发送短信验证码
     */
    public String sendSmsCode(OaMenuSmsCodeDTO dto) {
        // 生成6位验证码（首位非 0，保证始终是 6 位）
        int code = 100000 + SMS_CODE_RANDOM.nextInt(900000);

        // 存入Redis
        redisTemplate.opsForValue().set(
                MENU_VERIFY_SMS_KEY_PREFIX + dto.mobile(),
                String.valueOf(code),
                SMS_CODE_TTL_SECONDS,
                TimeUnit.SECONDS
        );
        // 新验证码对应新的试错预算，否则上一轮被限流的次数会延续到本轮
        redisTemplate.delete(SMS_FAIL_KEY_PREFIX + dto.mobile());

        // 异步发送短信（实际项目中调用短信服务）
        sendSmsAsync(dto.mobile(), code);

        // 安全加固：验证码等同临时凭据，禁止写入日志——有日志查看权限的人可直接绕过验证
        log.info("发送短信验证码成功: mobile={}", dto.mobile());

        return "发送成功";
    }

    /**
     * 验证短信验证码
     */
    public boolean verifySmsCode(String mobile, String code, Long menuId, Long userId) {
        String cachedCode = redisTemplate.opsForValue().get(MENU_VERIFY_SMS_KEY_PREFIX + mobile);

        if (cachedCode == null) {
            log.warn("短信验证码已过期: mobile={}", mobile);
            return false;
        }

        if (!cachedCode.equals(code)) {
            // 安全加固：不得回显正确验证码与用户输入，否则提交任意错误码即可从日志取得正确码
            long failures = incrementSmsFailure(mobile);
            if (failures >= smsMaxVerifyAttempts) {
                // 试错次数用尽即作废验证码，逼迫重新获取，避免 TTL 内被持续枚举
                redisTemplate.delete(MENU_VERIFY_SMS_KEY_PREFIX + mobile);
                redisTemplate.delete(SMS_FAIL_KEY_PREFIX + mobile);
                log.warn("短信验证码连续错误达到上限，已作废: mobile={}", mobile);
                return false;
            }
            log.warn("短信验证码错误: mobile={}, 剩余尝试次数={}", mobile, smsMaxVerifyAttempts - failures);
            return false;
        }

        // 验证通过，设置菜单验证状态
        setMenuVerified(menuId, userId);

        // 删除验证码与试错计数
        redisTemplate.delete(MENU_VERIFY_SMS_KEY_PREFIX + mobile);
        redisTemplate.delete(SMS_FAIL_KEY_PREFIX + mobile);

        log.info("短信验证码验证通过: mobile={}", mobile);
        return true;
    }

    /**
     * 累加校验失败次数。首次累加时才设置过期时间，使计数与验证码同生命周期，
     * 不会因为没有显式清理而在 Redis 里长期滞留。
     */
    private long incrementSmsFailure(String mobile) {
        String key = SMS_FAIL_KEY_PREFIX + mobile;
        Long failures = redisTemplate.opsForValue().increment(key);
        if (failures != null && failures == 1L) {
            redisTemplate.expire(key, SMS_CODE_TTL_SECONDS, TimeUnit.SECONDS);
        }
        return failures == null ? 1L : failures;
    }

    /**
     * 异步发送短信
     */
    @Async
    public void sendSmsAsync(String mobile, int code) {
        try {
            // 使用 sms4j 发送短信验证码
            SmsBlend smsBlend = SmsFactory.getSmsBlend("config1");
            LinkedHashMap<String, String> params = new LinkedHashMap<>();
            params.put("code", String.valueOf(code));
            SmsResponse smsResponse = smsBlend.sendMessage(mobile, null, params);
            if (smsResponse.isSuccess()) {
                // 安全加固：验证码等同临时凭据，异步发送分支同样禁止落日志
                log.info("短信验证码发送成功: mobile={}", mobile);
            } else {
                log.warn("短信验证码发送失败: mobile={}, response={}", mobile, smsResponse.getData());
            }
        } catch (Exception e) {
            log.error("异步发送短信失败: mobile={}", mobile, e);
        }
    }

    // ==================== 菜单访问日志 ====================

    /**
     * 记录菜单访问日志
     */
    @Async
    public void recordMenuAccessLog(OaMenuAccessLogDTO dto) {
        try {
            MenuAccessLogVO logVO = new MenuAccessLogVO(
                    dto.menuId(), dto.userId(), dto.userName(), dto.menuTypeId(),
                    dto.menuTypeName(), dto.menuName(), dto.menuPath(), dto.accessType(),
                    dto.ip(), dto.userAgent(), dto.accessResult(), dto.failReason(),
                    java.time.LocalDateTime.now()
            );
            menuDomainService.saveAccessLog(logVO);
            log.info("记录菜单访问日志: menuId={}, userId={}, result={}",
                    dto.menuId(), dto.userId(), dto.accessResult());
        } catch (Exception e) {
            log.error("记录菜单访问日志失败: menuId={}, userId={}", dto.menuId(), dto.userId(), e);
        }
    }

    // ==================== 菜单面包屑 ====================

    /**
     * 获取菜单面包屑
     */
    public List<OaMenuDetailDTO> getMenuBreadcrumb(Long menuId) {
        List<OaMenu> breadcrumb = menuDomainService.getMenuBreadcrumb(menuId);
        return breadcrumb.stream()
                .map(this::toDetailDTO)
                .collect(Collectors.toList());
    }

    // ==================== 菜单类型操作 ====================

    /**
     * 查询所有菜单类型
     */
    public List<OaMenuTypeDetailDTO> listMenuTypes() {
        return menuTypeRepository.findAll().stream()
                .map(this::toTypeDetailDTO)
                .collect(Collectors.toList());
    }

    /**
     * 获取菜单类型详情
     */
    public OaMenuTypeDetailDTO getMenuTypeDetail(Long typeId) {
        OaMenuType menuType = menuTypeRepository.findById(typeId)
                .orElseThrow(() -> new IllegalArgumentException("菜单类型不存在"));
        return toTypeDetailDTO(menuType);
    }

    /**
     * 新增菜单类型
     */
    @Caching(evict = {
            @CacheEvict(value = "oa:menu:tree", allEntries = true),
            @CacheEvict(value = "oa:menu:detail", allEntries = true)
    })
    @Transactional(rollbackFor = Exception.class)
    public OaMenuTypeDetailDTO createMenuType(OaMenuTypeSaveDTO dto, String operator) {
        // 验证编码唯一性
        if (menuTypeRepository.findByTypeCode(dto.typeCode()).isPresent()) {
            throw new IllegalArgumentException("类型编码已存在");
        }

        OaMenuType menuType = new OaMenuType();
        menuType.create(dto.typeName(), dto.typeCode(), operator);

        if (dto.icon() != null) {
            menuType.setIcon(dto.icon());
        }
        if (dto.sort() != null) {
            menuType.setSort(dto.sort());
        }
        if (dto.remark() != null) {
            menuType.setRemark(dto.remark());
        }

        // 如果设置为默认，先清空其他默认
        if (Boolean.TRUE.equals(dto.isDefault())) {
            menuTypeRepository.clearAllDefault();
            menuType.setAsDefault();
        }

        OaMenuType saved = menuTypeRepository.save(menuType);

        log.info("新增菜单类型成功: typeId={}, typeName={}", saved.getTypeId(), saved.getTypeName());

        return toTypeDetailDTO(saved);
    }

    /**
     * 更新菜单类型
     */
    @Caching(evict = {
            @CacheEvict(value = "oa:menu:tree", allEntries = true),
            @CacheEvict(value = "oa:menu:detail", allEntries = true)
    })
    @Transactional(rollbackFor = Exception.class)
    public OaMenuTypeDetailDTO updateMenuType(OaMenuTypeSaveDTO dto, String operator) {
        OaMenuType menuType = menuTypeRepository.findById(dto.typeId())
                .orElseThrow(() -> new IllegalArgumentException("菜单类型不存在"));

        // 验证编码唯一性
        var existingByCode = menuTypeRepository.findByTypeCode(dto.typeCode());
        if (existingByCode.isPresent() && !existingByCode.get().getTypeId().equals(dto.typeId())) {
            throw new IllegalArgumentException("类型编码已存在");
        }

        menuType.update(dto.typeName(), dto.typeCode(), dto.icon(), dto.sort(), operator);
        if (dto.remark() != null) {
            menuType.setRemark(dto.remark());
        }

        // 如果设置为默认，先清空其他默认
        if (Boolean.TRUE.equals(dto.isDefault())) {
            menuTypeRepository.clearAllDefault();
            menuTypeRepository.setAsDefault(dto.typeId());
            menuType.setAsDefault();
        }

        OaMenuType saved = menuTypeRepository.save(menuType);

        log.info("更新菜单类型成功: typeId={}, typeName={}", saved.getTypeId(), saved.getTypeName());

        return toTypeDetailDTO(saved);
    }

    /**
     * 删除菜单类型
     */
    @Caching(evict = {
            @CacheEvict(value = "oa:menu:tree", allEntries = true),
            @CacheEvict(value = "oa:menu:detail", allEntries = true)
    })
    @Transactional(rollbackFor = Exception.class)
    public void deleteMenuType(Long typeId) {
        if (!menuDomainService.canDeleteMenuType(typeId)) {
            throw new IllegalStateException("菜单类型下存在菜单，无法删除");
        }

        menuTypeRepository.deleteById(typeId);

        log.info("删除菜单类型成功: typeId={}", typeId);
    }

    /**
     * 复制菜单类型
     */
    @Caching(evict = {
            @CacheEvict(value = "oa:menu:tree", allEntries = true),
            @CacheEvict(value = "oa:menu:detail", allEntries = true)
    })
    @Transactional(rollbackFor = Exception.class)
    public OaMenuTypeDetailDTO copyMenuType(OaMenuCopyDTO dto, String operator) {
        OaMenuType newType = menuDomainService.copyMenuType(
                dto.sourceTypeId(),
                dto.newTypeName(),
                dto.newTypeCode(),
                operator
        );

        log.info("复制菜单类型成功: newTypeId={}", newType.getTypeId());

        return toTypeDetailDTO(newType);
    }

    /**
     * 设置默认菜单类型
     */
    @Caching(evict = {
            @CacheEvict(value = "oa:menu:tree", allEntries = true),
            @CacheEvict(value = "oa:menu:detail", allEntries = true)
    })
    @Transactional(rollbackFor = Exception.class)
    public void setDefaultMenuType(Long typeId) {
        menuTypeRepository.clearAllDefault();
        menuTypeRepository.setAsDefault(typeId);

        log.info("设置默认菜单类型: typeId={}", typeId);
    }

    // ==================== 菜单导出 ====================

    /**
     * 导出菜单列表
     */
    public List<OaMenuExportVO> exportMenus(OaMenuQueryDTO query) {
        List<OaMenu> menus = listMenus(query).stream()
                .map(dto -> menuRepository.findById(dto.menuId()).orElse(null))
                .filter(Objects::nonNull)
                .collect(Collectors.toList());

        Map<Long, String> menuTypeNameMap = menuTypeRepository.findAll().stream()
                .collect(Collectors.toMap(OaMenuType::getTypeId, OaMenuType::getTypeName, (a, b) -> a));

        Map<Long, String> parentNameMap = menus.stream()
                .collect(Collectors.toMap(
                        OaMenu::getMenuId,
                        m -> getParentMenuName(m.getParentId()),
                        (a, b) -> a
                ));

        return menus.stream()
                .map(menu -> toExportVO(menu, menuTypeNameMap, parentNameMap))
                .collect(Collectors.toList());
    }

    private String getParentMenuName(Long parentId) {
        if (parentId == null || parentId == 0) {
            return "根目录";
        }
        return menuRepository.findById(parentId)
                .map(OaMenu::getMenuName)
                .orElse("未知");
    }

    // ==================== 辅助方法 ====================

    /**
     * 获取验证类型名称
     */
    private String getVerifyTypeName(Integer verifyType) {
        if (verifyType == null) return "无验证";
        return switch (verifyType) {
            case 0 -> "无验证";
            case 1 -> "密码验证";
            case 2 -> "用户验证";
            case 3 -> "部门验证";
            case 4 -> "角色验证";
            default -> "未知";
        };
    }

    // ==================== DTO转换方法 ====================

    private OaMenuDetailDTO toDetailDTO(OaMenu menu) {
        return new OaMenuDetailDTO(
                menu.getMenuId(),
                menu.getMenuTypeId(),
                menu.getParentId(),
                menu.getParentIds(),
                menu.getMenuName(),
                menu.getPath(),
                menu.getComponent(),
                menu.getHref(),
                menu.getIcon(),
                menu.getIsShow(),
                menu.getPermission(),
                menu.getSort(),
                menu.getMenuType(),
                menu.getTarget(),
                menu.getRouteName(),
                menu.getCacheRoute(),
                menu.getMultiTab(),
                menu.getI18nKey(),
                menu.getVerifyType(),
                menu.getVerifyPassword(),
                menu.getContextMenuId(),
                menu.getBackgroundColor(),
                menu.getFontSize(),
                menu.getExtData(),
                menu.getCreateBy(),
                menu.getCreateTime(),
                menu.getUpdateBy(),
                menu.getUpdateTime(),
                menu.getRemark(),
                null
        );
    }

    private OaMenuDetailDTO toDetailDTOWithChildren(OaMenu menu) {
        List<OaMenuDetailDTO> children = null;
        if (menu.hasChildren()) {
            children = menu.getChildren().stream()
                    .map(this::toDetailDTOWithChildren)
                    .collect(Collectors.toList());
        }

        return new OaMenuDetailDTO(
                menu.getMenuId(),
                menu.getMenuTypeId(),
                menu.getParentId(),
                menu.getParentIds(),
                menu.getMenuName(),
                menu.getPath(),
                menu.getComponent(),
                menu.getHref(),
                menu.getIcon(),
                menu.getIsShow(),
                menu.getPermission(),
                menu.getSort(),
                menu.getMenuType(),
                menu.getTarget(),
                menu.getRouteName(),
                menu.getCacheRoute(),
                menu.getMultiTab(),
                menu.getI18nKey(),
                menu.getVerifyType(),
                menu.getVerifyPassword(),
                menu.getContextMenuId(),
                menu.getBackgroundColor(),
                menu.getFontSize(),
                menu.getExtData(),
                menu.getCreateBy(),
                menu.getCreateTime(),
                menu.getUpdateBy(),
                menu.getUpdateTime(),
                menu.getRemark(),
                children
        );
    }

    private OaMenuTypeDetailDTO toTypeDetailDTO(OaMenuType menuType) {
        return new OaMenuTypeDetailDTO(
                menuType.getTypeId(),
                menuType.getTypeName(),
                menuType.getTypeCode(),
                menuType.getIcon(),
                menuType.getIsDefault(),
                menuType.getSort(),
                menuType.getCreateBy(),
                menuType.getCreateTime(),
                menuType.getUpdateBy(),
                menuType.getUpdateTime(),
                menuType.getRemark()
        );
    }

    private OaMenuExportVO toExportVO(OaMenu menu, Map<Long, String> menuTypeNameMap, Map<Long, String> parentNameMap) {
        return new OaMenuExportVO(
                menu.getMenuId(),
                menu.getMenuName(),
                menu.getParentId(),
                parentNameMap.getOrDefault(menu.getMenuId(), "根目录"),
                menu.getMenuType(),
                menuTypeNameMap.getOrDefault(menu.getMenuTypeId(), "未知"),
                menu.getPath(),
                menu.getComponent(),
                menu.getHref(),
                menu.getIcon(),
                menu.getIsShow(),
                Boolean.TRUE.equals(menu.getIsShow()) ? "显示" : "隐藏",
                menu.getPermission(),
                menu.getSort(),
                menu.getTarget(),
                menu.getRouteName(),
                menu.getVerifyType(),
                getVerifyTypeName(menu.getVerifyType()),
                menu.getContextMenuId() != null ? menu.getContextMenuId().toString() : null,
                menu.getBackgroundColor(),
                menu.getFontSize(),
                menu.getCreateBy(),
                menu.getCreateTime(),
                menu.getUpdateBy(),
                menu.getUpdateTime(),
                menu.getRemark()
        );
    }

    private void applySaveDTO(OaMenu menu, OaMenuSaveDTO dto) {
        menu.setMenuTypeId(dto.menuTypeId());
        menu.setParentId(dto.parentId() != null ? dto.parentId() : 0L);
        menu.setMenuName(dto.menuName());
        menu.setPath(dto.path());
        menu.setComponent(dto.component());
        menu.setHref(dto.href());
        menu.setIcon(dto.icon());
        menu.setIsShow(dto.isShow() != null ? dto.isShow() : true);
        menu.setPermission(dto.permission());
        menu.setSort(dto.sort() != null ? dto.sort() : 30);
        menu.setMenuType(dto.menuType() != null ? dto.menuType() : 1);
        menu.setTarget(dto.target());
        menu.setRouteName(dto.routeName());
        menu.setCacheRoute(dto.cacheRoute() != null ? dto.cacheRoute() : true);
        menu.setMultiTab(dto.multiTab() != null ? dto.multiTab() : true);
        menu.setI18nKey(dto.i18nKey());
        menu.setVerifyType(dto.verifyType() != null ? dto.verifyType() : 0);
        // 密码使用BCrypt加密存储
        if (dto.verifyPassword() != null && !dto.verifyPassword().isEmpty()) {
            String encodedPassword = passwordEncoder != null
                    ? passwordEncoder.encode(dto.verifyPassword())
                    : dto.verifyPassword();
            menu.setVerifyPassword(encodedPassword);
        } else {
            menu.setVerifyPassword(null);
        }
        menu.setContextMenuId(dto.contextMenuId());
        menu.setBackgroundColor(dto.backgroundColor());
        menu.setFontSize(dto.fontSize());
        menu.setExtData(dto.extData());
        menu.setRemark(dto.remark());
    }
}
