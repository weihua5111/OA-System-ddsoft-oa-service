package org.flowengine.workflow.application.workflow.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.dto.CategoryTreeNodeVO;
import org.flowengine.workflow.application.workflow.dto.CategoryTreeVO;
import org.flowengine.workflow.application.workflow.dto.TreeTypeEnum;
import org.flowengine.workflow.application.workflow.vo.CategoryVO;
import org.flowengine.workflow.infrastructure.workflow.mapper.CategoryMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcessDefinitionMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.CategoryPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessDefinitionPO;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 流程分类应用服务 - 2.11 流程分类与统计
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class CategoryApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(CategoryApplicationService.class);

    private final CategoryMapper categoryMapper;
    private final ProcessDefinitionMapper processDefinitionMapper;
    private final InstInfoMapper instInfoMapper;
    // 20260719-新增：分类树"可发起流程数(含子分类)"需要走 processDefinitionApplicationService
    //          复用 list(kind=query) 的权限过滤/草稿过滤/收藏过滤口径,而不是裸表数流程定义。
    private final ProcessDefinitionApplicationService processDefinitionApplicationService;

    private static final String CACHE_NAME = "workflow:category";

    // ==================== 前端适配接口实现 ====================

    /**
     * 获取分类树- 返回 List<Map<String, Object>> 格式
     */
    public List<Map<String, Object>> getCategoryTree() {
        log.info("获取分类树(适配格式)");
        List<CategoryPO> allCategories = categoryMapper.selectList(
                Wrappers.<CategoryPO>lambdaQuery()
                        .eq(CategoryPO::getDelFlag, 0)
                        .orderByAsc(CategoryPO::getSort)
        );

        return buildTreeMap(allCategories, null);
    }

    /**
     * 获取分类列表
     */
    public List<Map<String, Object>> getCategoryList(String name, String pid, Integer pageNo, Integer pageSize) {
        log.info("获取分类列表: name={}, pid={}, pageNo={}, pageSize={}", name, pid, pageNo, pageSize);

        var wrapper = Wrappers.<CategoryPO>lambdaQuery()
                .eq(CategoryPO::getDelFlag, 0);

        if (name != null && !name.isBlank()) {
            wrapper.like(CategoryPO::getCategoryName, name);
        }

        if (pid != null && !pid.isBlank()) {
            wrapper.eq(CategoryPO::getParentId, pid);
        }

        wrapper.orderByAsc(CategoryPO::getSort).orderByAsc(CategoryPO::getId);

        int safePageNo = (pageNo == null || pageNo < 1) ? 1 : pageNo;
        int safePageSize = (pageSize == null || pageSize < 1) ? 20 : pageSize;

        com.baomidou.mybatisplus.extension.plugins.pagination.Page<CategoryPO> page =
                categoryMapper.selectPage(new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(safePageNo, safePageSize), wrapper);

        return page.getRecords().stream().map(this::toMap).collect(Collectors.toList());
    }

    /**
     * 获取分类列表总数
     */
    public long countCategoryList(String name, String pid) {
        var wrapper = Wrappers.<CategoryPO>lambdaQuery()
                .eq(CategoryPO::getDelFlag, 0);

        if (name != null && !name.isBlank()) {
            wrapper.like(CategoryPO::getCategoryName, name);
        }

        if (pid != null && !pid.isBlank()) {
            wrapper.eq(CategoryPO::getParentId, pid);
        }

        return categoryMapper.selectCount(wrapper);
    }


    /**
     * 保存分类
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    @SuppressWarnings("unchecked")
    public void saveCategory(Map<String, Object> params) {
        log.info("保存分类: {}", params);

        // 20260801-修复：兼容 id 既可能是数字(雪花id)、也可能是 UUID 字符串(category_id)。
        //          不再做粗暴的 Long.parseLong，避免前端如果误传 category_id 时抛 NFE。
        Long id = null;
        String idStr = null;
        Object rawId = params.get("id");
        if (rawId != null) {
            idStr = rawId.toString().trim();
            if (!idStr.isEmpty()) {
                if (idStr.matches("^-?\\d+$")) {
                    try {
                        id = Long.parseLong(idStr);
                    } catch (NumberFormatException ignored) {
                        // 超出 Long 范围,降级按 category_id 处理
                        id = null;
                    }
                }
                // 非数字形式的 id 保留在 idStr 里,后面按 category_id 反查
            }
        }
        String businessId = params.get("categoryId") != null ? params.get("categoryId").toString() : null;
        CategoryPO category;

        if (id != null || (idStr != null && !idStr.isEmpty())) {
            if (id != null) {
                category = categoryMapper.selectById(id);
            } else {
                category = null;
            }
            if (category == null) {
                // 优先按前端给的 categoryId(UUID) 反查
                if (businessId != null && !businessId.isBlank()) {
                    category = categoryMapper.selectByCategoryId(businessId);
                }
            }
            if (category == null && idStr != null && !idStr.matches("^-?\\d+$")) {
                // id 字段本身就是非数字,按 category_id 兜底
                category = categoryMapper.selectByCategoryId(idStr);
            }
            if (category == null) {
                throw new IllegalArgumentException("分类不存在: " + (id != null ? id : idStr));
            }
        } else {
            category = new CategoryPO();
            // 生成业务ID（数据库 category_id 是 NOT NULL）
            category.setCategoryId(java.util.UUID.randomUUID().toString().replace("-", ""));
            category.setDelFlag(0);
            category.setSort(0);
            category.setStatus(1);
        }

        if (params.get("categoryName") != null) {
            category.setCategoryName(params.get("categoryName").toString());
        }
        if (params.get("categoryCode") != null) {
            category.setCategoryCode(params.get("categoryCode").toString());
        }

        // 用真实 DB 主键作为 idStr 参与循环检测,避免前端传来的精度丢失 id 误判
        String selfIdForCheck = category.getId() != null ? category.getId().toString() : idStr;
        String targetParentId = params.get("parentId") != null ? params.get("parentId").toString() : null;
        if (targetParentId != null && targetParentId.isBlank()) {
            targetParentId = null;
        }
        // 20260801-健壮化：明确区分"前端未传 parentId(保留原值)"与"前端传顶级(置 null)"。
        //          原代码对这两种情况都保留旧值,导致"分类不能改成顶级"。
        boolean parentIdExplicitlyProvided = params.containsKey("parentId");
        validateParentRelation(selfIdForCheck, targetParentId);
        if (parentIdExplicitlyProvided) {
            category.setParentId(targetParentId);
        }

        if (params.get("sort") != null) {
            try {
                category.setSort(Integer.parseInt(params.get("sort").toString()));
            } catch (NumberFormatException ignored) {
            }
        }
        if (params.get("icon") != null) {
            category.setIcon(params.get("icon").toString());
        }
        if (params.get("color") != null) {
            category.setColor(params.get("color").toString());
        }
        if (params.get("status") != null) {
            try {
                category.setStatus(Integer.parseInt(params.get("status").toString()));
            } catch (NumberFormatException ignored) {
            }
        }
        if (params.get("remark") != null) {
            category.setRemark(params.get("remark").toString());
        }

        // 20260801-修复：之前用 `id != null` 判断 update/insert,在 id 字段被前端误传为
        //          category_id (UUID) 时,id 为 null 但 category 已经被反查出,会走 insert
        //          导致重复插入/主键冲突。改为根据 category 自身是否有主键 id 来判断。
        if (category.getId() != null) {
            // 20260801-健壮化：MyBatis-Plus 全局 updateStrategy=NOT_NULL,默认 updateById
            //          会忽略 null 字段。这里需要保留"前端显式把 parentId 改为顶级"
            //          的能力,所以用 UpdateWrapper 显式列举所有要更新的列,
            //          绕开 setEntity 的 NOT_NULL 策略。
            com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<CategoryPO> updateWrapper =
                    new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<>();
            updateWrapper.eq("id", category.getId());
            // parentId 单独处理：只有前端显式传了才 SET,
            //   - 显式传 "0"/空 → 强制置 NULL(顶级)
            //   - 显式传其它值 → 设为该值
            //   - 未传 → 不动该字段(保留原 parentId)
            if (parentIdExplicitlyProvided) {
                // 显式把 parentId 设为目标值(可能为 null)。MyBatis-Plus 的 set(String, Object)
                // 在值为 null 时会生成 `SET parent_id = NULL`,PostgreSQL 接受。
                updateWrapper.set("parent_id", targetParentId);
            }
            // 其它字段：仅在 params 里有值时才 SET(等价于只更新本次显式修改的字段)
            if (params.get("categoryName") != null) {
                updateWrapper.set("category_name", category.getCategoryName());
            }
            if (params.get("categoryCode") != null) {
                updateWrapper.set("category_code", category.getCategoryCode());
            }
            if (params.get("sort") != null) {
                updateWrapper.set("sort", category.getSort());
            }
            if (params.get("icon") != null) {
                updateWrapper.set("icon", category.getIcon());
            }
            if (params.get("color") != null) {
                updateWrapper.set("color", category.getColor());
            }
            if (params.get("status") != null) {
                updateWrapper.set("status", category.getStatus());
            }
            if (params.get("remark") != null) {
                updateWrapper.set("remark", category.getRemark());
            }
            int rows = categoryMapper.update(null, updateWrapper);
            if (rows == 0) {
                log.warn("更新分类影响行数为 0: id={}", category.getId());
            }
        } else {
            categoryMapper.insert(category);
        }

        log.info("保存分类成功: id={}, parentIdExplicitlyProvided={}, targetParentId={}",
                category.getId(), parentIdExplicitlyProvided, targetParentId);
    }

    /**
     * 更新分类
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public void updateCategory(Map<String, Object> params) {
        log.info("更新分类: {}", params);
        saveCategory(params);
    }

    /**
     * 删除分类 - 接收String类型参数
     * <p>
     * 兼容多种入参格式（20260801-修复：删除时报"分类不存在"）：
     * <ul>
     *   <li>纯数字字符串（如雪花ID "2065058361028624385"）→ 按 fe_wf_category.id 查</li>
     *   <li>UUID 字符串（如 "6dd7226efe374e1c8e0dcf363def7ba9"）→ 按 fe_wf_category.category_id 查</li>
     *   <li>其它任何字符串 → 先按 category_id 查，找不到再按 id 查</li>
     *   <li>数字字符串但经前端 JS Number 精度丢失后末几位不准 → 兜底按 CAST(id AS TEXT) 查</li>
     * </ul>
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public void deleteCategory(String id) {
        log.info("删除分类: id={}", id);
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("分类ID不能为空");
        }

        CategoryPO category = findCategoryByAnyId(id);
        if (category == null) {
            throw new IllegalArgumentException("分类不存在: " + id);
        }
        deleteCategory(category.getId());
    }

    /**
     * 兼容多种ID格式查找分类
     */
    private CategoryPO findCategoryByAnyId(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        String trimmed = id.trim();

        // 1) 优先尝试按 category_id（UUID 业务 ID）查
        CategoryPO byBusinessId = categoryMapper.selectByCategoryId(trimmed);
        if (byBusinessId != null) {
            return byBusinessId;
        }

        // 2) 尝试按主键 id 解析（雪花/数字字符串）
        if (trimmed.matches("^-?\\d+$")) {
            try {
                Long numericId = Long.parseLong(trimmed);
                CategoryPO byPrimaryKey = categoryMapper.selectById(numericId);
                if (byPrimaryKey != null) {
                    return byPrimaryKey;
                }
            } catch (NumberFormatException ignored) {
                // 超出 Long 范围，跳过
            }
            // 3) 兜底：纯数字但 selectById 找不到,说明前端传来的是被 JS Number 丢精度的 id
            //    （末几位被截断/四舍五入）。这里按 CAST(id AS TEXT) 再查一次,
            //    即使数字本身错了,也希望 DB 中存在原值。绝大多数情况仍查不到,正常返回 null。
            CategoryPO byIdAsString = categoryMapper.selectByIdAsString(trimmed);
            if (byIdAsString != null) {
                return byIdAsString;
            }
        }

        return null;
    }

    /**
     * 获取分类详情 - 返回Map格式
     */
    public Map<String, Object> getCategoryById(String id) {
        log.info("获取分类详情: id={}", id);
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("分类ID不能为空");
        }
        CategoryPO category = findCategoryByAnyId(id);
        if (category == null) {
            throw new IllegalArgumentException("分类不存在: " + id);
        }
        return toMap(category);
    }

    /**
     * 分类排序
     * <p>
     * 20260801-健壮化：入参 id 既可能是雪花数字字符串,也可能是 UUID 业务 ID,
     *          通过 lookupCategoryByStringId 统一反查；解析失败时记 warn 而不抛错,
     *          保证部分数据错误时整体排序仍能继续。
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public void sortCategories(List<Map<String, Object>> sortList) {
        log.info("分类排序: 共{}条", sortList != null ? sortList.size() : 0);
        if (sortList == null || sortList.isEmpty()) {
            throw new IllegalArgumentException("排序列表不能为空");
        }

        int updated = 0;
        for (Map<String, Object> item : sortList) {
            Object idObj = item.get("id");
            Object sortObj = item.get("sort");
            if (idObj == null || sortObj == null) {
                continue;
            }

            Integer sort;
            try {
                sort = Integer.parseInt(sortObj.toString());
            } catch (NumberFormatException e) {
                log.warn("排序参数 sort 解析失败: id={}, sort={}", idObj, sortObj);
                continue;
            }

            try {
                CategoryPO category = lookupCategoryByStringId(idObj.toString());
                if (category != null) {
                    category.setSort(sort);
                    categoryMapper.updateById(category);
                    updated++;
                } else {
                    log.warn("排序参数 id 找不到分类: id={}", idObj);
                }
            } catch (Exception e) {
                log.warn("排序处理异常: id={}, sort={}, error={}", idObj, sortObj, e.getMessage());
            }
        }

        log.info("分类排序完成: 实际更新 {} 条", updated);
    }

    // ==================== 分类树接口 ====================

    /**
     * 获取实例分类树 - /procate/categoryInstTree
     * 带待办/已办数量的实例分类树
     */
    public List<Map<String, Object>> getInstCategoryTree() {
        log.info("获取实例分类树");
        List<CategoryPO> allCategories = categoryMapper.selectList(
                Wrappers.<CategoryPO>lambdaQuery()
                        .eq(CategoryPO::getDelFlag, 0)
                        .orderByAsc(CategoryPO::getSort)
        );

        Map<String, Object> instCounts = countInstByCategory();
        return buildTreeMapWithCount(allCategories, instCounts);
    }

    /**
     * 获取申请分类树 - /procate/categoryApplyTree
     * 可发起的流程分类树
     */
    public List<Map<String, Object>> getApplyCategoryTree() {
        log.info("获取申请分类树");
        List<CategoryPO> allCategories = categoryMapper.selectList(
                Wrappers.<CategoryPO>lambdaQuery()
                        .eq(CategoryPO::getDelFlag, 0)
                        .orderByAsc(CategoryPO::getSort)
        );

        Map<String, Object> deployCounts = countDeployByCategory();
        return buildTreeMapWithCount(allCategories, deployCounts);
    }

    /**
     * 获取所有流程分类树 - /procate/categoryAllFlowTree
     */
    public List<Map<String, Object>> getAllFlowCategoryTree() {
        log.info("获取所有流程分类树");
        List<CategoryPO> allCategories = categoryMapper.selectList(
                Wrappers.<CategoryPO>lambdaQuery()
                        .eq(CategoryPO::getDelFlag, 0)
                        .orderByAsc(CategoryPO::getSort)
        );

        Map<String, Object> allCounts = countAllFlowByCategory();
        return buildTreeMapWithCount(allCategories, allCounts);
    }

    /**
     * 获取已部署流程分类树 - /procate/categoryDeployTree
     * 默认兼容旧调用（无权限过滤，过滤后可能少一些）
     */
    public List<Map<String, Object>> getDeployCategoryTree() {
        return getDeployCategoryTree(null, null, false);
    }

    /**
     * 获取已部署流程分类树 - 含真实可发起流程数(本分类+子分类合计)
     * 20260719-适配"发起页分类树"数字显示：使用 processDefinitionApplicationService.list(kind=query)
     *          作为数据源,口径与列表页完全一致(权限过滤+草稿过滤+收藏标)。
     *
     * @param me            当前用户ID(数字,用于权限过滤;可为 null 表示老口径不过滤)
     * @param dept          当前部门ID
     * @param isAdmin       是否管理员(管理员跳过权限过滤)
     */
    public List<Map<String, Object>> getDeployCategoryTree(Long me, Long dept, boolean isAdmin) {
        log.info("获取已部署流程分类树(带真实流程数,含子分类): me={}, dept={}, admin={}", me, dept, isAdmin);
        List<CategoryPO> allCategories = categoryMapper.selectList(
                Wrappers.<CategoryPO>lambdaQuery()
                        .eq(CategoryPO::getDelFlag, 0)
                        .orderByAsc(CategoryPO::getSort)
        );

        // 数真实可发起流程(走 list(kind=query),跟发起列表口径一致)
        Map<String, Object> processCounts;
        try {
            processCounts = (Map<String, Object>) (Map) processDefinitionApplicationService.countByCategory(null, me, dept, isAdmin);
        } catch (Exception e) {
            log.warn("统计可发起流程数失败,降级用 0", e);
            processCounts = new HashMap<>();
        }

        return buildTreeMapWithCount(allCategories, processCounts);
    }

    /**
     * 获取监控分类树 - /procate/monitorCateTree
     */
    public List<Map<String, Object>> getMonitorCategoryTree() {
        log.info("获取监控分类树");
        List<CategoryPO> allCategories = categoryMapper.selectList(
                Wrappers.<CategoryPO>lambdaQuery()
                        .eq(CategoryPO::getDelFlag, 0)
                        .orderByAsc(CategoryPO::getSort)
        );

        Map<String, Object> monitorCounts = countMonitorByCategory();
        return buildTreeMapWithCount(allCategories, monitorCounts);
    }

    // ==================== 私有辅助方法 ====================

    /**
     * 构建树形结构（Map格式）
     */
    private List<Map<String, Object>> buildTreeMap(List<CategoryPO> categories, String parentId) {
        return categories.stream()
                .filter(c -> (parentId == null && (c.getParentId() == null || c.getParentId().isEmpty() || "0".equals(c.getParentId())))
                        || (parentId != null && parentId.equals(c.getParentId())))
                .map(category -> {
                    Map<String, Object> node = toMap(category);
                    List<Map<String, Object>> children = buildTreeMap(categories, category.getId().toString());
                    if (!children.isEmpty()) {
                        node.put("children", children);
                    }
                    return node;
                })
                .collect(Collectors.toList());
    }

    /**
     * 构建带数量的树形结构
     */
    private List<Map<String, Object>> buildTreeMapWithCount(List<CategoryPO> categories, Map<String, Object> counts) {
        List<CategoryPO> rootCategories = categories.stream()
                .filter(c -> c.getParentId() == null || c.getParentId().isEmpty() || "0".equals(c.getParentId()))
                .sorted(Comparator.comparing(CategoryPO::getSort))
                .collect(Collectors.toList());

        return rootCategories.stream()
                .map(category -> buildNodeWithCount(category, categories, counts))
                .collect(Collectors.toList());
    }

    private Map<String, Object> buildNodeWithCount(CategoryPO category, List<CategoryPO> allCategories, Map<String, Object> counts) {
        Map<String, Object> node = toMap(category);

        Object count = counts.get(category.getId().toString());
        if (count == null) {
            count = 0L;
        }
        // 20260719-数字显示为本分类 + 子分类的合计(用户口径选择)
        node.put("count", count);

        List<CategoryPO> children = allCategories.stream()
                .filter(c -> c.getParentId() != null && c.getParentId().equals(category.getId().toString()))
                .sorted(Comparator.comparing(CategoryPO::getSort))
                .collect(Collectors.toList());

        if (!children.isEmpty()) {
            List<Map<String, Object>> childNodes = children.stream()
                    .map(child -> buildNodeWithCount(child, allCategories, counts))
                    .collect(Collectors.toList());
            // 20260719-把子分类的 count 累加到自身,实现"本分类+子分类合计"展示
            long subTotal = 0L;
            for (Map<String, Object> cn : childNodes) {
                Object c = cn.get("count");
                if (c instanceof Number) {
                    subTotal += ((Number) c).longValue();
                }
            }
            node.put("count", ((Number) node.get("count")).longValue() + subTotal);
            node.put("children", childNodes);
        }

        return node;
    }

    /**
     * 转换为Map
     * <p>
     * 20260801-修复：id 序列化为字符串返回前端，避免 JS Number(2^53) 精度丢失
     *          引发"前端用丢失精度的 id 请求后端 → 后端查不到记录 → 分类不存在"的问题。
     *          同时编辑时把 parentId 也一并转字符串,前端回传时不会丢精度。
     */
    private Map<String, Object> toMap(CategoryPO category) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", category.getId() == null ? null : String.valueOf(category.getId()));
        map.put("categoryId", category.getCategoryId());
        map.put("categoryName", category.getCategoryName());
        map.put("categoryCode", category.getCategoryCode());
        if (category.getParentId() != null) {
            // parentId 在 DB 里就是 varchar；这里保留原值
            map.put("parentId", category.getParentId());
        } else {
            map.put("parentId", null);
        }
        map.put("categoryType", category.getCategoryType());
        map.put("sort", category.getSort());
        map.put("icon", category.getIcon());
        map.put("color", category.getColor());
        map.put("status", category.getStatus());
        map.put("remark", category.getRemark());
        return map;
    }

    private void validateParentRelation(String id, String parentId) {
        if (parentId == null || parentId.isEmpty() || "0".equals(parentId)) {
            return;
        }
        // 20260801-修复：parentId 形参是 String,但 BaseMapper.selectById 入参实际期望与主键
        //          类型一致(id 为 Long)。直接传 String 会让 MyBatis 生成
        //          `WHERE id = ?` 且把 String 绑定成 varchar,PostgreSQL 报
        //          `operator does not exist: bigint = character varying`。
        //          这里做一次显式转换,数字按 Long 走,UUID 等非数字走 category_id。
        CategoryPO parent = lookupCategoryByStringId(parentId);
        if (parent == null) {
            throw new IllegalArgumentException("父级分类不存在: " + parentId);
        }
        if (id == null) {
            return;
        }
        if (id.equals(parentId)) {
            throw new IllegalStateException("父级分类不能为当前分类");
        }
        String cursor = parent.getParentId();
        Set<String> visited = new HashSet<>();
        while (cursor != null && !cursor.isEmpty() && !"0".equals(cursor)) {
            if (!visited.add(cursor)) {
                break;
            }
            if (id.equals(cursor)) {
                throw new IllegalStateException("父子层级冲突，不能形成循环关系");
            }
            CategoryPO next = lookupCategoryByStringId(cursor);
            if (next == null) {
                break;
            }
            cursor = next.getParentId();
        }
    }

    /**
     * 按字符串形式的分类标识查找分类。
     * <p>
     * 兼容三种入参：
     * <ul>
     *   <li>纯数字字符串 → 转 Long 后按主键 id 查</li>
     *   <li>UUID 字符串 → 按业务 category_id 查</li>
     *   <li>其它 → 先按 category_id 查,找不到再尝试按数字解析查</li>
     * </ul>
     * 此方法在 {@link #validateParentRelation} 等仅拿到 String 入参的场景下使用,
     * 避免 MyBatis 把 String 直接绑定到 bigint 列引发类型不匹配。
     */
    private CategoryPO lookupCategoryByStringId(String id) {
        if (id == null || id.isEmpty()) {
            return null;
        }
        String trimmed = id.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        // 1) 数字：按主键查（避免 MyBatis 把 String 强绑 varchar）
        if (trimmed.matches("^-?\\d+$")) {
            try {
                Long numericId = Long.parseLong(trimmed);
                CategoryPO po = categoryMapper.selectById(numericId);
                if (po != null) {
                    return po;
                }
            } catch (NumberFormatException ignored) {
                // 超出 Long 范围,降级走 category_id
            }
        }
        // 2) 非数字或数字未命中：按 category_id 查
        CategoryPO byBusinessId = categoryMapper.selectByCategoryId(trimmed);
        return byBusinessId;
    }

    /**
     * 统计每个分类的实例数量
     */
    private Map<String, Object> countInstByCategory() {
        Map<String, Object> counts = new HashMap<>();
        try {
            /**
             * 20260801-修复：分类树 instTree 的角标原本不分用户、不分分类，把同一个全局总数
             * 灌到每个分类节点下（典型 bug: 5 个分类都显示同一个 N，且跟当前用户、跟分类都对不上）。
             * 修复后：按当前登录用户作为 starter 统计 inst_info，关联 proc_def.category_id 分组，
             * 形态上对应"我的申请"分类筛选——左树也是这个 tab 的入口。
             *
             * 用户为 null（公开调用）时降级为 0，避免给所有分类填同一个全局数。
             */
            String currentUserId = resolveCurrentUserId();
            if (currentUserId == null || currentUserId.isBlank()) {
                return counts;
            }
            List<Map<String, Object>> rows = instInfoMapper.countActiveByStarterGroupedByCategory(currentUserId);
            if (rows != null) {
                for (Map<String, Object> row : rows) {
                    Object catId = row.get("category_id");
                    Object cnt = row.get("cnt");
                    if (catId != null && cnt instanceof Number) {
                        counts.put(String.valueOf(catId), ((Number) cnt).longValue());
                    }
                }
            }
        } catch (Exception e) {
            log.warn("统计实例数量失败", e);
        }
        return counts;
    }

    /**
     * 解析当前登录用户 ID（String 形式，适配 inst_info.starter 字段类型）。
     * 用户上下文不可用时返回 null（不应抛），让调用方降级返回空数。
     */
    private String resolveCurrentUserId() {
        try {
            // 复用 system 模块的 LoginHelper（与 controller 同源）
            Class<?> helper = Class.forName("org.flowengine.workflow.infrastructure.security.LoginHelper");
            Object uid = helper.getMethod("getUserId").invoke(null);
            if (uid == null) return null;
            return String.valueOf(uid);
        } catch (Throwable t) {
            // 没有 LoginHelper（或调用失败）时降级返回 null
            return null;
        }
    }

    /**
     * 统计每个分类的已部署流程数量
     */
    private Map<String, Object> countDeployByCategory() {
        Map<String, Object> counts = new HashMap<>();
        try {
            List<ProcessDefinitionPO> procDefs = processDefinitionMapper.selectList(
                    Wrappers.<ProcessDefinitionPO>lambdaQuery()
                            .eq(ProcessDefinitionPO::getDelFlag, 0)
                            .eq(ProcessDefinitionPO::getSuspensionState, 1)
            );

            for (ProcessDefinitionPO procDef : procDefs) {
                if (procDef.getCategoryId() != null) {
                    String catId = procDef.getCategoryId().toString();
                    Long current = (Long) counts.getOrDefault(catId, 0L);
                    counts.put(catId, current + 1L);
                }
            }
        } catch (Exception e) {
            log.warn("统计已部署数量失败", e);
        }
        return counts;
    }

    /**
     * 统计每个分类的所有流程数量
     */
    private Map<String, Object> countAllFlowByCategory() {
        return countDeployByCategory();
    }

    /**
     * 统计监控数据
     */
    private Map<String, Object> countMonitorByCategory() {
        Map<String, Object> counts = new HashMap<>();
        try {
            List<ProcessDefinitionPO> procDefs = processDefinitionMapper.selectList(
                    Wrappers.<ProcessDefinitionPO>lambdaQuery()
                            .eq(ProcessDefinitionPO::getDelFlag, 0)
            );

            for (ProcessDefinitionPO procDef : procDefs) {
                if (procDef.getCategoryId() != null) {
                    String catId = procDef.getCategoryId().toString();
                    long instCount = instInfoMapper.selectCount(
                            Wrappers.<org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO>lambdaQuery()
                                    .eq(org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO::getDeleteStatus, 0)
                    );
                    counts.put(catId, instCount);
                }
            }
        } catch (Exception e) {
            log.warn("统计监控数量失败", e);
        }
        return counts;
    }

    // ==================== 原有方法（保持兼容） ====================

    /**
     * 获取分类树
     */
    @Cacheable(value = CACHE_NAME, key = "'tree:' + #type.name()", unless = "#result == null")
    public CategoryTreeVO getCategoryTree(TreeTypeEnum type) {
        log.info("获取分类树: type={}", type);

        List<CategoryPO> allCategories = categoryMapper.selectAll();

        Map<String, List<CategoryPO>> childrenMap = allCategories.stream()
                .filter(c -> c.getParentId() != null && !c.getParentId().isEmpty() && !"0".equals(c.getParentId()))
                .collect(Collectors.groupingBy(CategoryPO::getParentId));

        List<CategoryTreeNodeVO> rootNodes = allCategories.stream()
                .filter(c -> c.getParentId() == null || c.getParentId().isEmpty() || "0".equals(c.getParentId()))
                .map(c -> buildTreeNode(c, childrenMap, type))
                .sorted(Comparator.comparing(CategoryTreeNodeVO::getSort))
                .collect(Collectors.toList());

        return new CategoryTreeVO(type.name(), type.getDescription(), rootNodes);
    }

    private CategoryTreeNodeVO buildTreeNode(CategoryPO category, Map<String, List<CategoryPO>> childrenMap, TreeTypeEnum type) {
        List<CategoryTreeNodeVO> children = new ArrayList<>();

        List<CategoryPO> childrenList = childrenMap.get(category.getId().toString());
        if (childrenList != null && !childrenList.isEmpty()) {
            children = childrenList.stream()
                    .map(child -> buildTreeNode(child, childrenMap, type))
                    .sorted(Comparator.comparing(CategoryTreeNodeVO::getSort))
                    .collect(Collectors.toList());
        }

        return new CategoryTreeNodeVO(
                category.getId(),
                category.getCategoryName(),
                category.getCategoryCode(),
                category.getParentId(),
                category.getSort(),
                category.getIcon(),
                category.getColor(),
                category.getStatus(),
                List.of(),
                children
        );
    }

    /**
     * 删除分类（Long类型参数）
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public void deleteCategory(Long categoryId) {
        log.info("删除分类: categoryId={}", categoryId);

        CategoryPO category = categoryMapper.selectById(categoryId);
        if (category == null) {
            throw new IllegalArgumentException("分类不存在: " + categoryId);
        }

        List<CategoryPO> children = categoryMapper.selectByParentId(String.valueOf(categoryId));
        if (children != null && !children.isEmpty()) {
            throw new IllegalStateException("存在子分类，无法删除，请先删除子分类");
        }

        List<ProcessDefinitionPO> relatedProcess = processDefinitionMapper.selectList(
                Wrappers.<ProcessDefinitionPO>lambdaQuery()
                        .eq(ProcessDefinitionPO::getCategoryId, categoryId.toString())
                        .eq(ProcessDefinitionPO::getDelFlag, 0)
        );
        if (relatedProcess != null && !relatedProcess.isEmpty()) {
            throw new IllegalStateException("存在关联的流程定义，无法删除");
        }

        category.setDelFlag(1);
        categoryMapper.updateById(category);

        log.info("删除分类成功: categoryId={}", categoryId);
    }

    /**
     * 创建分类
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public CategoryPO createCategory(CategoryPO category) {
        log.info("创建分类: name={}", category.getCategoryName());
        categoryMapper.insert(category);
        return category;
    }

    /**
     * 更新分类
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public void updateCategory(CategoryPO category) {
        log.info("更新分类: id={}", category.getId());
        categoryMapper.updateById(category);
    }

    /**
     * 获取分类详情
     */
    public CategoryPO getCategory(Long categoryId) {
        return categoryMapper.selectById(categoryId);
    }

    /**
     * 根据父ID获取子分类列表 - 返回VO
     */
    public List<CategoryVO> getCategoriesByPid(Long parentId) {
        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<CategoryPO>()
                .eq("del_flag", 0)
                .orderByAsc("sort");
        if (parentId != null) {
            wrapper.eq("parent_id", String.valueOf(parentId));
        }
        List<CategoryPO> poList = categoryMapper.selectList(wrapper);
        return WorkflowPOConverter.INSTANCE.toCategoryVOList(poList);
    }

    /**
     * 根据ID获取分类详情 - 返回VO
     */
    public CategoryVO getCategoryById(Long categoryId) {
        CategoryPO po = categoryMapper.selectById(categoryId);
        if (po == null) {
            return null;
        }
        return WorkflowPOConverter.INSTANCE.toCategoryVO(po);
    }

    /**
     * 获取所有分类列表
     */
    public List<CategoryPO> getAllCategories() {
        return categoryMapper.selectAll();
    }

    // ==================== Controller迁移专用方法（返回VO，禁止返回PO） ====================

    /**
     * 获取所有分类列表 - 返回VO（Controller迁移专用）
     */
    public List<CategoryVO> getAllCategoriesVO() {
        List<CategoryPO> poList = categoryMapper.selectList(
                Wrappers.<CategoryPO>lambdaQuery()
                        .eq(CategoryPO::getDelFlag, 0)
                        .orderByAsc(CategoryPO::getSort)
        );
        return WorkflowPOConverter.INSTANCE.toCategoryVOList(poList);
    }

    /**
     * 根据父ID获取子分类列表 - 返回VO（Controller迁移专用）
     */
    public List<CategoryVO> getCategoriesByPidVO(Long parentId) {
        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<CategoryPO>()
                .eq("del_flag", 0)
                .orderByAsc("sort");
        if (parentId != null) {
            wrapper.eq("parent_id", String.valueOf(parentId));
        }
        List<CategoryPO> poList = categoryMapper.selectList(wrapper);
        return WorkflowPOConverter.INSTANCE.toCategoryVOList(poList);
    }

    /**
     * 保存分类 - 接收VO/DTO类型参数（Controller迁移专用）
     * <p>
     * 20260801-健壮化：
     * <ul>
     *   <li>支持 vo.getId() 为 null 但有 categoryId 业务ID 的场景</li>
     *   <li>新增分类的 parentId "0"/"" 归一为 null</li>
     *   <li>对 categoryCode 留空时不做强制约束(允许 null)</li>
     *   <li>新增时显式给 tenant_id/默认值,避免 NOT NULL 约束失败</li>
     * </ul>
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveCategoryVO(CategoryVO vo) {
        log.info("保存分类(VO): id={}, name={}", vo.getId(), vo.getCategoryName());

        // 1) 反查要更新的分类(主键 id)
        CategoryPO po = null;
        if (vo.getId() != null) {
            po = categoryMapper.selectById(vo.getId());
        }

        if (po != null) {
            // 更新分支
            po.setCategoryName(vo.getCategoryName());
            po.setCategoryCode(vo.getCategoryCode());
            // parentId 归一化: "0"/""/空白 → null,代表顶级
            String normalizedParent = normalizeParentId(vo.getParentId());
            po.setParentId(normalizedParent);
            if (vo.getSort() != null) {
                po.setSort(vo.getSort());
            }
            po.setIcon(vo.getIcon());
            po.setColor(vo.getColor());
            if (vo.getStatus() != null) {
                po.setStatus(vo.getStatus());
            }
            po.setRemark(vo.getRemark());
            categoryMapper.updateById(po);
            return;
        }

        // 2) 新增分支
        if (vo.getId() != null) {
            // id 给出来了但查不到 → 报错,避免静默插入导致重复主键/外键漂移
            throw new IllegalArgumentException("分类不存在: " + vo.getId());
        }
        CategoryPO newPo = WorkflowPOConverter.INSTANCE.toCategoryPO(vo);
        newPo.setId(null); // 入参没 id,清掉防止 converter 误塞
        // VO 不含 categoryId 字段,直接生成新 UUID
        newPo.setCategoryId(java.util.UUID.randomUUID().toString().replace("-", ""));
        newPo.setParentId(normalizeParentId(vo.getParentId()));
        newPo.setDelFlag(0);
        newPo.setSort(vo.getSort() != null ? vo.getSort() : 0);
        newPo.setStatus(vo.getStatus() != null ? vo.getStatus() : 1);
        categoryMapper.insert(newPo);
    }

    /**
     * 父分类 id 归一化。"0"/空字符串/纯空白 → null（顶级分类）;非空值原样返回。
     */
    private String normalizeParentId(String parentId) {
        if (parentId == null) {
            return null;
        }
        String trimmed = parentId.trim();
        if (trimmed.isEmpty() || "0".equals(trimmed)) {
            return null;
        }
        return trimmed;
    }

    /**
     * 删除分类 - 接收String类型ID（Controller迁移专用）
     * <p>
     * 20260801-健壮化：兼容多种入参(雪花id数字串、UUID业务id、超Long范围等),
     *          走统一的 findCategoryByAnyId 入口,避免 Long.parseLong(NFE)。
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteCategoryById(String id) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("分类ID不能为空");
        }
        CategoryPO category = findCategoryByAnyId(id);
        if (category == null) {
            throw new IllegalArgumentException("分类不存在: " + id);
        }
        deleteCategoryById(category.getId());
    }

    /**
     * 构建分类树（返回VO，Controller迁移专用）
     */
    public List<CategoryVO> buildCategoryTree(List<CategoryVO> list) {
        if (list == null || list.isEmpty()) {
            return List.of();
        }
        return list.stream()
                .filter(c -> c.getParentId() == null || c.getParentId().isEmpty() || "0".equals(c.getParentId()))
                .peek(root -> root.setChildren(getChildren(root.getId() != null ? root.getId().toString() : null, list)))
                .collect(Collectors.toList());
    }

    private List<CategoryVO> getChildren(String pid, List<CategoryVO> list) {
        if (list == null || pid == null) {
            return List.of();
        }
        return list.stream()
                .filter(c -> java.util.Objects.equals(pid, c.getParentId()))
                .peek(c -> c.setChildren(getChildren(c.getId() != null ? c.getId().toString() : null, list)))
                .collect(Collectors.toList());
    }

    /**
     * 删除分类 - 接收Long类型ID（Controller迁移专用）
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteCategoryById(Long categoryId) {
        log.info("删除分类: categoryId={}", categoryId);

        CategoryPO category = categoryMapper.selectById(categoryId);
        if (category == null) {
            throw new IllegalArgumentException("分类不存在: " + categoryId);
        }

        List<CategoryPO> children = categoryMapper.selectByParentId(String.valueOf(categoryId));
        if (children != null && !children.isEmpty()) {
            throw new IllegalStateException("存在子分类，无法删除，请先删除子分类");
        }

        category.setDelFlag(1);
        categoryMapper.updateById(category);
    }
}
